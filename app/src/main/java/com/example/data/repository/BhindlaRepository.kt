package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.BhindlaDatabase
import com.example.data.local.CachedAlarmEntity
import com.example.data.local.CachedMusicPlaylistEntity
import com.example.data.local.CachedRecordEntity
import com.example.data.local.CachedSyllabusEntity
import com.example.data.local.DownloadedTrackEntity
import com.example.data.local.GoalSubtaskEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.OfflineSnapshotEntity
import com.example.data.local.PendingSyncEntity
import com.example.data.local.RoutineVersionEntity
import com.example.data.model.AlarmRecord
import com.example.data.model.DailySchedule
import com.example.data.model.EmotionRecord
import com.example.data.model.FoodEntry
import com.example.data.model.MilkEntry
import com.example.data.model.MonthlyGoal
import com.example.data.model.MusicPlaylistRecord
import com.example.data.model.MusicRoomRecord
import com.example.data.model.NotificationRecord
import com.example.data.model.PeriodRecord
import com.example.data.model.ProteinEntry
import com.example.data.model.RemoteRingRecord
import com.example.data.model.SharedCompletionRecord
import com.example.data.model.SharedSpace
import com.example.data.model.SleepRecord
import com.example.data.model.SleepStatusRecord
import com.example.data.model.SpaceMember
import com.example.data.model.SyllabusSubjectRecord
import com.example.data.model.SyllabusUnit
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import com.example.data.model.WatchIceCandidateRecord
import com.example.data.model.WatchRoomRecord
import com.example.data.model.WaterEntry
import com.example.data.model.WeeklyGoal
import com.example.util.DateTimeUtils
import com.example.util.NetworkMonitor
import com.example.util.SyllabusEngine
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

class BhindlaRepository(
    private val db: FirebaseFirestore,
    private val localDb: BhindlaDatabase,
    private val appContext: Context,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb = BhindlaDatabase.getInstance(context.applicationContext),
        appContext = context.applicationContext
    )

    companion object {
        const val COL_USERS = "users"
        const val COL_SPACES = "sharedSpaces"
        const val COL_INVITES = "inviteCodes"
        const val COL_MEMBERS = "members"
        const val COL_SCHEDULES = "dailySchedules"
        const val COL_TASKS = "tasks"
        const val COL_FOOD = "foodEntries"
        const val COL_MILK = "milkEntries"
        const val COL_PROTEIN = "proteinEntries"
        const val COL_WATER = "waterEntries"
        const val COL_SLEEP = "sleepRecords"
        const val COL_ALARMS = "alarms"
        const val COL_EMOTIONS = "emotionRecords"
        const val COL_PERIODS = "periodRecords"
        const val COL_NOTIFICATIONS = "notifications"
        const val COL_REMOTE_RINGS = "remoteRings"
        const val COL_SLEEP_STATUSES = "sleepStatuses"
        const val COL_WATCH_ROOMS = "watchRooms"
        const val COL_WATCH_ICE = "watchIceCandidates"
        const val COL_MONTHLY_GOALS = "monthlyGoals"
        const val COL_WEEKLY_GOALS = "weeklyGoals"
        const val COL_SHARED_COMPLETIONS = "sharedCompletions"
        const val COL_SYLLABUS = "syllabusSubjects"
        const val COL_MUSIC_ROOMS = "musicRooms"
        const val COL_MUSIC_PLAYLISTS = "musicPlaylists"

        private const val INVITE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    private fun generateInviteCode(): String {
        val rnd = SecureRandom()
        return buildString(6) {
            repeat(6) { append(INVITE_CHARS[rnd.nextInt(INVITE_CHARS.length)]) }
        }
    }

    init {
        runCatching {
            db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                        .build()
                )
                .build()
        }
    }

    private suspend fun awaitWriteOfflineSafe(
        task: Task<Void>,
        op: OperationType,
        path: String
    ) {
        task.addOnFailureListener { e ->
            handleFirestoreError(e, op, path)
        }
        // Offline: Firestore immediately persists to local SQLite cache & triggers local snapshot listeners.
        // Do NOT block waiting for a remote server ack that cannot arrive until internet returns.
        if (!NetworkMonitor.isOnlineNow(appContext)) return
        withTimeoutOrNull(1_500L) {
            task.await()
        }
    }

    private suspend fun getDocOfflineSafe(
        ref: com.google.firebase.firestore.DocumentReference
    ): DocumentSnapshot? {
        if (!NetworkMonitor.isOnlineNow(appContext)) {
            return runCatching { ref.get(Source.CACHE).await() }.getOrNull()
        }
        return runCatching {
            withTimeoutOrNull(8_000L) { ref.get(Source.SERVER).await() }
        }.getOrNull()
    }

    @Suppress("UNCHECKED_CAST")
    private fun cleanMap(raw: Map<String, Any?>): Map<String, Any> =
        raw.filterValues { it != null } as Map<String, Any>

    private fun <T> observeOwnCollection(
        collection: String,
        userId: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection(collection)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, collection)
                    }
                    throw error
                }
        )
    }

    private fun <T> observeSharedCollection(
        collection: String,
        userId: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection(collection)
                .whereArrayContains("sharedViewerUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, "$collection(shared)")
                    }
                    throw error
                }
        )
    }

    // --- USER PROFILE ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "$COL_USERS/$userId"
        emitAll(
            db.collection(COL_USERS).document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(preferredConnectionMode: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val path = "$COL_USERS/$uid"
        return try {
            val docRef = db.collection(COL_USERS).document(uid)
            val snap = getDocOfflineSafe(docRef)
            // If we couldn't verify whether the profile doc already exists on server (offline or timeout),
            // NEVER run docRef.set() blindly — doing so would fail allow update on immutable createdAt!
            if (snap == null) {
                return Result.success(Unit)
            }
            if (!snap.exists()) {
                val safeName = (user.displayName ?: user.email?.substringBefore("@") ?: "Bhindla User")
                    .trim().take(80).ifBlank { "Bhindla User" }
                val payload = cleanMap(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "email" to (user.email ?: "").take(150),
                        "age" to 25L,
                        "gender" to "UNSPECIFIED",
                        "heightCm" to 165.0,
                        "weightKg" to 60.0,
                        "photoUri" to user.photoUrl?.toString()?.take(500),
                        "language" to "en",
                        "themeMode" to "system",
                        "waterTargetMl" to 2500L,
                        "proteinTargetG" to 60L,
                        "connectionMode" to if (preferredConnectionMode == "same_account") "same_account" else "separate",
                        "activeSpaceId" to "",
                        "currentEmotion" to "RELAXED",
                        "shareSchedule" to true,
                        "shareTasks" to true,
                        "shareFood" to true,
                        "shareMilk" to true,
                        "shareProtein" to true,
                        "shareWater" to true,
                        "shareSleep" to true,
                        "shareEmotion" to true,
                        "sharePeriod" to false, // Private by default!
                        "notifySchedule" to true,
                        "notifyTasks" to true,
                        "notifyFood" to true,
                        "notifyWater" to true,
                        "notifyMilk" to true,
                        "notifySleep" to true,
                        "notifyAlarms" to true,
                        "notifyPeriod" to true,
                        "notifySharedUpdates" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                awaitWriteOfflineSafe(docRef.set(payload), OperationType.WRITE, path)
            } else if (preferredConnectionMode == "same_account" && snap.getString("connectionMode") != "same_account") {
                // Do not create duplicate profiles; just reflect connection mode choice if selected at login
                awaitWriteOfflineSafe(
                    docRef.update(
                        mapOf(
                            "connectionMode" to "same_account",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ),
                    OperationType.UPDATE,
                    path
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfileFields(updates: Map<String, Any?>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "$COL_USERS/$uid"
        return try {
            val payload = cleanMap(updates + ("updatedAt" to FieldValue.serverTimestamp()))
            awaitWriteOfflineSafe(db.collection(COL_USERS).document(uid).update(payload), OperationType.UPDATE, path)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncOwnMemberProfile(spaceId: String, displayName: String, gender: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (spaceId.isBlank()) return Result.success(Unit)
        val docId = "${spaceId}_$uid"
        val path = "$COL_MEMBERS/$docId"
        val safeGender = when (gender.trim().uppercase()) {
            "MALE" -> "MALE"
            "FEMALE" -> "FEMALE"
            else -> "UNSPECIFIED"
        }
        return try {
            awaitWriteOfflineSafe(
                db.collection(COL_MEMBERS).document(docId).update(
                    mapOf(
                        "displayName" to displayName.trim().ifBlank { "Member" }.take(80),
                        "gender" to safeGender,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ),
                OperationType.UPDATE,
                path
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best-effort member metadata sync (member doc might not exist yet)
            Result.failure(e)
        }
    }

    // --- SHARED SPACE & TWO-PHONE LINKING ---

    fun observeSharedSpaces(userId: String): Flow<List<SharedSpace>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection(COL_SPACES)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { it.toObjects(SharedSpace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, COL_SPACES)
                    }
                    throw error
                }
        )
    }

    fun observeMembers(userId: String): Flow<List<SpaceMember>> =
        observeSharedCollection(COL_MEMBERS, userId, SpaceMember::class.java)

    suspend fun createSharedSpace(
        spaceName: String,
        ownerName: String,
        ownerGender: String = "UNSPECIFIED"
    ): Result<SharedSpace> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = spaceName.trim().ifBlank { "Bhindla Shared Space" }.take(80)
        val cleanOwner = ownerName.trim().ifBlank { "Member" }.take(80)
        val safeGender = when (ownerGender.trim().uppercase()) {
            "MALE" -> "MALE"
            "FEMALE" -> "FEMALE"
            else -> "UNSPECIFIED"
        }
        val spaceRef = db.collection(COL_SPACES).document()
        val code = generateInviteCode()
        return try {
            val batch = db.batch()
            val spacePayload = cleanMap(
                mapOf(
                    "ownerId" to uid,
                    "ownerName" to cleanOwner,
                    "name" to cleanName,
                    "inviteCode" to code,
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(spaceRef, spacePayload)

            val inviteRef = db.collection(COL_INVITES).document(code)
            batch.set(
                inviteRef,
                mapOf(
                    "code" to code,
                    "spaceId" to spaceRef.id,
                    "ownerId" to uid,
                    "spaceName" to cleanName,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val memberDocId = "${spaceRef.id}_$uid"
            val memberRef = db.collection(COL_MEMBERS).document(memberDocId)
            batch.set(
                memberRef,
                mapOf(
                    "spaceId" to spaceRef.id,
                    "userId" to uid,
                    "ownerId" to uid,
                    "displayName" to cleanOwner,
                    "gender" to safeGender,
                    "role" to "owner",
                    "sharedViewerUids" to listOf(uid),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.update(
                db.collection(COL_USERS).document(uid),
                mapOf(
                    "activeSpaceId" to spaceRef.id,
                    "connectionMode" to "separate",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(
                SharedSpace(
                    id = spaceRef.id,
                    ownerId = uid,
                    ownerName = cleanOwner,
                    name = cleanName,
                    inviteCode = code,
                    memberUids = listOf(uid)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$COL_SPACES/${spaceRef.id}")
            Result.failure(e)
        }
    }

    suspend fun joinSharedSpaceByCode(
        rawCode: String,
        memberDisplayName: String,
        memberGender: String = "UNSPECIFIED"
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanCode = rawCode.trim().uppercase().removePrefix("BHINDLA:").filter { it.isLetterOrDigit() }
        val safeGender = when (memberGender.trim().uppercase()) {
            "MALE" -> "MALE"
            "FEMALE" -> "FEMALE"
            else -> "UNSPECIFIED"
        }
        if (cleanCode.length !in 6..12) {
            return Result.failure(IllegalArgumentException("Please enter a valid 6-character invite code."))
        }
        return try {
            val inviteSnap = db.collection(COL_INVITES).document(cleanCode).get().await()
            if (!inviteSnap.exists() || inviteSnap.getBoolean("active") != true) {
                return Result.failure(IllegalArgumentException("Invite code not found or has been revoked."))
            }
            val spaceId = inviteSnap.getString("spaceId").orEmpty()
            val ownerId = inviteSnap.getString("ownerId").orEmpty()
            val spaceName = inviteSnap.getString("spaceName").orEmpty().ifBlank { "Bhindla Shared Space" }
            if (spaceId.isBlank() || ownerId.isBlank()) {
                return Result.failure(IllegalStateException("Invite code metadata is incomplete."))
            }
            if (ownerId == uid) {
                db.collection(COL_USERS).document(uid).update(
                    mapOf("activeSpaceId" to spaceId, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
                return Result.success(spaceName)
            }

            // Strictly enforce 2-user connection (Firestore rules reject a 3rd user with PERMISSION_DENIED)
            try {
                db.collection(COL_SPACES).document(spaceId).update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (joinErr: FirebaseFirestoreException) {
                if (joinErr.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    return Result.failure(
                        IllegalStateException("This Friend connection already has 2 users. A 3rd user cannot join.")
                    )
                }
                throw joinErr
            }

            val spaceSnap = db.collection(COL_SPACES).document(spaceId).get().await()
            val updatedMembers = (spaceSnap.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?.take(2) ?: listOf(ownerId, uid)

            val memberDocId = "${spaceId}_$uid"
            db.collection(COL_MEMBERS).document(memberDocId).set(
                mapOf(
                    "spaceId" to spaceId,
                    "userId" to uid,
                    "ownerId" to ownerId,
                    "displayName" to memberDisplayName.trim().ifBlank { "Member" }.take(80),
                    "gender" to safeGender,
                    "role" to "member",
                    "sharedViewerUids" to updatedMembers,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection(COL_USERS).document(uid).update(
                mapOf(
                    "activeSpaceId" to spaceId,
                    "connectionMode" to "separate",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(spaceName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_INVITES/$cleanCode")
            Result.failure(e)
        }
    }

    suspend fun regenerateInviteCode(space: SharedSpace): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (space.ownerId != uid) return Result.failure(IllegalAccessException("Only the space owner can regenerate codes."))
        val newCode = generateInviteCode()
        return try {
            val batch = db.batch()
            if (space.inviteCode.isNotBlank()) {
                batch.delete(db.collection(COL_INVITES).document(space.inviteCode))
            }
            batch.set(
                db.collection(COL_INVITES).document(newCode),
                mapOf(
                    "code" to newCode,
                    "spaceId" to space.id,
                    "ownerId" to uid,
                    "spaceName" to space.name,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection(COL_SPACES).document(space.id),
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_SPACES/${space.id}")
            Result.failure(e)
        }
    }

    suspend fun removeMember(space: SharedSpace, targetUid: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (space.ownerId != uid || targetUid == uid) {
            return Result.failure(IllegalArgumentException("Cannot remove this member."))
        }
        val remaining = space.memberUids.filter { it != targetUid }
        return try {
            db.collection(COL_SPACES).document(space.id).update(
                mapOf(
                    "memberUids" to remaining,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection(COL_MEMBERS).document("${space.id}_$targetUid").delete().await()
            // Update owner's member doc viewer list
            db.collection(COL_MEMBERS).document("${space.id}_$uid").update(
                mapOf(
                    "sharedViewerUids" to remaining,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            // Revoke targetUid from all owner's shared activity docs immediately
            syncViewersAcrossAllOwnCollections(uid, space.id, remaining)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_SPACES/${space.id}")
            Result.failure(e)
        }
    }

    suspend fun leaveSharedSpace(space: SharedSpace): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            if (space.ownerId == uid) {
                if (space.inviteCode.isNotBlank()) {
                    runCatching { db.collection(COL_INVITES).document(space.inviteCode).delete().await() }
                }
                runCatching { db.collection(COL_MEMBERS).document("${space.id}_$uid").delete().await() }
                db.collection(COL_SPACES).document(space.id).delete().await()
            } else {
                val remaining = space.memberUids.filter { it != uid }
                db.collection(COL_SPACES).document(space.id).update(
                    mapOf(
                        "memberUids" to remaining,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                runCatching { db.collection(COL_MEMBERS).document("${space.id}_$uid").delete().await() }
            }
            db.collection(COL_USERS).document(uid).update(
                mapOf("activeSpaceId" to "", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            // Revoke sharing on own records
            syncViewersAcrossAllOwnCollections(uid, "", emptyList())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_SPACES/${space.id}")
            Result.failure(e)
        }
    }

    suspend fun syncMemberRosterViewers(space: SharedSpace) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val myMemberDoc = db.collection(COL_MEMBERS).document("${space.id}_$uid")
            val snap = myMemberDoc.get().await()
            if (snap.exists()) {
                val existingViewers = (snap.get("sharedViewerUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                if (existingViewers.toSet() != space.memberUids.toSet()) {
                    myMemberDoc.update(
                        mapOf(
                            "sharedViewerUids" to space.memberUids.take(5),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    syncViewersAcrossAllOwnCollections(uid, space.id, space.memberUids.take(5))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-fatal sync catch
        }
    }

    private suspend fun syncViewersAcrossAllOwnCollections(uid: String, spaceId: String, memberUids: List<String>) {
        val collections = listOf(
            COL_SCHEDULES, COL_TASKS, COL_MONTHLY_GOALS, COL_WEEKLY_GOALS, COL_SHARED_COMPLETIONS,
            COL_FOOD, COL_MILK, COL_PROTEIN, COL_WATER, COL_SLEEP, COL_ALARMS, COL_EMOTIONS,
            COL_PERIODS, COL_NOTIFICATIONS, COL_SLEEP_STATUSES, COL_WATCH_ROOMS
        )
        for (col in collections) {
            try {
                val snap = db.collection(col).whereEqualTo("userId", uid).get().await()
                if (snap.isEmpty) continue
                val batch = db.batch()
                var count = 0
                for (doc in snap.documents) {
                    val isPrivateOnly = doc.getBoolean("privateOnly") == true
                    val scope = doc.getString("planningScope") ?: "PERSONAL"
                    val perm = doc.getString("sharingPermission") ?: "PRIVATE"
                    val shouldShare = !isPrivateOnly && (perm == "SHARED" || scope == "COMMON" || col == COL_SHARED_COMPLETIONS)
                    val newViewers = if (shouldShare && memberUids.isNotEmpty() && spaceId.isNotBlank()) {
                        memberUids.take(2)
                    } else {
                        emptyList()
                    }
                    val newPerm = if (newViewers.isEmpty()) "PRIVATE" else "SHARED"
                    batch.update(
                        doc.reference,
                        mapOf(
                            "sharedSpaceId" to if (newViewers.isEmpty()) "" else spaceId,
                            "sharingPermission" to newPerm,
                            "sharedViewerUids" to newViewers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    count++
                    if (count >= 400) break
                }
                if (count > 0) batch.commit().await()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun updateCategorySharingPermission(
        profileField: String,
        collectionName: String,
        enabled: Boolean,
        space: SharedSpace?
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection(COL_USERS).document(uid).update(
                mapOf(
                    profileField to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val snap = db.collection(collectionName).whereEqualTo("userId", uid).get().await()
            if (!snap.isEmpty) {
                val activeMembers = if (space != null && space.memberUids.isNotEmpty()) space.memberUids.take(2) else emptyList()
                val batch = db.batch()
                snap.documents.take(400).forEach { doc ->
                    val isPrivateOnly = doc.getBoolean("privateOnly") == true
                    val isCommon = doc.getString("planningScope") == "COMMON"
                    val shareDoc = when {
                        isCommon -> activeMembers.isNotEmpty()
                        isPrivateOnly -> false
                        else -> enabled && activeMembers.isNotEmpty()
                    }
                    val viewers = if (shareDoc) activeMembers else emptyList()
                    val perm = if (shareDoc) "SHARED" else "PRIVATE"
                    batch.update(
                        doc.reference,
                        mapOf(
                            "sharedSpaceId" to if (shareDoc) (space?.id ?: "") else "",
                            "sharingPermission" to perm,
                            "sharedViewerUids" to viewers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, collectionName)
            Result.failure(e)
        }
    }

    // --- STREAMS FOR ALL 11 ACTIVITY COLLECTIONS (OWN + SHARED) ---

    fun observeOwnSchedules(uid: String) = observeOwnCollection(COL_SCHEDULES, uid, DailySchedule::class.java)
    fun observeSharedSchedules(uid: String) = observeSharedCollection(COL_SCHEDULES, uid, DailySchedule::class.java)

    fun observeOwnTasks(uid: String) = observeOwnCollection(COL_TASKS, uid, TaskItem::class.java)
    fun observeSharedTasks(uid: String) = observeSharedCollection(COL_TASKS, uid, TaskItem::class.java)

    fun observeOwnMonthlyGoals(uid: String) = observeOwnCollection(COL_MONTHLY_GOALS, uid, MonthlyGoal::class.java)
    fun observeSharedMonthlyGoals(uid: String) = observeSharedCollection(COL_MONTHLY_GOALS, uid, MonthlyGoal::class.java)

    fun observeOwnWeeklyGoals(uid: String) = observeOwnCollection(COL_WEEKLY_GOALS, uid, WeeklyGoal::class.java)
    fun observeSharedWeeklyGoals(uid: String) = observeSharedCollection(COL_WEEKLY_GOALS, uid, WeeklyGoal::class.java)

    fun observeOwnSharedCompletions(uid: String) = observeOwnCollection(COL_SHARED_COMPLETIONS, uid, SharedCompletionRecord::class.java)
    fun observeSharedCompletions(uid: String) = observeSharedCollection(COL_SHARED_COMPLETIONS, uid, SharedCompletionRecord::class.java)

    fun observeOwnSyllabus(uid: String) = observeOwnCollection(COL_SYLLABUS, uid, SyllabusSubjectRecord::class.java)
    fun observeSharedSyllabus(uid: String) = observeSharedCollection(COL_SYLLABUS, uid, SyllabusSubjectRecord::class.java)

    fun observeLocalCachedSyllabus(uid: String): Flow<List<SyllabusSubjectRecord>> =
        localDb.syllabusDao().observeForUser(uid).map { rows ->
            rows.map { it.toModel() }
        }

    fun observeOwnFood(uid: String) = observeOwnCollection(COL_FOOD, uid, FoodEntry::class.java)
    fun observeSharedFood(uid: String) = observeSharedCollection(COL_FOOD, uid, FoodEntry::class.java)

    fun observeOwnMilk(uid: String) = observeOwnCollection(COL_MILK, uid, MilkEntry::class.java)
    fun observeSharedMilk(uid: String) = observeSharedCollection(COL_MILK, uid, MilkEntry::class.java)

    fun observeOwnProtein(uid: String) = observeOwnCollection(COL_PROTEIN, uid, ProteinEntry::class.java)
    fun observeSharedProtein(uid: String) = observeSharedCollection(COL_PROTEIN, uid, ProteinEntry::class.java)

    fun observeOwnWater(uid: String) = observeOwnCollection(COL_WATER, uid, WaterEntry::class.java)
    fun observeSharedWater(uid: String) = observeSharedCollection(COL_WATER, uid, WaterEntry::class.java)

    fun observeOwnSleep(uid: String) = observeOwnCollection(COL_SLEEP, uid, SleepRecord::class.java)
    fun observeSharedSleep(uid: String) = observeSharedCollection(COL_SLEEP, uid, SleepRecord::class.java)

    fun observeOwnAlarms(uid: String) = observeOwnCollection(COL_ALARMS, uid, AlarmRecord::class.java)
    fun observeSharedAlarms(uid: String) = observeSharedCollection(COL_ALARMS, uid, AlarmRecord::class.java)

    fun observeOwnEmotions(uid: String) = observeOwnCollection(COL_EMOTIONS, uid, EmotionRecord::class.java)
    fun observeSharedEmotions(uid: String) = observeSharedCollection(COL_EMOTIONS, uid, EmotionRecord::class.java)

    fun observeOwnPeriods(uid: String) = observeOwnCollection(COL_PERIODS, uid, PeriodRecord::class.java)
    fun observeSharedPeriods(uid: String) = observeSharedCollection(COL_PERIODS, uid, PeriodRecord::class.java)

    fun observeSharedNotifications(uid: String) = observeSharedCollection(COL_NOTIFICATIONS, uid, NotificationRecord::class.java)

    fun observeOwnRemoteRings(uid: String) = observeOwnCollection(COL_REMOTE_RINGS, uid, RemoteRingRecord::class.java)
    fun observeSharedRemoteRings(uid: String) = observeSharedCollection(COL_REMOTE_RINGS, uid, RemoteRingRecord::class.java)

    fun observeSharedSleepStatuses(uid: String) = observeSharedCollection(COL_SLEEP_STATUSES, uid, SleepStatusRecord::class.java)

    fun observeOwnWatchRooms(uid: String) = observeOwnCollection(COL_WATCH_ROOMS, uid, WatchRoomRecord::class.java)
    fun observeSharedWatchRooms(uid: String) = observeSharedCollection(COL_WATCH_ROOMS, uid, WatchRoomRecord::class.java)

    fun observeOwnWatchIce(uid: String) = observeOwnCollection(COL_WATCH_ICE, uid, WatchIceCandidateRecord::class.java)
    fun observeSharedWatchIce(uid: String) = observeSharedCollection(COL_WATCH_ICE, uid, WatchIceCandidateRecord::class.java)

    fun observeOwnMusicRooms(uid: String) = observeOwnCollection(COL_MUSIC_ROOMS, uid, MusicRoomRecord::class.java)
    fun observeSharedMusicRooms(uid: String) = observeSharedCollection(COL_MUSIC_ROOMS, uid, MusicRoomRecord::class.java)

    fun observeOwnMusicPlaylists(uid: String) = observeOwnCollection(COL_MUSIC_PLAYLISTS, uid, MusicPlaylistRecord::class.java)
    fun observeSharedMusicPlaylists(uid: String) = observeSharedCollection(COL_MUSIC_PLAYLISTS, uid, MusicPlaylistRecord::class.java)
    fun observeLocalMusicPlaylists(uid: String): Flow<List<CachedMusicPlaylistEntity>> =
        localDb.musicPlaylistDao().observeForUser(uid)

    fun observeDownloadedTracks(uid: String): Flow<List<DownloadedTrackEntity>> =
        localDb.downloadedTrackDao().observeForUser(uid)

    suspend fun getDownloadedTrack(trackId: String): DownloadedTrackEntity? =
        withContext(Dispatchers.IO) { localDb.downloadedTrackDao().getByTrackId(trackId) }

    suspend fun saveDownloadedTrack(entity: DownloadedTrackEntity) {
        withContext(Dispatchers.IO) { localDb.downloadedTrackDao().upsert(entity) }
    }

    suspend fun deleteDownloadedTrackMeta(trackId: String) {
        withContext(Dispatchers.IO) { localDb.downloadedTrackDao().deleteByTrackId(trackId) }
    }

    suspend fun mirrorMusicPlaylistsToRoom(playlists: List<MusicPlaylistRecord>) {
        if (playlists.isEmpty()) return
        withContext(Dispatchers.IO) {
            val entities = playlists.filter { it.id.isNotBlank() }.map { rec ->
                CachedMusicPlaylistEntity(
                    id = rec.id,
                    userId = rec.userId,
                    authorName = rec.authorName,
                    sharedSpaceId = rec.sharedSpaceId,
                    sharingPermission = rec.sharingPermission,
                    sharedViewerUidsCsv = rec.sharedViewerUids.joinToString(","),
                    playlistName = rec.playlistName,
                    emoji = rec.emoji.ifBlank { "🎵" },
                    isLikedPlaylist = rec.isLikedPlaylist,
                    tracksJson = rec.tracksJson.ifBlank { "[]" },
                    trackCount = rec.trackCount.toInt().coerceAtLeast(0),
                    updatedAtMillis = (rec.updatedAt?.seconds ?: (System.currentTimeMillis() / 1000L)) * 1000L
                )
            }
            if (entities.isNotEmpty()) {
                localDb.musicPlaylistDao().upsertAll(entities)
            }
        }
    }

    fun observeLocalAlarmHistory(): Flow<List<AlarmHistoryEntity>> = localDb.alarmDao().observeHistory()
    fun observeOfflineCachedCount(uid: String): Flow<Int> = localDb.cacheDao().observeCachedCount(uid)
    fun observePendingSyncCount(uid: String): Flow<Int> = localDb.pendingSyncDao().observePendingCount(uid)

    // --- Smart Personal Planner Room Storage (100% offline-first) ---
    fun observeAllHabitLogs(): Flow<List<HabitLogEntity>> = localDb.habitLogDao().observeAll()
    suspend fun upsertHabitLog(entry: HabitLogEntity) = withContext(Dispatchers.IO) {
        localDb.habitLogDao().upsert(entry)
    }
    suspend fun deleteHabitLogsForSchedule(scheduleId: String) = withContext(Dispatchers.IO) {
        localDb.habitLogDao().deleteForSchedule(scheduleId)
    }

    fun observeAllRoutineVersions(): Flow<List<RoutineVersionEntity>> = localDb.routineVersionDao().observeAll()
    suspend fun getRoutineVersions(scheduleId: String): List<RoutineVersionEntity> = withContext(Dispatchers.IO) {
        localDb.routineVersionDao().getForSchedule(scheduleId)
    }
    suspend fun upsertRoutineVersion(version: RoutineVersionEntity) = withContext(Dispatchers.IO) {
        localDb.routineVersionDao().upsert(version)
    }
    suspend fun deleteRoutineVersionsForSchedule(scheduleId: String) = withContext(Dispatchers.IO) {
        localDb.routineVersionDao().deleteForSchedule(scheduleId)
    }

    fun observeAllGoalSubtasks(): Flow<List<GoalSubtaskEntity>> = localDb.goalSubtaskDao().observeAll()
    suspend fun getGoalSubtasks(goalId: String): List<GoalSubtaskEntity> = withContext(Dispatchers.IO) {
        localDb.goalSubtaskDao().getForGoal(goalId)
    }
    suspend fun upsertGoalSubtask(subtask: GoalSubtaskEntity) = withContext(Dispatchers.IO) {
        localDb.goalSubtaskDao().upsert(subtask)
    }
    suspend fun deleteGoalSubtask(subtaskId: String) = withContext(Dispatchers.IO) {
        localDb.goalSubtaskDao().deleteById(subtaskId)
    }
    suspend fun deleteGoalSubtasksForGoal(goalId: String) = withContext(Dispatchers.IO) {
        localDb.goalSubtaskDao().deleteForGoal(goalId)
    }

    suspend fun mirrorSyllabusToRoom(subjects: List<SyllabusSubjectRecord>) {
        if (subjects.isEmpty()) return
        withContext(Dispatchers.IO) {
            val entities = subjects.filter { it.id.isNotBlank() }.map { it.toRoomEntity(pendingSync = false) }
            if (entities.isNotEmpty()) {
                localDb.syllabusDao().upsertAll(entities)
            }
        }
    }

    suspend fun clearLocalOfflineCache(userId: String) {
        withContext(Dispatchers.IO) {
            localDb.cacheDao().clearUserCache(userId)
            localDb.snapshotDao().clearForUser(userId)
            localDb.alarmDao().clearHistory()
        }
    }

    private fun mapToSafeJson(raw: Map<String, Any?>): String {
        val obj = JSONObject()
        raw.forEach { (k, v) ->
            when (v) {
                null, is FieldValue -> Unit
                is List<*> -> {
                    val arr = JSONArray()
                    v.forEach { item -> arr.put(item) }
                    obj.put(k, arr)
                }
                else -> obj.put(k, v)
            }
        }
        return obj.toString()
    }

    private fun jsonToFirestoreMap(json: String): Map<String, Any> {
        val obj = JSONObject(json)
        val map = mutableMapOf<String, Any>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.opt(k) ?: continue
            if (v == JSONObject.NULL) continue
            map[k] = when (v) {
                is JSONArray -> {
                    val list = mutableListOf<Any>()
                    for (i in 0 until v.length()) {
                        val el = v.opt(i) ?: continue
                        list.add(if (el is Int) el.toLong() else el)
                    }
                    list
                }
                is Int -> v.toLong()
                else -> v
            }
        }
        return map
    }

    private suspend fun saveLocalOfflineRecord(
        userId: String,
        collection: String,
        docId: String,
        recordDate: String,
        summaryText: String,
        operation: String,
        payload: Map<String, Any?>
    ) {
        val json = mapToSafeJson(payload)
        withContext(Dispatchers.IO) {
            if (operation == "DELETE") {
                localDb.snapshotDao().deleteOne(userId, collection, docId)
            } else {
                localDb.snapshotDao().upsert(
                    OfflineSnapshotEntity(
                        snapshotKey = "${userId}_${collection}_$docId",
                        userId = userId,
                        collectionName = collection,
                        docId = docId,
                        recordDate = recordDate,
                        payloadJson = json
                    )
                )
                localDb.cacheDao().upsertRecords(
                    listOf(
                        CachedRecordEntity(
                            cacheKey = "${collection}_$docId",
                            collectionName = collection,
                            docId = docId,
                            userId = userId,
                            recordDate = recordDate,
                            summaryText = summaryText
                        )
                    )
                )
            }
            if (!NetworkMonitor.isOnlineNow(appContext) && collection != COL_WATCH_ICE && collection != COL_WATCH_ROOMS) {
                localDb.pendingSyncDao().enqueue(
                    PendingSyncEntity(
                        queueKey = "${collection}_$docId",
                        userId = userId,
                        collectionName = collection,
                        docId = docId,
                        operation = operation,
                        payloadJson = json
                    )
                )
            }
        }
    }

    /** Silently flushes queued offline Room writes to Firestore whenever internet connectivity returns. */
    suspend fun flushPendingSyncQueue(userId: String): Int {
        if (userId.isBlank() || !NetworkMonitor.isOnlineNow(appContext)) return 0
        val pending = withContext(Dispatchers.IO) {
            localDb.pendingSyncDao().getPendingForUser(userId)
        }
        if (pending.isEmpty()) return 0
        var flushed = 0
        for (item in pending) {
            if (!NetworkMonitor.isOnlineNow(appContext)) break
            val ref = db.collection(item.collectionName).document(item.docId)
            val result = runCatching {
                when (item.operation) {
                    "DELETE" -> withTimeoutOrNull(4_000L) { ref.delete().await() }
                    "UPDATE" -> {
                        val fields = jsonToFirestoreMap(item.payloadJson) + ("updatedAt" to FieldValue.serverTimestamp())
                        withTimeoutOrNull(4_000L) { ref.update(fields).await() }
                    }
                    else -> {
                        val fields = jsonToFirestoreMap(item.payloadJson) +
                            ("createdAt" to FieldValue.serverTimestamp()) +
                            ("updatedAt" to FieldValue.serverTimestamp())
                        val exists = runCatching { ref.get(Source.SERVER).await().exists() }.getOrDefault(false)
                        if (exists) {
                            val updateOnly = fields - "createdAt"
                            withTimeoutOrNull(4_000L) { ref.update(updateOnly).await() }
                        } else {
                            withTimeoutOrNull(4_000L) { ref.set(fields).await() }
                        }
                    }
                }
            }
            withContext(Dispatchers.IO) {
                if (result.isSuccess) {
                    localDb.pendingSyncDao().remove(item.queueKey)
                    flushed++
                } else if (item.retryCount >= 4) {
                    // Drop permanently invalid stale queue item after retries
                    localDb.pendingSyncDao().remove(item.queueKey)
                } else {
                    localDb.pendingSyncDao().incrementRetry(item.queueKey)
                }
            }
        }
        return flushed
    }

    private fun CachedSyllabusEntity.toModel(): SyllabusSubjectRecord = SyllabusSubjectRecord(
        id = id,
        userId = userId,
        authorName = authorName,
        sharedSpaceId = sharedSpaceId,
        sharingPermission = sharingPermission,
        sharedViewerUids = sharedViewerUidsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
        recordDate = recordDate,
        subjectName = subjectName,
        paperCode = paperCode,
        examDate = examDate,
        unitsJson = unitsJson,
        totalSubUnits = totalSubUnits,
        completedSubUnits = completedSubUnits,
        sourceType = sourceType,
        planningScope = planningScope,
        privateOnly = privateOnly
    )

    private fun SyllabusSubjectRecord.toRoomEntity(pendingSync: Boolean = false): CachedSyllabusEntity =
        CachedSyllabusEntity(
            id = id,
            userId = userId,
            authorName = authorName,
            sharedSpaceId = sharedSpaceId,
            sharingPermission = sharingPermission,
            sharedViewerUidsCsv = sharedViewerUids.joinToString(","),
            recordDate = recordDate,
            subjectName = subjectName,
            paperCode = paperCode,
            examDate = examDate,
            unitsJson = unitsJson,
            totalSubUnits = totalSubUnits,
            completedSubUnits = completedSubUnits,
            sourceType = sourceType,
            planningScope = planningScope,
            privateOnly = privateOnly,
            pendingSync = pendingSync,
            updatedAtMillis = System.currentTimeMillis()
        )

    // --- GENERIC SAFE WRITE/UPDATE/DELETE HELPERS ---

    private fun sharingMeta(
        profile: UserProfile?,
        space: SharedSpace?,
        categoryShared: Boolean
    ): Triple<String, String, List<String>> {
        val spaceId = space?.id.orEmpty()
        val viewers = if (categoryShared && space != null && space.memberUids.isNotEmpty()) {
            space.memberUids.filter { it.isNotBlank() }.distinct().take(2)
        } else {
            emptyList()
        }
        val perm = if (viewers.isNotEmpty()) "SHARED" else "PRIVATE"
        return Triple(spaceId, perm, viewers)
    }

    private suspend fun createDoc(
        collection: String,
        fields: Map<String, Any?>,
        profile: UserProfile?,
        space: SharedSpace?,
        categoryShared: Boolean,
        recordDate: String,
        notifyTitle: String? = null,
        notifyMessage: String? = null,
        notifyCategory: String = "shared",
        customDocId: String? = null
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docRef = if (customDocId != null) db.collection(collection).document(customDocId) else db.collection(collection).document()
        val (spaceId, perm, viewers) = sharingMeta(profile, space, categoryShared)
        val author = (profile?.displayName ?: auth.currentUser?.displayName ?: "Member").trim().ifBlank { "Member" }.take(80)
        val payload = cleanMap(
            mapOf(
                "userId" to uid,
                "authorName" to author,
                "sharedSpaceId" to spaceId,
                "sharingPermission" to perm,
                "sharedViewerUids" to viewers,
                "recordDate" to recordDate,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ) + fields
        )
        return try {
            // Strict offline-first: save immediately to Room DB & enqueue if offline before Firestore call
            saveLocalOfflineRecord(
                userId = uid,
                collection = collection,
                docId = docRef.id,
                recordDate = recordDate,
                summaryText = notifyMessage ?: collection,
                operation = "SET",
                payload = payload
            )
            awaitWriteOfflineSafe(docRef.set(payload), OperationType.CREATE, "$collection/${docRef.id}")
            // Emit real-time shared notification record for connected member (non-blocking offline)
            if (perm == "SHARED" && viewers.size > 1 && !notifyTitle.isNullOrBlank() && !notifyMessage.isNullOrBlank()) {
                runCatching {
                    val notifRef = db.collection(COL_NOTIFICATIONS).document()
                    awaitWriteOfflineSafe(
                        notifRef.set(
                            mapOf(
                                "userId" to uid,
                                "authorName" to author,
                                "sharedSpaceId" to spaceId,
                                "sharingPermission" to "SHARED",
                                "sharedViewerUids" to viewers,
                                "recordDate" to recordDate,
                                "category" to notifyCategory.take(40),
                                "title" to notifyTitle.take(120),
                                "message" to "$author: $notifyMessage".take(300),
                                "entryTime" to DateTimeUtils.nowTime(),
                                "read" to false,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ),
                        OperationType.CREATE,
                        "$COL_NOTIFICATIONS/${notifRef.id}"
                    )
                }
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!NetworkMonitor.isOnlineNow(appContext)) {
                // Already persisted in Room & queued for sync when internet returns
                return Result.success(docRef.id)
            }
            handleFirestoreError(e, OperationType.CREATE, "$collection/${docRef.id}")
            Result.failure(e)
        }
    }

    private suspend fun updateDoc(collection: String, docId: String, updates: Map<String, Any?>): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (docId.isBlank()) return Result.failure(IllegalArgumentException("Blank document ID"))
        val path = "$collection/$docId"
        return try {
            val payload = cleanMap(updates + ("updatedAt" to FieldValue.serverTimestamp()))
            saveLocalOfflineRecord(
                userId = uid,
                collection = collection,
                docId = docId,
                recordDate = (updates["recordDate"] as? String).orEmpty().ifBlank { DateTimeUtils.todayDate() },
                summaryText = collection,
                operation = "UPDATE",
                payload = payload
            )
            awaitWriteOfflineSafe(db.collection(collection).document(docId).update(payload), OperationType.UPDATE, path)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!NetworkMonitor.isOnlineNow(appContext)) {
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDoc(collection: String, docId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (docId.isBlank()) return Result.failure(IllegalArgumentException("Blank document ID"))
        val path = "$collection/$docId"
        return try {
            saveLocalOfflineRecord(
                userId = uid,
                collection = collection,
                docId = docId,
                recordDate = DateTimeUtils.todayDate(),
                summaryText = collection,
                operation = "DELETE",
                payload = emptyMap()
            )
            awaitWriteOfflineSafe(db.collection(collection).document(docId).delete(), OperationType.DELETE, path)
            if (collection == COL_ALARMS) {
                AlarmScheduler.cancelAlarm(appContext, docId)
                withContext(Dispatchers.IO) { localDb.alarmDao().deleteAlarmById(docId) }
            } else if (collection == COL_SYLLABUS) {
                withContext(Dispatchers.IO) { localDb.syllabusDao().deleteById(docId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!NetworkMonitor.isOnlineNow(appContext)) {
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- DOMAIN SPECIFIC CREATE / UPDATE METHODS ---

    suspend fun emitSharedNotification(
        profile: UserProfile?,
        space: SharedSpace?,
        title: String,
        message: String,
        category: String,
        recordDate: String = DateTimeUtils.todayDate()
    ) {
        val uid = auth.currentUser?.uid ?: return
        val (_, perm, viewers) = sharingMeta(profile, space, space != null && space.memberUids.size > 1)
        if (perm != "SHARED" || viewers.size <= 1) return
        val author = (profile?.displayName ?: auth.currentUser?.displayName ?: "Member")
            .trim().ifBlank { "Member" }.take(80)
        runCatching {
            val notifRef = db.collection(COL_NOTIFICATIONS).document()
            awaitWriteOfflineSafe(
                notifRef.set(
                    mapOf(
                        "userId" to uid,
                        "authorName" to author,
                        "sharedSpaceId" to (space?.id ?: ""),
                        "sharingPermission" to "SHARED",
                        "sharedViewerUids" to viewers.take(2),
                        "recordDate" to recordDate.take(10),
                        "category" to category.take(40),
                        "title" to title.take(120),
                        "message" to "$author: $message".take(300),
                        "entryTime" to DateTimeUtils.nowTime(),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ),
                OperationType.CREATE,
                "$COL_NOTIFICATIONS/${notifRef.id}"
            )
        }
    }

    suspend fun upsertSharedCompletion(
        itemType: String,
        itemId: String,
        status: String,
        recordDate: String,
        progressValue: Double = 0.0,
        profile: UserProfile?,
        space: SharedSpace?,
        itemTitle: String = ""
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeType = if (itemType in listOf("SCHEDULE", "TASK", "MONTHLY_GOAL", "WEEKLY_GOAL", "SYLLABUS_TOPIC")) itemType else "SCHEDULE"
        val safeStatus = if (status in listOf("PENDING", "COMPLETED", "SKIPPED", "MISSED", "IN_PROGRESS")) status else "PENDING"
        val cleanItemId = itemId.trim().take(120)
        if (cleanItemId.isBlank()) return Result.failure(IllegalArgumentException("Blank item ID"))
        val docId = "${safeType}_${cleanItemId}_$uid"
        val docRef = db.collection(COL_SHARED_COMPLETIONS).document(docId)
        val (spaceId, perm, viewers) = sharingMeta(profile, space, space != null && space.memberUids.isNotEmpty())
        val author = (profile?.displayName ?: auth.currentUser?.displayName ?: "Member")
            .trim().ifBlank { "Member" }.take(80)
        val completedDate = if (safeStatus == "COMPLETED") DateTimeUtils.todayDate() else ""
        val prefs = appContext.getSharedPreferences("bhindla_shared_comp_cache", Context.MODE_PRIVATE)
        val createdKey = "exists_$docId"

        return try {
            val snap = getDocOfflineSafe(docRef)
            if (snap?.exists() == true) {
                prefs.edit().putBoolean(createdKey, true).apply()
            }
            val exists = snap?.exists() == true || prefs.getBoolean(createdKey, false)
            val baseFields = mapOf(
                "authorName" to author,
                "sharedSpaceId" to spaceId,
                "sharingPermission" to perm,
                "sharedViewerUids" to viewers.take(2),
                "recordDate" to recordDate.ifBlank { DateTimeUtils.todayDate() }.take(10),
                "itemType" to safeType,
                "itemId" to cleanItemId,
                "status" to safeStatus,
                "completedDate" to completedDate,
                "progressValue" to progressValue.coerceIn(0.0, 1000000.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                awaitWriteOfflineSafe(docRef.update(baseFields), OperationType.UPDATE, "$COL_SHARED_COMPLETIONS/$docId")
            } else {
                awaitWriteOfflineSafe(
                    docRef.set(
                        baseFields + mapOf(
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ),
                    OperationType.CREATE,
                    "$COL_SHARED_COMPLETIONS/$docId"
                )
                prefs.edit().putBoolean(createdKey, true).apply()
            }
            if (itemTitle.isNotBlank() && safeStatus in listOf("COMPLETED", "SKIPPED")) {
                val notifCat = if (safeType == "SCHEDULE") "common_schedule" else "common_tasks"
                val verb = if (safeStatus == "COMPLETED") "completed" else "skipped"
                emitSharedNotification(
                    profile = profile,
                    space = space,
                    title = "Common Activity Update",
                    message = "$verb \"$itemTitle\"",
                    category = notifCat,
                    recordDate = recordDate
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_SHARED_COMPLETIONS/$docId")
            Result.failure(e)
        }
    }

    private fun normalizeIsoDateOrToday(raw: String): String {
        val trimmed = raw.trim()
        return if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(trimmed)) trimmed else DateTimeUtils.todayDate()
    }

    private fun normalizeTimeSlot(raw: String, fallback: String): String {
        val trimmed = raw.trim()
        val formatted = if (trimmed.isBlank()) fallback else DateTimeUtils.formatTo12Hour(trimmed).trim()
        val safe = if (formatted.length in 4..10) formatted else fallback
        return safe.take(10)
    }

    private fun normalizeRepeatDays(days: List<Long>): List<Long> =
        days.filter { it in 1L..7L }.distinct().sorted().take(7)

    suspend fun saveSchedule(
        existingId: String?,
        title: String,
        description: String,
        startTime: String,
        endTime: String,
        status: String,
        repeatDays: List<Long>,
        reminderEnabled: Boolean,
        recordDate: String,
        profile: UserProfile?,
        space: SharedSpace?,
        linkedTaskId: String = "",
        linkedTaskTitle: String = "",
        planningScope: String = "PERSONAL",
        category: String = "OTHER",
        priority: String = "MEDIUM",
        privateOnly: Boolean = false,
        isOwnDoc: Boolean = true,
        notifyChangeReason: String? = null
    ): Result<String> {
        val safeStatus = if (status in listOf("PENDING", "COMPLETED", "SKIPPED")) status else "PENDING"
        val safeScope = if (planningScope == "COMMON") "COMMON" else "PERSONAL"
        val safeCategory = if (category in listOf("STUDY", "HEALTH", "FITNESS", "PERSONAL", "WORK", "FINANCIAL", "OTHER")) category else "OTHER"
        val safePriority = if (priority in listOf("HIGH", "MEDIUM", "LOW")) priority else "MEDIUM"
        val effectivePrivate = if (safeScope == "COMMON") false else privateOnly
        val safeRecordDate = normalizeIsoDateOrToday(recordDate)
        val safeStart = normalizeTimeSlot(startTime, "07:00 AM")
        val safeEnd = normalizeTimeSlot(endTime, "08:00 AM")
        val safeRepeatDays = normalizeRepeatDays(repeatDays)
        val mutableFields = mutableMapOf<String, Any?>(
            "title" to title.trim().ifBlank { "Activity" }.take(120),
            "description" to description.trim().take(500),
            "startTime" to safeStart,
            "endTime" to safeEnd,
            "status" to safeStatus,
            "repeatDays" to safeRepeatDays,
            "reminderEnabled" to reminderEnabled,
            "recordDate" to safeRecordDate,
            "linkedTaskId" to linkedTaskId.trim().take(128),
            "linkedTaskTitle" to linkedTaskTitle.trim().take(120),
            "category" to safeCategory,
            "priority" to safePriority
        )
        return if (existingId.isNullOrBlank()) {
            mutableFields["planningScope"] = safeScope
            mutableFields["privateOnly"] = effectivePrivate
            val shouldShare = if (safeScope == "COMMON") {
                space != null && space.memberUids.isNotEmpty()
            } else {
                !effectivePrivate && (profile?.shareSchedule ?: true)
            }
            createDoc(
                COL_SCHEDULES, mutableFields, profile, space, shouldShare, safeRecordDate,
                notifyTitle = if (safeScope == "COMMON") "Common Activity Added" else "Schedule Updated",
                notifyMessage = "${title.trim()} ($safeStart–$safeEnd)",
                notifyCategory = if (safeScope == "COMMON") "common_schedule" else "friend_activity"
            )
        } else {
            if (isOwnDoc && safeScope == "PERSONAL") {
                mutableFields["privateOnly"] = effectivePrivate
                val shouldShare = !effectivePrivate && (profile?.shareSchedule ?: true)
                val (spaceId, perm, viewers) = sharingMeta(profile, space, shouldShare)
                mutableFields["sharedSpaceId"] = if (shouldShare) spaceId else ""
                mutableFields["sharingPermission"] = perm
                mutableFields["sharedViewerUids"] = viewers.distinct().take(2)
            }
            val res = updateDoc(COL_SCHEDULES, existingId, mutableFields).map { existingId }
            if (res.isSuccess && safeScope == "COMMON" && !notifyChangeReason.isNullOrBlank()) {
                emitSharedNotification(
                    profile = profile,
                    space = space,
                    title = "Common Schedule Changed",
                    message = notifyChangeReason,
                    category = "common_schedule",
                    recordDate = safeRecordDate
                )
            }
            res
        }
    }

    suspend fun updateScheduleDates(scheduleIds: List<String>, newRecordDate: String): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val validIds = scheduleIds.filter { it.isNotBlank() }.distinct()
        if (validIds.isEmpty()) return Result.success(Unit)
        val safeDate = normalizeIsoDateOrToday(newRecordDate)
        return try {
            for (id in validIds) {
                updateDoc(COL_SCHEDULES, id, mapOf("recordDate" to safeDate))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, COL_SCHEDULES)
            Result.failure(e)
        }
    }

    suspend fun saveTask(
        existingId: String?,
        title: String,
        description: String,
        dueTime: String,
        priority: String,
        status: String,
        recordDate: String,
        profile: UserProfile?,
        space: SharedSpace?,
        category: String = "OTHER",
        startDate: String = "",
        deadlineDate: String = "",
        reminderEnabled: Boolean = false,
        monthlyGoalId: String = "",
        weeklyGoalId: String = "",
        originalRecordDate: String = "",
        carryForwardCount: Long = 0L,
        carryForwardHistory: List<String> = emptyList(),
        completedDate: String = "",
        planningScope: String = "PERSONAL",
        privateOnly: Boolean = false,
        isOwnDoc: Boolean = true,
        notifyChangeReason: String? = null
    ): Result<String> {
        val safePriority = if (priority in listOf("HIGH", "MEDIUM", "LOW")) priority else "MEDIUM"
        val safeStatus = if (status in listOf("PENDING", "COMPLETED", "MISSED", "SKIPPED")) status else "PENDING"
        val safeCategory = if (category in listOf("STUDY", "HEALTH", "FITNESS", "PERSONAL", "WORK", "FINANCIAL", "OTHER")) category else "OTHER"
        val safeScope = if (planningScope == "COMMON") "COMMON" else "PERSONAL"
        val effectivePrivate = if (safeScope == "COMMON") false else privateOnly
        val safeRecordDate = normalizeIsoDateOrToday(recordDate)
        val cleanOrig = originalRecordDate.trim().takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) } ?: safeRecordDate
        val cleanStart = startDate.trim().takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) }.orEmpty()
        val cleanDeadline = deadlineDate.trim().takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) } ?: safeRecordDate
        val cleanCompletedDate = if (safeStatus == "COMPLETED") {
            completedDate.trim().takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) } ?: DateTimeUtils.todayDate()
        } else ""
        val safeDueTime = dueTime.trim().take(10)
        val fields = mutableMapOf<String, Any?>(
            "title" to title.trim().ifBlank { "Task" }.take(120),
            "description" to description.trim().take(500),
            "dueTime" to safeDueTime,
            "priority" to safePriority,
            "status" to safeStatus,
            "recordDate" to safeRecordDate,
            "category" to safeCategory,
            "startDate" to cleanStart,
            "deadlineDate" to cleanDeadline,
            "reminderEnabled" to reminderEnabled,
            "monthlyGoalId" to monthlyGoalId.trim().take(128),
            "weeklyGoalId" to weeklyGoalId.trim().take(128),
            "originalRecordDate" to cleanOrig,
            "carryForwardCount" to carryForwardCount.coerceIn(0L, 1000L),
            "carryForwardHistory" to carryForwardHistory.takeLast(20).map { it.take(120) },
            "completedDate" to cleanCompletedDate
        )
        return if (existingId.isNullOrBlank()) {
            fields["planningScope"] = safeScope
            fields["privateOnly"] = effectivePrivate
            val shouldShare = if (safeScope == "COMMON") {
                space != null && space.memberUids.isNotEmpty()
            } else {
                !effectivePrivate && (profile?.shareTasks ?: true)
            }
            createDoc(
                COL_TASKS, fields, profile, space, shouldShare, safeRecordDate,
                notifyTitle = if (safeScope == "COMMON") "Common Task Added" else "Task Added",
                notifyMessage = "${title.trim()} [$safePriority]",
                notifyCategory = if (safeScope == "COMMON") "common_tasks" else "friend_activity"
            )
        } else {
            if (isOwnDoc && safeScope == "PERSONAL") {
                fields["privateOnly"] = effectivePrivate
                val shouldShare = !effectivePrivate && (profile?.shareTasks ?: true)
                val (spaceId, perm, viewers) = sharingMeta(profile, space, shouldShare)
                fields["sharedSpaceId"] = if (shouldShare) spaceId else ""
                fields["sharingPermission"] = perm
                fields["sharedViewerUids"] = viewers.distinct().take(2)
            }
            val res = updateDoc(COL_TASKS, existingId, fields).map { existingId }
            if (res.isSuccess && safeScope == "COMMON" && !notifyChangeReason.isNullOrBlank()) {
                emitSharedNotification(
                    profile = profile,
                    space = space,
                    title = "Common Task Updated",
                    message = notifyChangeReason,
                    category = "common_tasks",
                    recordDate = safeRecordDate
                )
            }
            res
        }
    }

    suspend fun carryForwardTaskUpdate(
        taskId: String,
        newRecordDate: String,
        originalRecordDate: String,
        deadlineDate: String,
        carryForwardCount: Long,
        carryForwardHistory: List<String>,
        newStatus: String = "PENDING"
    ): Result<Unit> {
        return updateDoc(
            COL_TASKS,
            taskId,
            mapOf(
                "recordDate" to newRecordDate.trim().take(10),
                "originalRecordDate" to originalRecordDate.trim().take(10),
                "deadlineDate" to deadlineDate.trim().take(10),
                "carryForwardCount" to carryForwardCount.coerceIn(0L, 1000L),
                "carryForwardHistory" to carryForwardHistory.takeLast(20).map { it.take(120) },
                "status" to if (newStatus in listOf("PENDING", "COMPLETED", "MISSED", "SKIPPED")) newStatus else "PENDING"
            )
        )
    }

    suspend fun deleteTaskWithUnlink(taskId: String, linkedScheduleIds: List<String>): Result<Unit> {
        val delRes = deleteDoc(COL_TASKS, taskId)
        if (delRes.isSuccess) {
            linkedScheduleIds.filter { it.isNotBlank() }.distinct().forEach { schedId ->
                runCatching {
                    updateDoc(COL_SCHEDULES, schedId, mapOf("linkedTaskId" to "", "linkedTaskTitle" to ""))
                }
            }
        }
        return delRes
    }

    suspend fun saveMonthlyGoal(
        existingId: String?,
        title: String,
        description: String,
        category: String,
        targetYear: Long,
        targetMonth: Long,
        startDate: String,
        endDate: String,
        targetValue: Double,
        completedValue: Double,
        unitLabel: String,
        priority: String,
        status: String,
        reminderEnabled: Boolean,
        profile: UserProfile?,
        space: SharedSpace?,
        planningScope: String = "PERSONAL",
        privateOnly: Boolean = false,
        isOwnDoc: Boolean = true
    ): Result<String> {
        val safeCategory = if (category in listOf("STUDY", "HEALTH", "FITNESS", "PERSONAL", "WORK", "FINANCIAL", "OTHER")) category else "OTHER"
        val safePriority = if (priority in listOf("HIGH", "MEDIUM", "LOW")) priority else "MEDIUM"
        val safeStatus = if (status in listOf("PENDING", "IN_PROGRESS", "COMPLETED", "OVERDUE")) status else "PENDING"
        val safeScope = if (planningScope == "COMMON") "COMMON" else "PERSONAL"
        val effectivePrivate = if (safeScope == "COMMON") false else privateOnly
        val safeTarget = targetValue.coerceIn(0.1, 1000000.0)
        val safeCompleted = completedValue.coerceIn(0.0, 1000000.0)
        val safeYear = targetYear.coerceIn(2020L, 2100L)
        val safeMonth = targetMonth.coerceIn(1L, 12L)
        val safeStart = startDate.ifBlank { DateTimeUtils.todayDate() }.take(10)
        val safeEnd = endDate.ifBlank { safeStart }.take(10)
        val fields = mutableMapOf<String, Any?>(
            "title" to title.trim().ifBlank { "Monthly Goal" }.take(140),
            "description" to description.trim().take(600),
            "category" to safeCategory,
            "targetYear" to safeYear,
            "targetMonth" to safeMonth,
            "startDate" to safeStart,
            "endDate" to safeEnd,
            "targetValue" to safeTarget,
            "completedValue" to safeCompleted,
            "unitLabel" to unitLabel.trim().ifBlank { "units" }.take(30),
            "priority" to safePriority,
            "status" to safeStatus,
            "reminderEnabled" to reminderEnabled,
            "recordDate" to safeStart
        )
        return if (existingId.isNullOrBlank()) {
            fields["planningScope"] = safeScope
            fields["privateOnly"] = effectivePrivate
            val shouldShare = if (safeScope == "COMMON") {
                space != null && space.memberUids.isNotEmpty()
            } else {
                !effectivePrivate && (profile?.shareTasks ?: true)
            }
            createDoc(
                COL_MONTHLY_GOALS, fields, profile, space, shouldShare, safeStart,
                notifyTitle = if (safeScope == "COMMON") "Common Monthly Goal Added" else "Monthly Goal Added",
                notifyMessage = "${title.trim()} ($safeCategory)",
                notifyCategory = if (safeScope == "COMMON") "common_tasks" else "friend_activity"
            )
        } else {
            if (isOwnDoc && safeScope == "PERSONAL") {
                fields["privateOnly"] = effectivePrivate
                val shouldShare = !effectivePrivate && (profile?.shareTasks ?: true)
                val (spaceId, perm, viewers) = sharingMeta(profile, space, shouldShare)
                fields["sharedSpaceId"] = if (shouldShare) spaceId else ""
                fields["sharingPermission"] = perm
                fields["sharedViewerUids"] = viewers.take(2)
            }
            updateDoc(COL_MONTHLY_GOALS, existingId, fields).map { existingId }
        }
    }

    suspend fun deleteMonthlyGoalWithUnlink(
        goalId: String,
        childWeeklyGoalIds: List<String>,
        childTaskIds: List<String>
    ): Result<Unit> {
        val delRes = deleteDoc(COL_MONTHLY_GOALS, goalId)
        if (delRes.isSuccess) {
            childWeeklyGoalIds.filter { it.isNotBlank() }.distinct().forEach { wId ->
                runCatching { updateDoc(COL_WEEKLY_GOALS, wId, mapOf("monthlyGoalId" to "")) }
            }
            childTaskIds.filter { it.isNotBlank() }.distinct().forEach { tId ->
                runCatching { updateDoc(COL_TASKS, tId, mapOf("monthlyGoalId" to "")) }
            }
        }
        return delRes
    }

    suspend fun saveWeeklyGoal(
        existingId: String?,
        monthlyGoalId: String,
        title: String,
        description: String,
        category: String,
        targetYear: Long,
        targetMonth: Long,
        weekIndex: Long,
        weekStartDate: String,
        weekEndDate: String,
        deadlineDate: String,
        targetValue: Double,
        completedValue: Double,
        priority: String,
        status: String,
        reminderEnabled: Boolean,
        profile: UserProfile?,
        space: SharedSpace?,
        planningScope: String = "PERSONAL",
        privateOnly: Boolean = false,
        isOwnDoc: Boolean = true
    ): Result<String> {
        val safeCategory = if (category in listOf("STUDY", "HEALTH", "FITNESS", "PERSONAL", "WORK", "FINANCIAL", "OTHER")) category else "OTHER"
        val safePriority = if (priority in listOf("HIGH", "MEDIUM", "LOW")) priority else "MEDIUM"
        val safeStatus = if (status in listOf("PENDING", "IN_PROGRESS", "COMPLETED", "OVERDUE")) status else "PENDING"
        val safeScope = if (planningScope == "COMMON") "COMMON" else "PERSONAL"
        val effectivePrivate = if (safeScope == "COMMON") false else privateOnly
        val safeTarget = targetValue.coerceIn(0.1, 1000000.0)
        val safeCompleted = completedValue.coerceIn(0.0, 1000000.0)
        val safeYear = targetYear.coerceIn(2020L, 2100L)
        val safeMonth = targetMonth.coerceIn(1L, 12L)
        val safeWeekIdx = weekIndex.coerceIn(1L, 6L)
        val safeStart = weekStartDate.ifBlank { DateTimeUtils.todayDate() }.take(10)
        val safeEnd = weekEndDate.ifBlank { safeStart }.take(10)
        val safeDeadline = deadlineDate.ifBlank { safeEnd }.take(10)
        val fields = mutableMapOf<String, Any?>(
            "monthlyGoalId" to monthlyGoalId.trim().take(128),
            "title" to title.trim().ifBlank { "Weekly Goal" }.take(140),
            "description" to description.trim().take(600),
            "category" to safeCategory,
            "targetYear" to safeYear,
            "targetMonth" to safeMonth,
            "weekIndex" to safeWeekIdx,
            "weekStartDate" to safeStart,
            "weekEndDate" to safeEnd,
            "deadlineDate" to safeDeadline,
            "targetValue" to safeTarget,
            "completedValue" to safeCompleted,
            "priority" to safePriority,
            "status" to safeStatus,
            "reminderEnabled" to reminderEnabled,
            "recordDate" to safeStart
        )
        return if (existingId.isNullOrBlank()) {
            fields["planningScope"] = safeScope
            fields["privateOnly"] = effectivePrivate
            val shouldShare = if (safeScope == "COMMON") {
                space != null && space.memberUids.isNotEmpty()
            } else {
                !effectivePrivate && (profile?.shareTasks ?: true)
            }
            createDoc(
                COL_WEEKLY_GOALS, fields, profile, space, shouldShare, safeStart,
                notifyTitle = if (safeScope == "COMMON") "Common Weekly Goal Added" else "Weekly Goal Added",
                notifyMessage = "Week $safeWeekIdx: ${title.trim()}",
                notifyCategory = if (safeScope == "COMMON") "common_tasks" else "friend_activity"
            )
        } else {
            if (isOwnDoc && safeScope == "PERSONAL") {
                fields["privateOnly"] = effectivePrivate
                val shouldShare = !effectivePrivate && (profile?.shareTasks ?: true)
                val (spaceId, perm, viewers) = sharingMeta(profile, space, shouldShare)
                fields["sharedSpaceId"] = if (shouldShare) spaceId else ""
                fields["sharingPermission"] = perm
                fields["sharedViewerUids"] = viewers.take(2)
            }
            updateDoc(COL_WEEKLY_GOALS, existingId, fields).map { existingId }
        }
    }

    suspend fun deleteWeeklyGoalWithUnlink(
        goalId: String,
        childTaskIds: List<String>
    ): Result<Unit> {
        val delRes = deleteDoc(COL_WEEKLY_GOALS, goalId)
        if (delRes.isSuccess) {
            childTaskIds.filter { it.isNotBlank() }.distinct().forEach { tId ->
                runCatching { updateDoc(COL_TASKS, tId, mapOf("weeklyGoalId" to "")) }
            }
        }
        return delRes
    }

    suspend fun saveFood(
        existingId: String?,
        category: String,
        foodName: String,
        quantity: Double,
        unit: String,
        mealTime: String,
        notes: String,
        photoUri: String?,
        recordDate: String,
        profile: UserProfile?,
        space: SharedSpace?
    ): Result<Unit> {
        val safeQty = quantity.coerceIn(0.1, 50000.0)
        val fields = mapOf(
            "category" to category,
            "foodName" to foodName.trim().ifBlank { "Meal" }.take(120),
            "quantity" to safeQty,
            "unit" to unit,
            "mealTime" to mealTime.take(10),
            "notes" to notes.trim().take(500),
            "photoUri" to photoUri?.take(500),
            "recordDate" to recordDate
        )
        return if (existingId.isNullOrBlank()) {
            createDoc(
                COL_FOOD, fields, profile, space, profile?.shareFood ?: true, recordDate,
                notifyTitle = "Food Logged", notifyMessage = "${foodName.trim()} ($safeQty $unit)", notifyCategory = "food"
            ).map { }
        } else {
            updateDoc(COL_FOOD, existingId, fields)
        }
    }

    suspend fun saveMilk(
        existingId: String?,
        amountMl: Long,
        entryTime: String,
        notes: String,
        recordDate: String,
        profile: UserProfile?,
        space: SharedSpace?
    ): Result<Unit> {
        val safeMl = amountMl.coerceIn(1L, 10000L)
        val fields = mapOf(
            "amountMl" to safeMl,
            "entryTime" to entryTime.take(10),
            "notes" to notes.trim().take(300),
            "recordDate" to recordDate
        )
        return if (existingId.isNullOrBlank()) {
            createDoc(
                COL_MILK, fields, profile, space, profile?.shareMilk ?: true, recordDate,
                notifyTitle = "Milk Logged", notifyMessage = "${safeMl} ml milk recorded", notifyCategory = "milk"
            ).map { }
        } else {
            updateDoc(COL_MILK, existingId, fields)
        }
    }

    suspend fun saveProtein(
        existingId: String?,
        foodName: String,
        foodCategory: String,
        quantity: Double,
        unit: String,
        proteinGrams: Double,
        manualOverride: Boolean,
        entryTime: String,
        recordDate: String,
        profile: UserProfile?,
        space: SharedSpace?
    ): Result<Unit> {
        val safeQty = quantity.coerceIn(0.1, 10000.0)
        val safeProtein = proteinGrams.coerceIn(0.0, 1000.0)
        val fields = mapOf(
            "foodName" to foodName.trim().ifBlank { "Protein Food" }.take(120),
            "foodCategory" to foodCategory.trim().ifBlank { "Other" }.take(60),
            "quantity" to safeQty,
            "unit" to unit.trim().ifBlank { "grams" }.take(30),
            "proteinGrams" to safeProtein,
            "manualOverride" to manualOverride,
            "entryTime" to entryTime.take(10),
            "recordDate" to recordDate
        )
        return if (existingId.isNullOrBlank()) {
            createDoc(
                COL_PROTEIN, fields, profile, space, profile?.shareProtein ?: true, recordDate,
                notifyTitle = "Protein Logged", notifyMessage = "${foodName.trim()} (~${"%.1f".format(safeProtein)}g protein)", notifyCategory = "protein"
            ).map { }
        } else {
            updateDoc(COL_PROTEIN, existingId, fields)
        }
    }

    suspend fun saveWater(
        existingId: String?,
        amountMl: Long,
        bottleLabel: String,
        entryTime: String,
        recordDate: String,
        profile: UserProfile?,
        space: SharedSpace?
    ): Result<Unit> {
        val safeMl = amountMl.coerceIn(1L, 10000L)
        val fields = mapOf(
            "amountMl" to safeMl,
            "bottleLabel" to bottleLabel.trim().ifBlank { "$safeMl ml" }.take(40),
            "entryTime" to entryTime.take(10),
            "recordDate" to recordDate
        )
        return if (existingId.isNullOrBlank()) {
            createDoc(
                COL_WATER, fields, profile, space, profile?.shareWater ?: true, recordDate,
                notifyTitle = "Water Logged", notifyMessage = "$safeMl ml water added", notifyCategory = "water"
            ).map { }
        } else {
            updateDoc(COL_WATER, existingId, fields)
        }
    }

    suspend fun saveSleep(
        existingId: String?,
        bedTime: String,
        wakeTime: String,
        qualityRating: Long,
        notes: String,
        recordDate: String,
        profile: UserProfile?,
        space: SharedSpace?
    ): Result<Unit> {
        val duration = DateTimeUtils.calculateSleepMinutes(bedTime, wakeTime)
        val fields = mapOf(
            "bedTime" to bedTime.take(10),
            "wakeTime" to wakeTime.take(10),
            "durationMinutes" to duration,
            "qualityRating" to qualityRating.coerceIn(1L, 5L),
            "notes" to notes.trim().take(500),
            "recordDate" to recordDate
        )
        return if (existingId.isNullOrBlank()) {
            createDoc(
                COL_SLEEP, fields, profile, space, profile?.shareSleep ?: true, recordDate,
                notifyTitle = "Sleep Recorded", notifyMessage = "${DateTimeUtils.formatDurationMinutes(duration)} ($bedTime → $wakeTime)", notifyCategory = "sleep"
            ).map { }
        } else {
            updateDoc(COL_SLEEP, existingId, fields)
        }
    }

    suspend fun saveAlarm(
        existingId: String?,
        label: String,
        hour: Int,
        minute: Int,
        enabled: Boolean,
        repeatDays: List<Long>,
        soundUri: String,
        soundName: String,
        profile: UserProfile?,
        space: SharedSpace?
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeLabel = label.trim().ifBlank { "Wake-Up Alarm" }.take(100)
        val safeHour = hour.coerceIn(0, 23).toLong()
        val safeMinute = minute.coerceIn(0, 59).toLong()
        val safeDays = repeatDays.take(7)
        val fields = mapOf(
            "label" to safeLabel,
            "hour" to safeHour,
            "minute" to safeMinute,
            "enabled" to enabled,
            "repeatDays" to safeDays,
            "soundUri" to soundUri.take(500),
            "soundName" to soundName.ifBlank { "Default Alarm" }.take(100),
            "lastTriggeredAt" to "",
            "lastStatus" to if (enabled) "SCHEDULED" else "DISABLED"
        )
        val resId = if (existingId.isNullOrBlank()) {
            createDoc(
                COL_ALARMS, fields, profile, space, profile?.shareSchedule ?: true, DateTimeUtils.todayDate()
            )
        } else {
            updateDoc(COL_ALARMS, existingId, fields).map { existingId }
        }

        return resId.map { alarmId ->
            val entity = CachedAlarmEntity(
                id = alarmId,
                userId = uid,
                label = safeLabel,
                hour = safeHour.toInt(),
                minute = safeMinute.toInt(),
                enabled = enabled,
                repeatDaysCsv = safeDays.joinToString(","),
                soundUri = soundUri,
                soundName = soundName
            )
            withContext(Dispatchers.IO) { localDb.alarmDao().upsertAlarm(entity) }
            val outcome = AlarmScheduler.scheduleAlarm(appContext, entity)
            outcome.message
        }
    }

    suspend fun syncAlarmsToRoom(alarms: List<AlarmRecord>) {
        withContext(Dispatchers.IO) {
            val entities = alarms.filter { it.id.isNotBlank() }.map { a ->
                CachedAlarmEntity(
                    id = a.id,
                    userId = a.userId,
                    label = a.label,
                    hour = a.hour.toInt(),
                    minute = a.minute.toInt(),
                    enabled = a.enabled,
                    repeatDaysCsv = a.repeatDays.joinToString(","),
                    soundUri = a.soundUri,
                    soundName = a.soundName
                )
            }
            if (entities.isNotEmpty()) {
                localDb.alarmDao().upsertAlarms(entities)
            }
        }
    }

    suspend fun saveEmotion(
        emotion: String,
        notes: String,
        recordDate: String,
        profile: UserProfile?,
        space: SharedSpace?,
        displayLabel: String? = null,
        moodColorHex: String = "",
        moodEmoji: String = "",
        moodLabel: String = ""
    ): Result<Unit> {
        val fields = mutableMapOf<String, Any?>(
            "emotion" to emotion.take(60),
            "entryTime" to DateTimeUtils.nowTime(),
            "notes" to notes.trim().take(500)
        )
        if (moodColorHex.isNotBlank()) fields["moodColorHex"] = moodColorHex.trim().take(16)
        if (moodEmoji.isNotBlank()) fields["moodEmoji"] = moodEmoji.trim().take(16)
        if (moodLabel.isNotBlank()) fields["moodLabel"] = moodLabel.trim().take(60)
        val pretty = displayLabel?.ifBlank { null } ?: run {
            val emo = com.example.data.model.EmotionType.fromRaw(emotion)
            "${emo.emoji} ${emo.labelEn}"
        }
        val res = createDoc(
            COL_EMOTIONS, fields, profile, space, profile?.shareEmotion ?: true, recordDate,
            notifyTitle = "Mood Check-In", notifyMessage = "Feeling $pretty", notifyCategory = "emotion"
        )
        if (res.isSuccess) {
            updateUserProfileFields(mapOf("currentEmotion" to emotion.take(60)))
        }
        return res.map { }
    }

    suspend fun savePeriod(
        existingId: String?,
        startDate: String,
        endDate: String,
        cycleLengthDays: Long,
        symptoms: List<String>,
        notes: String,
        profile: UserProfile?,
        space: SharedSpace?
    ): Result<Unit> {
        val duration = if (endDate.isNotBlank()) {
            (DateTimeUtils.daysBetween(startDate, endDate) + 1).toLong().coerceIn(1L, 30L)
        } else 5L
        val fields = mapOf(
            "startDate" to startDate,
            "endDate" to endDate,
            "durationDays" to duration,
            "cycleLengthDays" to cycleLengthDays.coerceIn(15L, 60L),
            "symptoms" to symptoms.take(12),
            "notes" to notes.trim().take(500),
            "recordDate" to startDate
        )
        // Period is STRICTLY private by default unless user explicitly turned on sharePeriod!
        val allowShare = profile?.sharePeriod == true
        return if (existingId.isNullOrBlank()) {
            createDoc(
                COL_PERIODS, fields, profile, space, allowShare, startDate,
                notifyTitle = if (allowShare) "Period Cycle Updated" else null,
                notifyMessage = if (allowShare) "Cycle logged starting $startDate" else null,
                notifyCategory = "period"
            ).map { }
        } else {
            updateDoc(COL_PERIODS, existingId, fields)
        }
    }

    // --- REMOTE RING CONNECTED PHONE (SILENT-BYPASS) ---

    suspend fun sendRemoteRing(
        senderDeviceId: String,
        targetUserId: String,
        message: String,
        bypassSilent: Boolean,
        profile: UserProfile?,
        space: SharedSpace?,
        customRingId: String? = null
    ): Result<String> {
        val cleanDevice = senderDeviceId.trim().ifBlank { "device_unknown" }.take(64)
        val cleanTarget = targetUserId.trim().take(128)
        val cleanMessage = message.trim().ifBlank { "Remote Ring from Bhindla" }.take(160)
        val fields = mapOf(
            "senderDeviceId" to cleanDevice,
            "targetUserId" to cleanTarget,
            "message" to cleanMessage,
            "status" to "RINGING",
            "bypassSilent" to bypassSilent,
            "entryTime" to DateTimeUtils.nowTime()
        )
        return createDoc(
            collection = COL_REMOTE_RINGS,
            fields = fields,
            profile = profile,
            space = space,
            categoryShared = space != null && space.memberUids.isNotEmpty(),
            recordDate = DateTimeUtils.todayDate(),
            notifyTitle = "Remote Ring Alert",
            notifyMessage = cleanMessage,
            notifyCategory = "alarm",
            customDocId = customRingId
        )
    }

    suspend fun updateRemoteRingStatus(ringId: String, newStatus: String): Result<Unit> {
        if (newStatus !in listOf("STOPPED", "DISMISSED")) {
            return Result.failure(IllegalArgumentException("Invalid ring status"))
        }
        return updateDoc(COL_REMOTE_RINGS, ringId, mapOf("status" to newStatus))
    }

    // --- LIVE SMART SLEEP / WAKE-UP STATUS (PRIVATE BY DEFAULT, OFFLINE-SAFE) ---

    suspend fun upsertSleepStatus(
        state: String,
        sleepStartTime: String,
        wakeTime: String,
        autoDetected: Boolean,
        statusNote: String,
        shareLiveStatus: Boolean,
        profile: UserProfile?,
        space: SharedSpace?,
        emitPartnerNotification: Boolean = false
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanState = if (state in listOf("AWAKE", "SLEEPY", "ASLEEP")) state else "AWAKE"
        val docRef = db.collection(COL_SLEEP_STATUSES).document(uid)
        val (spaceId, perm, viewers) = sharingMeta(profile, space, shareLiveStatus)
        val author = (profile?.displayName ?: auth.currentUser?.displayName ?: "Member")
            .trim().ifBlank { "Member" }.take(80)
        val today = DateTimeUtils.todayDate()
        val nowTime = DateTimeUtils.nowTime()
        val cleanNote = statusNote.trim().take(140)
        val statusPrefs = appContext.getSharedPreferences("bhindla_sleep_sync_prefs", Context.MODE_PRIVATE)
        val knownCreatedKey = "created_$uid"

        return try {
            val existingSnap = getDocOfflineSafe(docRef)
            if (existingSnap?.exists() == true) {
                statusPrefs.edit().putBoolean(knownCreatedKey, true).apply()
            }
            val docAlreadyExists = existingSnap?.exists() == true || statusPrefs.getBoolean(knownCreatedKey, false)
            if (existingSnap == null && !docAlreadyExists && NetworkMonitor.isOnlineNow(appContext)) {
                return Result.success(Unit)
            }
            val commonFields = mapOf(
                "authorName" to author,
                "sharedSpaceId" to spaceId,
                "sharingPermission" to perm,
                "sharedViewerUids" to viewers,
                "recordDate" to today,
                "state" to cleanState,
                "sleepStartTime" to sleepStartTime.take(10),
                "wakeTime" to wakeTime.take(10),
                "autoDetected" to autoDetected,
                "statusNote" to cleanNote,
                "entryTime" to nowTime,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (docAlreadyExists) {
                awaitWriteOfflineSafe(docRef.update(commonFields), OperationType.UPDATE, "$COL_SLEEP_STATUSES/$uid")
            } else {
                awaitWriteOfflineSafe(
                    docRef.set(
                        commonFields + mapOf(
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ),
                    OperationType.CREATE,
                    "$COL_SLEEP_STATUSES/$uid"
                )
                statusPrefs.edit().putBoolean(knownCreatedKey, true).apply()
            }

            if (emitPartnerNotification && shareLiveStatus && perm == "SHARED" && viewers.size > 1) {
                val (notifTitle, notifMsg) = when (cleanState) {
                    "SLEEPY" -> "Feeling Sleepy" to "is feeling sleepy (may doze off soon)"
                    "ASLEEP" -> "Sleep Mode Active" to if (autoDetected) "fell asleep (auto-detected since $sleepStartTime)" else "went to sleep at $sleepStartTime"
                    else -> "Wake-Up Mode" to if (cleanNote.isNotBlank()) cleanNote else "woke up at $wakeTime"
                }
                runCatching {
                    val notifRef = db.collection(COL_NOTIFICATIONS).document()
                    awaitWriteOfflineSafe(
                        notifRef.set(
                            mapOf(
                                "userId" to uid,
                                "authorName" to author,
                                "sharedSpaceId" to spaceId,
                                "sharingPermission" to "SHARED",
                                "sharedViewerUids" to viewers,
                                "recordDate" to today,
                                "category" to "sleep",
                                "title" to notifTitle.take(120),
                                "message" to "$author $notifMsg".take(300),
                                "entryTime" to nowTime,
                                "read" to false,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ),
                        OperationType.CREATE,
                        "$COL_NOTIFICATIONS/${notifRef.id}"
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_SLEEP_STATUSES/$uid")
            Result.failure(e)
        }
    }

    // --- WATCH TOGETHER ROOMS & WEBRTC SIGNALING ---

    fun allocateWatchRoomId(): String = db.collection(COL_WATCH_ROOMS).document().id

    suspend fun createWatchRoom(
        status: String,
        hostUserId: String,
        hostName: String,
        guestUserId: String,
        guestName: String,
        mode: String,
        screenSharingByUid: String,
        mediaUrl: String,
        mediaTitle: String,
        mediaPlaying: Boolean,
        mediaPositionSec: Long,
        offerSdp: String,
        answerSdp: String,
        offerVersion: Long,
        callSessionId: String,
        profile: UserProfile?,
        space: SharedSpace?,
        customDocId: String? = null
    ): Result<String> {
        val safeStatus = if (status in listOf("IDLE", "RINGING", "ACTIVE", "ENDED")) status else "RINGING"
        val safeMode = if (mode in listOf("VIDEO_CALL", "SCREEN_SHARE", "MEDIA_SYNC")) mode else "VIDEO_CALL"
        val fields = mapOf(
            "status" to safeStatus,
            "hostUserId" to hostUserId.take(128),
            "hostName" to hostName.trim().ifBlank { "Member" }.take(80),
            "guestUserId" to guestUserId.take(128),
            "guestName" to guestName.trim().take(80),
            "mode" to safeMode,
            "screenSharingByUid" to screenSharingByUid.take(128),
            "mediaUrl" to mediaUrl.trim().take(1000),
            "mediaTitle" to mediaTitle.trim().take(160),
            "mediaPlaying" to mediaPlaying,
            "mediaPositionSec" to mediaPositionSec.coerceIn(0L, 86400L),
            "offerSdp" to offerSdp.take(25000),
            "answerSdp" to answerSdp.take(25000),
            "offerVersion" to offerVersion.coerceIn(0L, 100000L),
            "callSessionId" to callSessionId.take(128)
        )
        return createDoc(
            collection = COL_WATCH_ROOMS,
            fields = fields,
            profile = profile,
            space = space,
            categoryShared = space != null && space.memberUids.isNotEmpty(),
            recordDate = DateTimeUtils.todayDate(),
            notifyTitle = "✨ Divydristhi (दिव्यदृष्टि)",
            notifyMessage = "${hostName.ifBlank { "Member" }} started Divydristhi",
            notifyCategory = "shared",
            customDocId = customDocId
        )
    }

    suspend fun updateWatchRoom(roomId: String, fields: Map<String, Any?>): Result<Unit> {
        if (roomId.isBlank()) return Result.failure(IllegalArgumentException("Room ID is blank"))
        return updateDoc(COL_WATCH_ROOMS, roomId, fields)
    }

    // --- DIVYADRISTHI MUSIC TOGETHER ROOMS ---

    fun allocateMusicRoomId(): String = db.collection(COL_MUSIC_ROOMS).document().id

    suspend fun createMusicRoom(
        status: String,
        currentTrackId: String,
        currentTrackTitle: String,
        currentTrackArtist: String,
        currentTrackArtworkUrl: String,
        currentStreamUrl: String,
        sourceType: String,
        bitrateKbps: Long,
        durationSec: Long,
        liveStream: Boolean,
        playing: Boolean,
        positionMs: Long,
        positionUpdatedAtEpochMs: Long,
        queueJson: String,
        queueIndex: Long,
        repeatMode: String,
        dataSaverEnabled: Boolean,
        playbackVersion: Long,
        updatedByUid: String,
        updatedByName: String,
        profile: UserProfile?,
        space: SharedSpace?,
        customDocId: String? = null
    ): Result<String> {
        val safeStatus = if (status in listOf("IDLE", "ACTIVE", "ENDED")) status else "ACTIVE"
        val safeSource = if (sourceType in listOf("YOUTUBE", "AUDIUS", "RADIO", "ARCHIVE", "DIRECT_URL")) sourceType else "YOUTUBE"
        val safeRepeat = if (repeatMode in listOf("OFF", "ONE", "ALL")) repeatMode else "ALL"
        val safeQueue = queueJson.ifBlank { "[]" }.take(32000)
        val fields = mapOf(
            "status" to safeStatus,
            "currentTrackId" to currentTrackId.take(160),
            "currentTrackTitle" to currentTrackTitle.trim().take(200),
            "currentTrackArtist" to currentTrackArtist.trim().take(160),
            "currentTrackArtworkUrl" to currentTrackArtworkUrl.trim().take(600),
            "currentStreamUrl" to currentStreamUrl.trim().take(1000),
            "sourceType" to safeSource,
            "bitrateKbps" to bitrateKbps.coerceIn(0L, 1024L),
            "durationSec" to durationSec.coerceIn(0L, 86400L),
            "liveStream" to liveStream,
            "playing" to playing,
            "positionMs" to positionMs.coerceIn(0L, 86400000L),
            "positionUpdatedAtEpochMs" to positionUpdatedAtEpochMs.coerceIn(0L, 4102444800000L),
            "queueJson" to safeQueue,
            "queueIndex" to queueIndex.coerceIn(0L, 500L),
            "repeatMode" to safeRepeat,
            "dataSaverEnabled" to dataSaverEnabled,
            "playbackVersion" to playbackVersion.coerceIn(0L, 10000000L),
            "updatedByUid" to updatedByUid.take(128),
            "updatedByName" to updatedByName.trim().ifBlank { "Member" }.take(80)
        )
        return createDoc(
            collection = COL_MUSIC_ROOMS,
            fields = fields,
            profile = profile,
            space = space,
            categoryShared = space != null && space.memberUids.isNotEmpty(),
            recordDate = DateTimeUtils.todayDate(),
            notifyTitle = "🎵 Music Together",
            notifyMessage = "${updatedByName.ifBlank { "Friend" }} started playing ${currentTrackTitle.ifBlank { "Music" }}",
            notifyCategory = "shared",
            customDocId = customDocId
        )
    }

    suspend fun updateMusicRoom(roomId: String, fields: Map<String, Any?>): Result<Unit> {
        if (roomId.isBlank()) return Result.failure(IllegalArgumentException("Music Room ID is blank"))
        return updateDoc(COL_MUSIC_ROOMS, roomId, fields)
    }

    // --- MUSIC PLAYLISTS & LIKED SONGS (OFFLINE-FIRST ROOM + FIRESTORE) ---

    fun allocateMusicPlaylistId(): String = db.collection(COL_MUSIC_PLAYLISTS).document().id

    suspend fun upsertMusicPlaylist(
        playlistId: String,
        playlistName: String,
        emoji: String,
        isLikedPlaylist: Boolean,
        sharedWithFriend: Boolean,
        tracksJson: String,
        trackCount: Int,
        profile: UserProfile?,
        space: SharedSpace?
    ): Result<String> {
        val uid = runCatching { requireUserId() }.getOrNull()
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeName = playlistName.trim().ifBlank { if (isLikedPlaylist) "Liked Songs" else "My Playlist" }.take(80)
        val safeEmoji = emoji.trim().ifBlank { if (isLikedPlaylist) "💚" else "🎵" }.take(12)
        val safeTracks = tracksJson.ifBlank { "[]" }.take(45000)
        val safeCount = trackCount.coerceIn(0, 200)
        val canShare = !isLikedPlaylist && sharedWithFriend && space != null && space.memberUids.isNotEmpty()
        val viewerUids = if (canShare) space.memberUids.distinct() else emptyList()
        val authorName = profile?.displayName?.trim()?.ifBlank { "Member" } ?: "Member"
        val nowMs = System.currentTimeMillis()

        // 1. Instant offline-first Room write so UI updates with 0ms latency even offline
        withContext(Dispatchers.IO) {
            localDb.musicPlaylistDao().upsert(
                CachedMusicPlaylistEntity(
                    id = playlistId,
                    userId = uid,
                    authorName = authorName,
                    sharedSpaceId = if (canShare) space.id else "",
                    sharingPermission = if (canShare) "SHARED" else "PRIVATE",
                    sharedViewerUidsCsv = viewerUids.joinToString(","),
                    playlistName = safeName,
                    emoji = safeEmoji,
                    isLikedPlaylist = isLikedPlaylist,
                    tracksJson = safeTracks,
                    trackCount = safeCount,
                    updatedAtMillis = nowMs
                )
            )
        }

        // 2. Sync to Firestore (create or update depending on whether doc already exists)
        val fields = mapOf(
            "playlistName" to safeName,
            "emoji" to safeEmoji,
            "isLikedPlaylist" to isLikedPlaylist,
            "tracksJson" to safeTracks,
            "trackCount" to safeCount.toLong()
        )
        return createDoc(
            collection = COL_MUSIC_PLAYLISTS,
            fields = fields,
            profile = profile,
            space = if (canShare) space else null,
            categoryShared = canShare,
            recordDate = DateTimeUtils.todayDate(),
            customDocId = playlistId
        )
    }

    suspend fun updateMusicPlaylistTracks(
        playlistId: String,
        tracksJson: String,
        trackCount: Int
    ): Result<Unit> {
        if (playlistId.isBlank()) return Result.failure(IllegalArgumentException("Playlist ID is blank"))
        val safeTracks = tracksJson.ifBlank { "[]" }.take(45000)
        val safeCount = trackCount.coerceIn(0, 200)
        withContext(Dispatchers.IO) {
            val existing = localDb.musicPlaylistDao().getById(playlistId)
            if (existing != null) {
                localDb.musicPlaylistDao().upsert(
                    existing.copy(
                        tracksJson = safeTracks,
                        trackCount = safeCount,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
        return updateDoc(
            COL_MUSIC_PLAYLISTS,
            playlistId,
            mapOf(
                "tracksJson" to safeTracks,
                "trackCount" to safeCount.toLong()
            )
        )
    }

    suspend fun deleteMusicPlaylist(playlistId: String): Result<Unit> {
        if (playlistId.isBlank()) return Result.success(Unit)
        withContext(Dispatchers.IO) {
            localDb.musicPlaylistDao().deleteById(playlistId)
        }
        return deleteDoc(COL_MUSIC_PLAYLISTS, playlistId)
    }

    suspend fun addWatchIceCandidate(
        roomId: String,
        callSessionId: String,
        senderRole: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String,
        profile: UserProfile?,
        space: SharedSpace?
    ): Result<String> {
        val safeRole = if (senderRole == "CALLEE") "CALLEE" else "CALLER"
        if (roomId.isBlank() || callSessionId.isBlank() || candidate.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid ICE candidate fields"))
        }
        val fields = mapOf(
            "roomId" to roomId.take(128),
            "callSessionId" to callSessionId.take(128),
            "senderRole" to safeRole,
            "sdpMid" to sdpMid.take(64),
            "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 32).toLong(),
            "candidate" to candidate.take(1500)
        )
        return createDoc(
            collection = COL_WATCH_ICE,
            fields = fields,
            profile = profile,
            space = space,
            categoryShared = space != null && space.memberUids.isNotEmpty(),
            recordDate = DateTimeUtils.todayDate()
        )
    }

    suspend fun deleteWatchIceCandidate(candidateId: String): Result<Unit> {
        if (candidateId.isBlank()) return Result.success(Unit)
        return deleteDoc(COL_WATCH_ICE, candidateId)
    }

    // --- COLLEGE SYLLABUS & EXAM TRACKER (OFFLINE-FIRST ROOM + FIRESTORE) ---

    suspend fun saveSyllabusSubject(
        existingId: String?,
        subjectName: String,
        paperCode: String,
        examDate: String,
        units: List<SyllabusUnit>,
        sourceType: String,
        profile: UserProfile?,
        space: SharedSpace?,
        planningScope: String = "PERSONAL",
        privateOnly: Boolean = false,
        isOwnDoc: Boolean = true
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeScope = if (planningScope == "COMMON") "COMMON" else "PERSONAL"
        val effectivePrivate = if (safeScope == "COMMON") false else privateOnly
        val safeSource = if (sourceType in listOf("MANUAL", "PHOTO", "PDF")) sourceType else "MANUAL"
        val safeName = subjectName.trim().ifBlank { "Untitled Subject" }.take(120)
        val safeCode = paperCode.trim().take(40)
        val safeExamDate = examDate.trim().take(10)
        val encodedUnits = SyllabusEngine.encodeUnits(units).take(47500)
        val totalCount = SyllabusEngine.countTotalSubUnits(units).toLong().coerceIn(0L, 1000L)
        val completedCount = SyllabusEngine.countCompletedSubUnits(units).toLong().coerceIn(0L, 1000L)
        val today = DateTimeUtils.todayDate()
        val author = (profile?.displayName ?: auth.currentUser?.displayName ?: "Member")
            .trim().ifBlank { "Member" }.take(80)

        val shouldShare = if (safeScope == "COMMON") {
            space != null && space.memberUids.isNotEmpty()
        } else {
            !effectivePrivate && (profile?.shareTasks ?: true)
        }
        val (spaceId, perm, viewers) = sharingMeta(profile, space, shouldShare)

        val docId = existingId?.takeIf { it.isNotBlank() } ?: db.collection(COL_SYLLABUS).document().id

        // 1. Immediately persist to Room so offline browsing & ticking works instantaneously
        val roomEntity = CachedSyllabusEntity(
            id = docId,
            userId = if (isOwnDoc) uid else (localDb.syllabusDao().getById(docId)?.userId ?: uid),
            authorName = author,
            sharedSpaceId = if (shouldShare) spaceId else "",
            sharingPermission = perm,
            sharedViewerUidsCsv = viewers.take(2).joinToString(","),
            recordDate = today,
            subjectName = safeName,
            paperCode = safeCode,
            examDate = safeExamDate,
            unitsJson = encodedUnits,
            totalSubUnits = totalCount,
            completedSubUnits = completedCount,
            sourceType = safeSource,
            planningScope = safeScope,
            privateOnly = effectivePrivate,
            pendingSync = !NetworkMonitor.isOnlineNow(appContext),
            updatedAtMillis = System.currentTimeMillis()
        )
        withContext(Dispatchers.IO) {
            localDb.syllabusDao().upsert(roomEntity)
        }

        val fields = mutableMapOf<String, Any?>(
            "subjectName" to safeName,
            "paperCode" to safeCode,
            "examDate" to safeExamDate,
            "unitsJson" to encodedUnits,
            "totalSubUnits" to totalCount,
            "completedSubUnits" to completedCount,
            "sourceType" to safeSource,
            "recordDate" to today
        )

        return if (existingId.isNullOrBlank()) {
            fields["planningScope"] = safeScope
            fields["privateOnly"] = effectivePrivate
            createDoc(
                collection = COL_SYLLABUS,
                fields = fields,
                profile = profile,
                space = space,
                categoryShared = shouldShare,
                recordDate = today,
                notifyTitle = if (safeScope == "COMMON") "Common Syllabus Added" else "Syllabus Added",
                notifyMessage = "$safeName (${units.size} units, $totalCount topics)",
                notifyCategory = if (safeScope == "COMMON") "common_tasks" else "friend_activity",
                customDocId = docId
            )
        } else {
            if (isOwnDoc && safeScope == "PERSONAL") {
                fields["privateOnly"] = effectivePrivate
                fields["sharedSpaceId"] = if (shouldShare) spaceId else ""
                fields["sharingPermission"] = perm
                fields["sharedViewerUids"] = viewers.take(2)
            }
            updateDoc(COL_SYLLABUS, docId, fields).map { docId }
        }
    }

    suspend fun deleteSyllabusSubject(subjectId: String): Result<Unit> {
        withContext(Dispatchers.IO) {
            localDb.syllabusDao().deleteById(subjectId)
        }
        return deleteDoc(COL_SYLLABUS, subjectId)
    }

    // --- DATA EXPORT & ACCOUNT DELETION ---

    suspend fun buildExportJson(): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val root = JSONObject()
            root.put("exportedAt", "${DateTimeUtils.todayDate()} ${DateTimeUtils.nowTime()}")
            root.put("app", "भिंडला (Bhindla)")
            val userSnap = db.collection(COL_USERS).document(uid).get().await()
            root.put("profile", JSONObject(userSnap.data ?: emptyMap<String, Any>()))

            val cols = listOf(
                COL_SCHEDULES, COL_TASKS, COL_MONTHLY_GOALS, COL_WEEKLY_GOALS, COL_SHARED_COMPLETIONS,
                COL_SYLLABUS, COL_FOOD, COL_MILK, COL_PROTEIN, COL_WATER, COL_SLEEP, COL_ALARMS, COL_EMOTIONS, COL_PERIODS
            )
            for (c in cols) {
                val snap = db.collection(c).whereEqualTo("userId", uid).get().await()
                val arr = JSONArray()
                snap.documents.forEach { d ->
                    val obj = JSONObject()
                    obj.put("id", d.id)
                    d.data?.forEach { (k, v) -> obj.put(k, v?.toString() ?: "") }
                    arr.put(obj)
                }
                root.put(c, arr)
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, COL_USERS)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountAndData(activeSpace: SharedSpace?): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        return try {
            if (activeSpace != null) {
                runCatching { leaveSharedSpace(activeSpace) }
            }
            val cols = listOf(
                COL_SCHEDULES, COL_TASKS, COL_MONTHLY_GOALS, COL_WEEKLY_GOALS, COL_SHARED_COMPLETIONS,
                COL_SYLLABUS, COL_FOOD, COL_MILK, COL_PROTEIN, COL_WATER, COL_SLEEP, COL_ALARMS, COL_EMOTIONS, COL_PERIODS,
                COL_NOTIFICATIONS, COL_REMOTE_RINGS, COL_SLEEP_STATUSES
            )
            for (c in cols) {
                val snap = db.collection(c).whereEqualTo("userId", uid).get().await()
                if (!snap.isEmpty) {
                    val batch = db.batch()
                    snap.documents.take(400).forEach { doc ->
                        if (c == COL_ALARMS) AlarmScheduler.cancelAlarm(appContext, doc.id)
                        batch.delete(doc.reference)
                    }
                    batch.commit().await()
                }
            }
            runCatching { db.collection(COL_USERS).document(uid).delete().await() }
            withContext(Dispatchers.IO) {
                localDb.alarmDao().deleteAlarmsForUser(uid)
                localDb.cacheDao().clearUserCache(uid)
                localDb.syllabusDao().clearForUser(uid)
                localDb.pendingSyncDao().clearForUser(uid)
                localDb.snapshotDao().clearForUser(uid)
            }
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COL_USERS/$uid")
            Result.failure(e)
        }
    }
}
