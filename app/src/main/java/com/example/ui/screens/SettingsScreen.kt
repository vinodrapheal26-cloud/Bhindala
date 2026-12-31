package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import com.example.alarm.DrinkReminderType
import com.example.ui.components.CustomDrinkReminderDialog
import com.example.ui.components.DrinkReminderStatusCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Slider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.repository.BhindlaRepository
import com.example.ui.components.AppUpdateAvailableDialog
import com.example.ui.components.BhindlaTopBar
import com.example.ui.components.HeroCardSettings
import com.example.ui.components.HeroCardSettingsStore
import com.example.ui.components.HeroPhotoAspectRatio
import com.example.ui.components.HeroPhotoCropDialog
import com.example.ui.components.HeroPhotoFrameBox
import com.example.ui.components.HeroPhotoScaleMode
import com.example.ui.components.HeroQuoteFont
import com.example.ui.components.bestContrastOn
import com.example.ui.i18n.LocalAppStrings
import com.example.util.AppUpdateCheckResult
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateInfo
import com.example.ui.theme.BhindlaRoseAccent
import com.example.ui.theme.LocalBhindlaMoodColors
import com.example.util.DateTimeUtils
import com.example.util.HealthRecommendationEngine
import com.example.util.InviteQrCodeCard
import com.example.viewmodel.BhindlaUiState
import com.example.viewmodel.BhindlaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File

@Composable
fun SettingsScreen(
    uiState: BhindlaUiState,
    viewModel: BhindlaViewModel,
    onBack: (() -> Unit)? = null,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val profile = uiState.profile
    val activeSpace = uiState.activeSpace

    val moodColors = LocalBhindlaMoodColors.current
    val isHindi = profile?.language == "hi"

    var nameText by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }
    var ageText by remember(profile?.age) { mutableStateOf((profile?.age ?: 25L).toString()) }
    var selectedGender by remember(profile?.gender) { mutableStateOf(profile?.gender ?: "UNSPECIFIED") }
    var heightText by remember(profile?.heightCm) {
        val h = profile?.heightCm ?: 165.0
        mutableStateOf(if (h % 1.0 == 0.0) h.toInt().toString() else h.toString())
    }
    var weightText by remember(profile?.weightKg) {
        val w = profile?.weightKg ?: 60.0
        mutableStateOf(if (w % 1.0 == 0.0) w.toInt().toString() else w.toString())
    }
    var waterTargetText by remember(profile?.waterTargetMl) { mutableStateOf((profile?.waterTargetMl ?: 2500L).toString()) }
    var proteinTargetText by remember(profile?.proteinTargetG) { mutableStateOf((profile?.proteinTargetG ?: 60L).toString()) }
    var photoUri by remember(profile?.photoUri) { mutableStateOf(profile?.photoUri) }

    val livePlan = remember(heightText, weightText, ageText, selectedGender) {
        HealthRecommendationEngine.calculate(
            heightCm = heightText.toDoubleOrNull() ?: (profile?.heightCm ?: 165.0),
            weightKg = weightText.toDoubleOrNull() ?: (profile?.weightKg ?: 60.0),
            age = ageText.toLongOrNull() ?: (profile?.age ?: 25L),
            gender = selectedGender
        )
    }

    var spaceNameInput by remember { mutableStateOf("Bhindla Shared Space") }
    var joinCodeInput by remember { mutableStateOf("") }
    var showPeriodConsentDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var activeDrinkReminderDialog by remember { mutableStateOf<DrinkReminderType?>(null) }
    val settingsScope = rememberCoroutineScope()
    var showFirebasePasswordDialog by remember { mutableStateOf(false) }
    var fbNewPassword by remember { mutableStateOf("") }
    var fbConfirmPassword by remember { mutableStateOf("") }
    var fbShowPassword by remember { mutableStateOf(false) }
    var fbPasswordBusy by remember { mutableStateOf(false) }
    var fbPasswordFeedback by remember { mutableStateOf<String?>(null) }
    var fbPasswordIsError by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    var manualUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }

    val heroCardSettings by remember(viewModel.currentUserId) {
        HeroCardSettingsStore.observe(context, viewModel.currentUserId)
    }.collectAsState()
    var bannerDraft by remember(viewModel.currentUserId) { mutableStateOf(heroCardSettings.effectiveBannerText) }
    var quoteDraft by remember(viewModel.currentUserId) { mutableStateOf(heroCardSettings.quoteText) }
    var quoteFontKey by remember(viewModel.currentUserId) { mutableStateOf(heroCardSettings.fontKey) }
    var quoteFontSizeSp by remember(viewModel.currentUserId) { mutableIntStateOf(heroCardSettings.fontSizeSp) }
    var quoteSavedNotice by remember { mutableStateOf(false) }
    var pendingHeroPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var showHeroPhotoCropDialog by remember { mutableStateOf(false) }

    val heroPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingHeroPhotoUri = uri
            showHeroPhotoCropDialog = true
        }
    }

    val profilePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = DateTimeUtils.copyPickedPhotoToInternal(context, uri, "avatar")
            if (savedPath != null) {
                photoUri = savedPath
                viewModel.updateProfile(
                    displayName = nameText.ifBlank { profile?.displayName ?: "Bhindla User" },
                    age = ageText.toLongOrNull() ?: 25L,
                    heightCm = heightText.toDoubleOrNull() ?: 165.0,
                    weightKg = weightText.toDoubleOrNull() ?: 60.0,
                    photoUri = savedPath,
                    waterTargetMl = waterTargetText.toLongOrNull() ?: 2500L,
                    proteinTargetG = proteinTargetText.toLongOrNull() ?: 60L
                )
            }
        }
    }

    var expandedCategory by remember { mutableStateOf<SettingsCategory?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            BhindlaTopBar(
                title = strings.settings,
                subtitle = profile?.email.orEmpty(),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Quick Category Navigation Bar
            item {
                SettingsCategoryQuickNavRow(
                    expandedCategory = expandedCategory,
                    isHindi = isHindi,
                    onSelectCategory = { cat ->
                        expandedCategory = if (expandedCategory == cat) null else cat
                    }
                )
            }

            // =========================================================================
            // CATEGORY A: PROFILE & FRIEND CONNECTION
            // =========================================================================
            item {
                SettingsCategoryHeaderCard(
                    category = SettingsCategory.PROFILE,
                    expanded = expandedCategory == SettingsCategory.PROFILE,
                    badgeText = if (uiState.isFriendConnected) (if (isHindi) "जुड़े हुए" else "Linked") else null,
                    isHindi = isHindi,
                    onToggle = {
                        expandedCategory = if (expandedCategory == SettingsCategory.PROFILE) null else SettingsCategory.PROFILE
                    }
                )
            }

            if (expandedCategory == SettingsCategory.PROFILE) {
            // 1. Profile Management
            item {
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.profile, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(
                                modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                val currentPhoto = photoUri
                                if (!currentPhoto.isNullOrBlank()) {
                                    val model: Any = if (currentPhoto.startsWith("/")) File(currentPhoto) else currentPhoto
                                    AsyncImage(model = model, contentDescription = "Profile photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_bhindla_logo),
                                        contentDescription = "Official Bhindla portrait branding",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile?.email.orEmpty().ifBlank { "Account Connected" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = {
                                        profilePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }) {
                                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Change Photo")
                                    }
                                    val fbUser = Firebase.auth.currentUser
                                    if (fbUser != null && !fbUser.isEmailVerified) {
                                        var verifySent by remember { mutableStateOf(false) }
                                        TextButton(
                                            enabled = !verifySent,
                                            onClick = {
                                                fbUser.sendEmailVerification()
                                                verifySent = true
                                            }
                                        ) {
                                            Text(if (verifySent) "Verification Sent" else "Verify Email")
                                        }
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = nameText, onValueChange = { nameText = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(2f))
                            OutlinedTextField(value = ageText, onValueChange = { ageText = it.filter(Char::isDigit).take(3) }, label = { Text("Age") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isHindi) "प्रोफ़ाइल:" else "Profile:",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            FilterChip(
                                selected = selectedGender == "MALE",
                                onClick = { selectedGender = "MALE" },
                                label = { Text("👨 Male") },
                                modifier = Modifier.testTag("settings_gender_male_chip")
                            )
                            FilterChip(
                                selected = selectedGender == "FEMALE",
                                onClick = { selectedGender = "FEMALE" },
                                label = { Text("👩 Female") },
                                modifier = Modifier.testTag("settings_gender_female_chip")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = heightText,
                                onValueChange = { s -> heightText = s.filter { it.isDigit() || it == '.' }.take(5) },
                                label = { Text(if (isHindi) "ऊंचाई (cm)" else "Height (cm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("settings_height_input")
                            )
                            OutlinedTextField(
                                value = weightText,
                                onValueChange = { s -> weightText = s.filter { it.isDigit() || it == '.' }.take(5) },
                                label = { Text(if (isHindi) "वज़न (kg)" else "Weight (kg)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("settings_weight_input")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = waterTargetText, onValueChange = { waterTargetText = it.filter(Char::isDigit) }, label = { Text("Water Goal (ml)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = proteinTargetText, onValueChange = { proteinTargetText = it.filter(Char::isDigit) }, label = { Text("Protein Goal (g)") }, singleLine = true, modifier = Modifier.weight(1f))
                        }

                        // Live Personalized Daily Health Plan Card based on Height, Weight & Age
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isHindi) "आपका दैनिक स्वस्थ प्लान" else "Your Daily Healthy Plan",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(
                                            text = "BMI ${livePlan.bmiFormatted} • ${if (isHindi) livePlan.bmiCategoryHi else livePlan.bmiCategoryEn}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (isHindi)
                                        "स्वस्थ वज़न सीमा: ${livePlan.healthyWeightMinKg}–${livePlan.healthyWeightMaxKg} kg"
                                    else
                                        "Healthy weight range: ${livePlan.healthyWeightMinKg}–${livePlan.healthyWeightMaxKg} kg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = "💧 Water: ${livePlan.recommendedWaterMl} ml (${livePlan.recommendedWaterGlasses} glasses)  •  💪 Protein: ${livePlan.recommendedProteinG} g\n" +
                                        "🥛 Milk: ${livePlan.recommendedMilkMl} ml  •  🍽️ Diet: ~${livePlan.recommendedCalories} kcal\n" +
                                        "😴 Sleep: ${livePlan.recommendedSleepHours}  •  🚶 Walk/Exercise: ${livePlan.recommendedExerciseMin} min (${livePlan.recommendedSteps} steps)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                val genderTip = if (isHindi) livePlan.genderTipHi else livePlan.genderTipEn
                                if (genderTip.isNotBlank()) {
                                    Text(
                                        text = genderTip,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.92f)
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        waterTargetText = livePlan.recommendedWaterMl.toString()
                                        proteinTargetText = livePlan.recommendedProteinG.toString()
                                        viewModel.updateProfile(
                                            displayName = nameText,
                                            age = ageText.toLongOrNull() ?: 25L,
                                            heightCm = heightText.toDoubleOrNull() ?: 165.0,
                                            weightKg = weightText.toDoubleOrNull() ?: 60.0,
                                            photoUri = photoUri,
                                            waterTargetMl = livePlan.recommendedWaterMl,
                                            proteinTargetG = livePlan.recommendedProteinG,
                                            gender = selectedGender
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.fillMaxWidth().testTag("settings_apply_recommended_btn")
                                ) {
                                    Text(if (isHindi) "सुझाए गए लक्ष्य लागू करें और सहेजें" else "Apply Recommended Goals & Save")
                                }
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.updateProfile(
                                    displayName = nameText,
                                    age = ageText.toLongOrNull() ?: 25L,
                                    heightCm = heightText.toDoubleOrNull() ?: 165.0,
                                    weightKg = weightText.toDoubleOrNull() ?: 60.0,
                                    photoUri = photoUri,
                                    waterTargetMl = waterTargetText.toLongOrNull() ?: livePlan.recommendedWaterMl,
                                    proteinTargetG = proteinTargetText.toLongOrNull() ?: livePlan.recommendedProteinG,
                                    gender = selectedGender
                                )
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth().testTag("settings_save_profile_btn")
                        ) {
                            Text("Save Profile & Targets")
                        }
                    }
                }
            }

            // 2. Two-Phone Shared Space & Invite Code / QR Code Management
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(strings.sharedSpace, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (isHindi) "केवल 2 जुड़े हुए दोस्तों के लिए निजी स्पेस (तीसरा उपयोगकर्ता ब्लॉक)" else "Private 2-user Friend connection • No 3rd user access",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Option A vs Option B selector
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = profile?.connectionMode != "same_account",
                                onClick = { viewModel.updateConnectionMode("separate") },
                                label = { Text("Option A: Separate Accounts") }
                            )
                            FilterChip(
                                selected = profile?.connectionMode == "same_account",
                                onClick = { viewModel.updateConnectionMode("same_account") },
                                label = { Text("Option B: Same Account") }
                            )
                        }

                        if (activeSpace == null) {
                            OutlinedTextField(
                                value = spaceNameInput,
                                onValueChange = { spaceNameInput = it },
                                label = { Text("Shared Space Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { viewModel.createSharedSpace(spaceNameInput) },
                                modifier = Modifier.fillMaxWidth().testTag("create_shared_space_btn")
                            ) {
                                Text(strings.createSpace)
                            }
                            HorizontalDivider()
                            OutlinedTextField(
                                value = joinCodeInput,
                                onValueChange = { joinCodeInput = it.uppercase() },
                                label = { Text("Enter 6-character Invite Code") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("join_code_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    if (joinCodeInput.isNotBlank()) {
                                        viewModel.joinSharedSpace(joinCodeInput)
                                        joinCodeInput = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("join_shared_space_btn")
                            ) {
                                Text(strings.joinSpace)
                            }
                        } else {
                            val isOwner = activeSpace.ownerId == viewModel.currentUserId
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(activeSpace.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (isOwner) "Role: Account Owner" else "Role: Connected Member",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    InviteQrCodeCard(inviteCode = activeSpace.inviteCode, size = 160.dp)
                                    Text(
                                        text = "Invite Code: ${activeSpace.inviteCode}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cb.setPrimaryClip(ClipData.newPlainText("Bhindla Invite Code", activeSpace.inviteCode))
                                        }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Copy")
                                        }
                                        Button(onClick = {
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Join my भिंडला (Bhindla) Shared Space '${activeSpace.name}' with invite code: ${activeSpace.inviteCode}"
                                                )
                                            }
                                            runCatching {
                                                context.startActivity(Intent.createChooser(sendIntent, "Share Invite Code"))
                                            }
                                        }) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Share")
                                        }
                                    }
                                    if (isOwner) {
                                        TextButton(onClick = { viewModel.regenerateInviteCode() }) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Regenerate Code (Revoke Old)")
                                        }
                                    }
                                }
                            }

                            // Connected Members List (Max 2 users)
                            Text("${strings.connectedMembers} (${activeSpace.memberUids.size}/2)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val spaceMembers = uiState.members.filter { it.spaceId == activeSpace.id }
                            if (spaceMembers.isEmpty()) {
                                Text("Waiting for second phone to join with invite code ${activeSpace.inviteCode}.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                spaceMembers.forEach { m ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            val mBadge = when (m.gender) {
                                                "MALE" -> "👨 "
                                                "FEMALE" -> "👩 "
                                                else -> ""
                                            }
                                            Text("$mBadge${m.displayName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text("Role: ${m.role.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (isOwner && m.userId != viewModel.currentUserId) {
                                            IconButton(onClick = { viewModel.removeMember(m.userId) }) {
                                                Icon(Icons.Default.PersonRemove, contentDescription = "Remove member", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { viewModel.leaveSharedSpace() },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isOwner) "Delete Shared Space & Revoke All Access" else "Leave Shared Space")
                            }
                        }
                    }
                }
            }

            // 2.5 Top Banner, Hero Photo & Ratio, Daily Quote, Font & Text Size (displayed inside Dashboard "आज की प्रगति" card)
            item {
                val isDark = LocalBhindlaMoodColors.current.isDark
                val previewSettings = heroCardSettings.copy(
                    bannerText = HeroCardSettingsStore.sanitizeBannerForPill(bannerDraft)
                        .ifBlank { HeroCardSettingsStore.DEFAULT_BANNER_TEXT },
                    quoteText = HeroCardSettingsStore.sanitizeQuoteForBox(quoteDraft),
                    fontKey = quoteFontKey,
                    fontSizeSp = quoteFontSizeSp
                )
                val previewFontFamily = remember(quoteFontKey) {
                    HeroQuoteFont.fromKey(quoteFontKey).toFontFamily()
                }
                val previewDisplaySize = HeroCardSettingsStore.effectiveDisplayFontSizeSp(previewSettings)
                val previewPillBg = MaterialTheme.colorScheme.primary
                val previewPillTextColor = previewPillBg.bestContrastOn()
                val previewAccentText = if (isDark) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary

                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatQuote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = if (isHindi) "प्रगति कार्ड बैनर, फ़ोटो व विचार" else "Progress Card Banner, Photo & Quote",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isHindi) "होम स्क्रीन के 'आज की प्रगति' बॉक्स में इसी तरह दिखेगा" else "Manage banner, photo ratio & quote for Today's Progress card",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Live Card Banner + Photo (with active Ratio) + Quote Preview
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = previewPillBg,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = previewSettings.effectiveBannerText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = previewPillTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }

                                HeroPhotoFrameBox(
                                    settings = previewSettings,
                                    isHindi = isHindi,
                                    isDark = isDark,
                                    primaryAccent = previewPillBg,
                                    accentTextColor = previewAccentText,
                                    maxFrameHeight = 160.dp,
                                    minFrameHeight = 76.dp,
                                    emptyHintText = if (isHindi) "नीचे से फ़ोटो जोड़ें" else "Add a photo below",
                                    modifier = Modifier.testTag("settings_hero_photo_preview")
                                )

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(50))
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(
                                                            MaterialTheme.colorScheme.primary,
                                                            MaterialTheme.colorScheme.secondary
                                                        )
                                                    )
                                                )
                                        )
                                        Text(
                                            text = "“${previewSettings.quoteText.ifBlank { if (isHindi) "सकारात्मक विचार से हर दिन सुंदर बनता है।" else "A calm mind makes every day brighter." }}”",
                                            fontFamily = previewFontFamily,
                                            fontSize = previewDisplaySize.sp,
                                            lineHeight = (previewDisplaySize + 5).sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            softWrap = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        // Hero Card Photo Add / Change / Ratio / Fit Management (Settings-only)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isHindi) "प्रगति कार्ड फ़ोटो व रेशियो" else "Progress Card Photo & Ratio",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isHindi) heroCardSettings.aspectRatioOption.labelHi else heroCardSettings.aspectRatioOption.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        heroPhotoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_hero_photo_pick_btn")
                                ) {
                                    Icon(
                                        imageVector = if (heroCardSettings.hasValidPhoto) Icons.Default.PhotoLibrary else Icons.Default.AddAPhoto,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (heroCardSettings.hasValidPhoto) {
                                            if (isHindi) "फ़ोटो बदलें" else "Change Photo"
                                        } else {
                                            if (isHindi) "फ़ोटो जोड़ें" else "Add Photo"
                                        },
                                        maxLines = 1
                                    )
                                }
                                if (heroCardSettings.hasValidPhoto) {
                                    OutlinedButton(
                                        onClick = {
                                            pendingHeroPhotoUri = null
                                            showHeroPhotoCropDialog = true
                                        },
                                        modifier = Modifier.testTag("settings_hero_photo_adjust_btn")
                                    ) {
                                        Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isHindi) "एडजस्ट" else "Adjust", maxLines = 1)
                                    }
                                    IconButton(
                                        onClick = {
                                            HeroCardSettingsStore.clearPhoto(context, viewModel.currentUserId)
                                            quoteSavedNotice = true
                                        },
                                        modifier = Modifier.testTag("settings_hero_photo_remove_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = if (isHindi) "फ़ोटो हटाएं" else "Remove photo",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            Text(
                                text = if (isHindi) "फ़ोटो का रेशियो चुनें (जैसी फ़ोटो हो वैसा सेट करें)" else "Choose Photo Aspect Ratio",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(HeroPhotoAspectRatio.entries) { ratioOption ->
                                    val selected = heroCardSettings.aspectRatioOption == ratioOption
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            HeroCardSettingsStore.savePhotoRatio(
                                                context = context,
                                                userId = viewModel.currentUserId,
                                                aspectRatio = ratioOption
                                            )
                                            quoteSavedNotice = true
                                        },
                                        label = {
                                            Text(
                                                text = if (isHindi) ratioOption.labelHi else ratioOption.labelEn,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = ratioOption.iconW.dp, height = ratioOption.iconH.dp)
                                                    .border(
                                                        width = 1.5.dp,
                                                        color = if (selected) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        shape = RoundedCornerShape(3.dp)
                                                    )
                                            )
                                        },
                                        modifier = Modifier.testTag("settings_hero_photo_ratio_${ratioOption.key}")
                                    )
                                }
                            }

                            if (heroCardSettings.hasValidPhoto) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = heroCardSettings.scaleMode == HeroPhotoScaleMode.AUTO_FIT,
                                        onClick = {
                                            HeroCardSettingsStore.savePhotoScaleMode(
                                                context = context,
                                                userId = viewModel.currentUserId,
                                                scaleMode = HeroPhotoScaleMode.AUTO_FIT
                                            )
                                            quoteSavedNotice = true
                                        },
                                        label = { Text(if (isHindi) "ऑटो फिट" else "Auto Fit", fontSize = 11.sp, maxLines = 1) },
                                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_hero_photo_scale_auto_fit")
                                    )
                                    FilterChip(
                                        selected = heroCardSettings.scaleMode == HeroPhotoScaleMode.CROP,
                                        onClick = {
                                            pendingHeroPhotoUri = null
                                            showHeroPhotoCropDialog = true
                                        },
                                        label = { Text(if (isHindi) "क्रॉप" else "Crop", fontSize = 11.sp, maxLines = 1) },
                                        leadingIcon = { Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_hero_photo_scale_crop")
                                    )
                                    FilterChip(
                                        selected = heroCardSettings.scaleMode == HeroPhotoScaleMode.FIT,
                                        onClick = {
                                            HeroCardSettingsStore.savePhotoScaleMode(
                                                context = context,
                                                userId = viewModel.currentUserId,
                                                scaleMode = HeroPhotoScaleMode.FIT
                                            )
                                            quoteSavedNotice = true
                                        },
                                        label = { Text(if (isHindi) "फुल फिट" else "Full Fit", fontSize = 11.sp, maxLines = 1) },
                                        leadingIcon = { Icon(Icons.Default.FitScreen, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_hero_photo_scale_fit")
                                    )
                                }
                            }
                        }

                        HorizontalDivider()

                        // Editable Top Banner Pill ("हमारे माई श्यामा जू को राज 🌸🌸")
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isHindi) "ऊपर का बैनर टेक्स्ट" else "Top Banner Text",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (bannerDraft != HeroCardSettingsStore.DEFAULT_BANNER_TEXT) {
                                    TextButton(
                                        onClick = {
                                            bannerDraft = HeroCardSettingsStore.DEFAULT_BANNER_TEXT
                                            HeroCardSettingsStore.saveQuoteStyle(
                                                context = context,
                                                userId = viewModel.currentUserId,
                                                quoteText = quoteDraft,
                                                fontKey = quoteFontKey,
                                                fontSizeSp = quoteFontSizeSp,
                                                bannerText = HeroCardSettingsStore.DEFAULT_BANNER_TEXT
                                            )
                                            quoteSavedNotice = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text(if (isHindi) "डिफ़ॉल्ट रखें" else "Reset Default", fontSize = 12.sp)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = bannerDraft,
                                onValueChange = { incoming ->
                                    if (incoming.length <= HeroCardSettingsStore.HIDDEN_MAX_BANNER_CHARS) {
                                        bannerDraft = incoming
                                        quoteSavedNotice = false
                                    }
                                },
                                singleLine = true,
                                placeholder = { Text(HeroCardSettingsStore.DEFAULT_BANNER_TEXT) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_hero_banner_input")
                            )
                        }

                        OutlinedTextField(
                            value = quoteDraft,
                            onValueChange = { incoming ->
                                if (incoming.length <= HeroCardSettingsStore.HIDDEN_MAX_QUOTE_CHARS) {
                                    quoteDraft = incoming
                                    quoteSavedNotice = false
                                }
                            },
                            label = { Text(if (isHindi) "अपना दैनिक विचार लिखें (जितना भी बड़ा)" else "Write Your Daily Quote (Full Length)") },
                            placeholder = {
                                Text(if (isHindi) "जैसे: हमारे माई श्यामा जू की कृपा सदा बनी रहे 🌸" else "e.g., Small calm steps create a beautiful day ✨")
                            },
                            minLines = 2,
                            maxLines = 8,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_daily_quote_input")
                        )

                        // Quick Quote Suggestions
                        val quickIdeas = if (isHindi) {
                            listOf(
                                "सकारात्मक सोच और शांत मन से हर दिन सुंदर बनता है ✨",
                                "राधे-राधे! आज का दिन प्रेम, शांति और ऊर्जा से भरा हो 🌸",
                                "स्वस्थ शरीर और प्रसन्न मन ही सबसे बड़ी संपत्ति है 💪"
                            )
                        } else {
                            listOf(
                                "A calm mind and gentle focus make every day brighter ✨",
                                "Small consistent steps build extraordinary days 🌸",
                                "Peace within brings strength to everything you do 💪"
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(quickIdeas) { idea ->
                                Surface(
                                    onClick = {
                                        quoteDraft = idea
                                        quoteSavedNotice = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = idea,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Font Style Picker (each option rendered in its own bundled Google Font)
                        Text(
                            text = if (isHindi) "फ़ॉन्ट स्टाइल चुनें" else "Font Style",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(HeroQuoteFont.entries) { fontOption ->
                                val optionFamily = remember(fontOption) { fontOption.toFontFamily() }
                                FilterChip(
                                    selected = quoteFontKey == fontOption.key,
                                    onClick = {
                                        quoteFontKey = fontOption.key
                                        HeroCardSettingsStore.saveQuoteStyle(
                                            context = context,
                                            userId = viewModel.currentUserId,
                                            quoteText = quoteDraft,
                                            fontKey = fontOption.key,
                                            fontSizeSp = quoteFontSizeSp
                                        )
                                        quoteSavedNotice = true
                                    },
                                    label = {
                                        Text(
                                            text = if (isHindi) fontOption.labelHi else fontOption.labelEn,
                                            fontFamily = optionFamily,
                                            fontSize = 13.sp
                                        )
                                    },
                                    modifier = Modifier.testTag("settings_quote_font_${fontOption.key}")
                                )
                            }
                        }

                        // Text Size Control
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isHindi) "टेक्स्ट साइज़" else "Text Size",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${quoteFontSizeSp} sp",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    12 to (if (isHindi) "छोटा" else "Small"),
                                    14 to (if (isHindi) "मध्यम" else "Medium"),
                                    16 to (if (isHindi) "बड़ा" else "Large"),
                                    18 to (if (isHindi) "बहुत बड़ा" else "XL")
                                ).forEach { (sz, lbl) ->
                                    FilterChip(
                                        selected = quoteFontSizeSp == sz,
                                        onClick = {
                                            quoteFontSizeSp = sz
                                            HeroCardSettingsStore.saveQuoteStyle(
                                                context = context,
                                                userId = viewModel.currentUserId,
                                                quoteText = quoteDraft,
                                                fontKey = quoteFontKey,
                                                fontSizeSp = sz
                                            )
                                            quoteSavedNotice = true
                                        },
                                        label = { Text(lbl) },
                                        modifier = Modifier.testTag("settings_quote_size_$sz")
                                    )
                                }
                            }
                            Slider(
                                value = quoteFontSizeSp.toFloat(),
                                onValueChange = { v ->
                                    quoteFontSizeSp = v.toInt().coerceIn(
                                        HeroCardSettingsStore.MIN_FONT_SIZE_SP,
                                        HeroCardSettingsStore.MAX_FONT_SIZE_SP
                                    )
                                    quoteSavedNotice = false
                                },
                                onValueChangeFinished = {
                                    HeroCardSettingsStore.saveQuoteStyle(
                                        context = context,
                                        userId = viewModel.currentUserId,
                                        quoteText = quoteDraft,
                                        fontKey = quoteFontKey,
                                        fontSizeSp = quoteFontSizeSp
                                    )
                                    quoteSavedNotice = true
                                },
                                valueRange = HeroCardSettingsStore.MIN_FONT_SIZE_SP.toFloat()..HeroCardSettingsStore.MAX_FONT_SIZE_SP.toFloat(),
                                steps = HeroCardSettingsStore.MAX_FONT_SIZE_SP - HeroCardSettingsStore.MIN_FONT_SIZE_SP - 1,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val saved = HeroCardSettingsStore.saveQuoteStyle(
                                        context = context,
                                        userId = viewModel.currentUserId,
                                        quoteText = quoteDraft,
                                        fontKey = quoteFontKey,
                                        fontSizeSp = quoteFontSizeSp,
                                        bannerText = bannerDraft
                                    )
                                    bannerDraft = saved.effectiveBannerText
                                    quoteDraft = saved.quoteText
                                    quoteSavedNotice = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_save_quote_btn")
                            ) {
                                Text(if (isHindi) "बैनर व विचार सेव करें" else "Save Banner & Quote")
                            }
                            if (quoteDraft.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        quoteDraft = ""
                                        HeroCardSettingsStore.saveQuoteStyle(
                                            context = context,
                                            userId = viewModel.currentUserId,
                                            quoteText = "",
                                            fontKey = quoteFontKey,
                                            fontSizeSp = quoteFontSizeSp,
                                            bannerText = bannerDraft
                                        )
                                        quoteSavedNotice = true
                                    },
                                    modifier = Modifier.testTag("settings_clear_quote_btn")
                                ) {
                                    Text(if (isHindi) "हटाएं" else "Clear")
                                }
                            }
                        }
                        if (quoteSavedNotice) {
                            Text(
                                text = if (isHindi) "✓ 'आज की प्रगति' बॉक्स में अपडेट हो गया" else "✓ Updated on Today's Progress card",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 3. Language & Theme Selection
            item {
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${strings.language} & ${strings.theme}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = profile?.language != "hi",
                                onClick = { viewModel.updateLanguage("en") },
                                label = { Text("English") },
                                modifier = Modifier.testTag("lang_en_chip")
                            )
                            FilterChip(
                                selected = profile?.language == "hi",
                                onClick = { viewModel.updateLanguage("hi") },
                                label = { Text("हिन्दी (Hindi)") },
                                modifier = Modifier.testTag("lang_hi_chip")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (mode, lbl) ->
                                FilterChip(
                                    selected = (profile?.themeMode ?: "system") == mode,
                                    onClick = { viewModel.updateThemeMode(mode) },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                        val otherName = uiState.connectedPersonName
                        SettingSwitchRow(
                            label = if (isHindi) {
                                if (otherName != null) "🎨 $otherName के मूड टैप पर थीम बदलें"
                                else "🎨 दूसरे फ़ोन के मूड टैप पर थीम बदलें"
                            } else {
                                if (otherName != null) "🎨 Sync Theme when $otherName Taps Mood"
                                else "🎨 Sync Theme when Connected Phone Taps Mood"
                            },
                            checked = uiState.syncPartnerMoodTheme
                        ) {
                            viewModel.setSyncPartnerMoodTheme(it)
                        }
                    }
                }
            }
            } // end CATEGORY A: PROFILE & FRIEND CONNECTION

            // =========================================================================
            // CATEGORY H: TIMELESS HABITS (NO TIME • TICK / CROSS IN SCHEDULE)
            // =========================================================================
            item {
                val activeHabitCount = uiState.trackedHabits.count { it.active }
                SettingsCategoryHeaderCard(
                    category = SettingsCategory.HABITS,
                    expanded = expandedCategory == SettingsCategory.HABITS,
                    badgeText = if (uiState.trackedHabits.isNotEmpty()) "$activeHabitCount active" else null,
                    isHindi = isHindi,
                    onToggle = {
                        expandedCategory = if (expandedCategory == SettingsCategory.HABITS) null else SettingsCategory.HABITS
                    }
                )
            }

            if (expandedCategory == SettingsCategory.HABITS) {
                item {
                    SettingsHabitsManagerCard(
                        habits = uiState.trackedHabits,
                        isHindi = isHindi,
                        onAddHabit = { title, kind, active ->
                            viewModel.saveTrackedHabit(existingId = null, title = title, kind = kind, active = active)
                        },
                        onUpdateHabit = { id, title, kind, active ->
                            viewModel.saveTrackedHabit(existingId = id, title = title, kind = kind, active = active)
                        },
                        onToggleActive = { id, active ->
                            viewModel.toggleTrackedHabitActive(id, active)
                        },
                        onDeleteHabit = { id ->
                            viewModel.deleteTrackedHabit(id)
                        },
                        onAddRoutine = { title, startTime, endTime ->
                            viewModel.saveSchedule(
                                existingId = null,
                                title = title,
                                description = "",
                                startTime = startTime,
                                endTime = endTime,
                                status = "PENDING",
                                repeatDays = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
                                reminderEnabled = true,
                                recordDate = DateTimeUtils.todayDate(),
                                planningScope = "PERSONAL",
                                isOwnDoc = true
                            )
                        }
                    )
                }
            } // end CATEGORY H: HABITS

            // =========================================================================
            // CATEGORY B: STUDY & DIVYADRISHTI PREFERENCES
            // =========================================================================
            item {
                SettingsCategoryHeaderCard(
                    category = SettingsCategory.STUDY,
                    expanded = expandedCategory == SettingsCategory.STUDY,
                    isHindi = isHindi,
                    onToggle = {
                        expandedCategory = if (expandedCategory == SettingsCategory.STUDY) null else SettingsCategory.STUDY
                    }
                )
            }

            if (expandedCategory == SettingsCategory.STUDY) {
            item {
                DivyadrishtiCallPrefsCard(
                    uiState = uiState,
                    viewModel = viewModel,
                    isHindi = isHindi
                )
            }

            // 4. Privacy & Individual Sharing Permissions
            item {
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(strings.privacyControls, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Choose exactly what connected members can see in real time.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))

                        SettingSwitchRow("Share Daily Schedule", profile?.shareSchedule ?: true) {
                            viewModel.updateSharingPref("shareSchedule", BhindlaRepository.COL_SCHEDULES, it)
                        }
                        SettingSwitchRow("Share To-Do Tasks", profile?.shareTasks ?: true) {
                            viewModel.updateSharingPref("shareTasks", BhindlaRepository.COL_TASKS, it)
                        }
                        SettingSwitchRow("Share Food Diary", profile?.shareFood ?: true) {
                            viewModel.updateSharingPref("shareFood", BhindlaRepository.COL_FOOD, it)
                        }
                        SettingSwitchRow("Share Milk Tracker", profile?.shareMilk ?: true) {
                            viewModel.updateSharingPref("shareMilk", BhindlaRepository.COL_MILK, it)
                        }
                        SettingSwitchRow("Share Protein Tracker", profile?.shareProtein ?: true) {
                            viewModel.updateSharingPref("shareProtein", BhindlaRepository.COL_PROTEIN, it)
                        }
                        SettingSwitchRow("Share Water Tracker", profile?.shareWater ?: true) {
                            viewModel.updateSharingPref("shareWater", BhindlaRepository.COL_WATER, it)
                        }
                        SettingSwitchRow("Share Sleep Tracker", profile?.shareSleep ?: true) {
                            viewModel.updateSharingPref("shareSleep", BhindlaRepository.COL_SLEEP, it)
                        }
                        SettingSwitchRow("Share Emotions & Mood", profile?.shareEmotion ?: true) {
                            viewModel.updateSharingPref("shareEmotion", BhindlaRepository.COL_EMOTIONS, it)
                        }
                        SettingSwitchRow("Share MD (Private by Default)", profile?.sharePeriod ?: false) { enable ->
                            if (enable) showPeriodConsentDialog = true
                            else viewModel.updateSharingPref("sharePeriod", BhindlaRepository.COL_PERIODS, false)
                        }
                    }
                }
            }

            // 4B. Goal Planning, Auto Carry-Forward & Planning Reminders
            item {
                val pSettings = uiState.planningSettings
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isHindi) "लक्ष्य प्लानिंग और ऑटो कैरी-फ़ॉरवर्ड" else "Goal Planning & Auto Carry-Forward",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Control automatic unfinished task rollover, schedule task sync, and goal deadline alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        SettingSwitchRow(
                            label = "Automatically move unfinished tasks to the next day",
                            checked = pSettings.autoCarryForwardEnabled
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(autoCarryForwardEnabled = enabled) }
                        }
                        SettingSwitchRow(
                            label = "Auto-complete linked To-Do task from Daily Schedule",
                            checked = pSettings.autoCompleteTaskFromSchedule
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(autoCompleteTaskFromSchedule = enabled) }
                        }
                        SettingSwitchRow(
                            label = "Task Due Reminders",
                            checked = pSettings.taskRemindersEnabled
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(taskRemindersEnabled = enabled) }
                        }
                        SettingSwitchRow(
                            label = "Schedule Activity Reminders",
                            checked = pSettings.scheduleRemindersEnabled
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(scheduleRemindersEnabled = enabled) }
                        }
                        SettingSwitchRow(
                            label = "Monthly & Weekly Goal Deadline Alerts",
                            checked = pSettings.goalDeadlineRemindersEnabled
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(goalDeadlineRemindersEnabled = enabled) }
                        }
                        SettingSwitchRow(
                            label = "Overdue Task Alerts",
                            checked = pSettings.overdueAlertsEnabled
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(overdueAlertsEnabled = enabled) }
                        }
                        SettingSwitchRow(
                            label = "Daily Planning Reminder (${DateTimeUtils.formatHourMinute(pSettings.dailyPlanningReminderHour, pSettings.dailyPlanningReminderMinute)})",
                            checked = pSettings.dailyPlanningReminderEnabled
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(dailyPlanningReminderEnabled = enabled) }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        Text(
                            text = if (isHindi) "दोस्त और कॉमन शेड्यूल अलर्ट (व्यक्तिगत नियंत्रण)" else "Friend & Common Schedule Alerts (Per-User)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isHindi) "ये अलर्ट केवल आपके फ़ोन पर लागू होते हैं — आपके दोस्त की सेटिंग नहीं बदलती।" else "Your notification choices apply only to your phone and never alter your friend's alerts.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SettingSwitchRow(
                            label = "Common Schedule Reminders & Time Change Alerts",
                            checked = pSettings.commonScheduleAlertsEnabled
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(commonScheduleAlertsEnabled = enabled) }
                        }
                        SettingSwitchRow(
                            label = "Common Task & Shared Goal Alerts",
                            checked = pSettings.commonTaskAlertsEnabled
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(commonTaskAlertsEnabled = enabled) }
                        }
                        SettingSwitchRow(
                            label = "Friend's Shared Activity & Completion Alerts",
                            checked = pSettings.friendActivityAlertsEnabled
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(friendActivityAlertsEnabled = enabled) }
                        }
                        SettingSwitchRow(
                            label = "Weekly Progress Summary Alert",
                            checked = pSettings.weeklyProgressSummaryEnabled
                        ) { enabled ->
                            viewModel.updatePlanningSettings { it.copy(weeklyProgressSummaryEnabled = enabled) }
                        }
                    }
                }
            }

            // 5. Granular 9-Category Notification Settings
            item {
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(strings.notifications, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SettingSwitchRow("Daily Schedule Reminders", profile?.notifySchedule ?: true) { viewModel.updateNotificationPref("notifySchedule", it) }
                        SettingSwitchRow("Pending Task Alerts", profile?.notifyTasks ?: true) { viewModel.updateNotificationPref("notifyTasks", it) }
                        SettingSwitchRow("Food Reminders", profile?.notifyFood ?: true) { viewModel.updateNotificationPref("notifyFood", it) }
                        SettingSwitchRow("Water Reminders", profile?.notifyWater ?: true) { viewModel.updateNotificationPref("notifyWater", it) }
                        SettingSwitchRow("Milk Reminders", profile?.notifyMilk ?: true) { viewModel.updateNotificationPref("notifyMilk", it) }
                        SettingSwitchRow("Sleep Reminders", profile?.notifySleep ?: true) { viewModel.updateNotificationPref("notifySleep", it) }
                        SettingSwitchRow("Wake-Up Alarms", profile?.notifyAlarms ?: true) { viewModel.updateNotificationPref("notifyAlarms", it) }
                        SettingSwitchRow("MD Reminders", profile?.notifyPeriod ?: true) { viewModel.updateNotificationPref("notifyPeriod", it) }
                        SettingSwitchRow("New Shared Activity Updates", profile?.notifySharedUpdates ?: true) { viewModel.updateNotificationPref("notifySharedUpdates", it) }
                        Spacer(Modifier.height(8.dp))
                        DrinkReminderStatusCard(
                            config = uiState.waterReminder,
                            isHindi = isHindi,
                            onToggleEnabled = { viewModel.toggleDrinkReminder(DrinkReminderType.WATER, it) },
                            onOpenCustomize = { activeDrinkReminderDialog = DrinkReminderType.WATER }
                        )
                        Spacer(Modifier.height(8.dp))
                        DrinkReminderStatusCard(
                            config = uiState.milkReminder,
                            isHindi = isHindi,
                            onToggleEnabled = { viewModel.toggleDrinkReminder(DrinkReminderType.MILK, it) },
                            onOpenCustomize = { activeDrinkReminderDialog = DrinkReminderType.MILK }
                        )
                    }
                }
            }
            } // end CATEGORY B: STUDY & DIVYADRISHTI PREFERENCES

            // =========================================================================
            // CATEGORY C: HEALTH, SLEEP & ALARMS
            // =========================================================================
            item {
                SettingsCategoryHeaderCard(
                    category = SettingsCategory.HEALTH,
                    expanded = expandedCategory == SettingsCategory.HEALTH,
                    badgeText = if (uiState.smartSleep.autoSleepEnabled) "Auto" else null,
                    isHindi = isHindi,
                    onToggle = {
                        expandedCategory = if (expandedCategory == SettingsCategory.HEALTH) null else SettingsCategory.HEALTH
                    }
                )
            }

            if (expandedCategory == SettingsCategory.HEALTH) {
                item {
                    HealthModulesAndSleepCard(
                        uiState = uiState,
                        viewModel = viewModel,
                        isHindi = isHindi
                    )
                }
            }

            // =========================================================================
            // CATEGORY D: APP UPDATES & STORAGE
            // =========================================================================
            item {
                SettingsCategoryHeaderCard(
                    category = SettingsCategory.UPDATES,
                    expanded = expandedCategory == SettingsCategory.UPDATES,
                    badgeText = if (uiState.pendingSyncCount > 0) "${uiState.pendingSyncCount} sync" else "v${BuildConfig.VERSION_NAME}",
                    isHindi = isHindi,
                    onToggle = {
                        expandedCategory = if (expandedCategory == SettingsCategory.UPDATES) null else SettingsCategory.UPDATES
                    }
                )
            }

            if (expandedCategory == SettingsCategory.UPDATES) {
            // 5B. App Updates (GitHub Releases Auto-Update)
            item {
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = if (isHindi) "ऐप अपडेट (APK)" else "App Updates (APK)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isHindi) {
                                "नया अपडेट आने पर ऐप खुलते ही पॉपअप दिखेगा और यहीं ऐप के अंदर डायरेक्ट अपडेट हो जाएगा।"
                            } else {
                                "Checks for new updates on launch and downloads & installs directly inside Bhindla without opening a browser."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!updateStatusMessage.isNullOrBlank()) {
                            Text(
                                text = updateStatusMessage.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(
                            enabled = !checkingUpdate,
                            onClick = {
                                checkingUpdate = true
                                updateStatusMessage = null
                                settingsScope.launch {
                                    when (val res = AppUpdateChecker.checkForUpdate()) {
                                        is AppUpdateCheckResult.UpdateAvailable -> {
                                            manualUpdateInfo = res.info
                                            updateStatusMessage = if (isHindi) {
                                                "नया वर्ज़न ${res.info.latestVersionLabel} उपलब्ध है!"
                                            } else {
                                                "New version ${res.info.latestVersionLabel} is available!"
                                            }
                                        }
                                        is AppUpdateCheckResult.UpToDate -> {
                                            updateStatusMessage = if (isHindi) {
                                                "आप पहले से लेटेस्ट वर्ज़न (v${BuildConfig.VERSION_NAME}) पर हैं ✅"
                                            } else {
                                                "You're already on the latest version (v${BuildConfig.VERSION_NAME}) ✅"
                                            }
                                        }
                                        is AppUpdateCheckResult.Failed -> {
                                            updateStatusMessage = if (isHindi) {
                                                "अपडेट चेक नहीं हो सका: ${res.reason}"
                                            } else {
                                                "Could not check update: ${res.reason}"
                                            }
                                        }
                                    }
                                    checkingUpdate = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("settings_check_update_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (checkingUpdate) {
                                    if (isHindi) "अपडेट चेक हो रहा है..." else "Checking for Update..."
                                } else {
                                    if (isHindi) "नया अपडेट चेक करें" else "Check for Update"
                                }
                            )
                        }
                    }
                }
            }

            // 5C. Offline Storage, Pending Queue & Cache Cleanup
            item {
                OfflineStorageAndSyncCard(
                    uiState = uiState,
                    viewModel = viewModel,
                    isHindi = isHindi
                )
            }

            // 6. Export Data, Logout, Delete Account
            item {
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Account & Data Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Offline Room cache entries: ${uiState.offlineCachedCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        OutlinedButton(
                            onClick = {
                                fbNewPassword = ""
                                fbConfirmPassword = ""
                                fbPasswordFeedback = null
                                fbPasswordIsError = false
                                fbShowPassword = false
                                showFirebasePasswordDialog = true
                            },
                            modifier = Modifier.fillMaxWidth().testTag("settings_set_login_password_btn")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isHindi) "Gmail लॉगिन पासवर्ड सेट / बदलें" else "Set / Change Login Password")
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.exportUserData { jsonContent ->
                                    try {
                                        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                        val outFile = File(exportDir, "bhindla_export_${DateTimeUtils.todayDate()}.json")
                                        outFile.writeText(jsonContent)
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Export Bhindla Data"))
                                    } catch (_: Exception) {
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("settings_export_data_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.exportData)
                        }

                        Button(
                            onClick = onSignOut,
                            modifier = Modifier.fillMaxWidth().testTag("settings_logout_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.logout)
                        }

                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().testTag("settings_delete_account_btn")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.deleteAccount)
                        }
                    }
                }
            }
            } // end CATEGORY D: APP UPDATES & STORAGE

            item { Spacer(Modifier.height(48.dp)) }
        }
    }

    if (showPeriodConsentDialog) {
        AlertDialog(
            onDismissRequest = { showPeriodConsentDialog = false },
            title = { Text("Confirm Period Sharing") },
            text = { Text("Period logs are strictly private by default. Do you explicitly consent to share your period logs with connected members in your Shared Space?") },
            confirmButton = {
                Button(onClick = {
                    showPeriodConsentDialog = false
                    viewModel.updateSharingPref("sharePeriod", BhindlaRepository.COL_PERIODS, true)
                }) { Text("Enable Sharing") }
            },
            dismissButton = { TextButton(onClick = { showPeriodConsentDialog = false }) { Text("Cancel") } }
        )
    }

    if (showFirebasePasswordDialog) {
        val visualTransform = if (fbShowPassword) VisualTransformation.None else PasswordVisualTransformation()
        AlertDialog(
            onDismissRequest = { if (!fbPasswordBusy) showFirebasePasswordDialog = false },
            title = {
                Text(if (isHindi) "लॉगिन पासवर्ड सेट / बदलें" else "Set / Change Login Password")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isHindi) {
                            "अपने Gmail (${Firebase.auth.currentUser?.email.orEmpty()}) के लिए नया पासवर्ड सेट करें ताकि अगली बार Gmail और पासवर्ड से सीधे लॉगिन हो सके।"
                        } else {
                            "Set a new password for ${Firebase.auth.currentUser?.email.orEmpty()} so you can log in directly with Gmail & Password."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = fbNewPassword,
                        onValueChange = {
                            fbNewPassword = it
                            fbPasswordFeedback = null
                        },
                        label = { Text(if (isHindi) "नया पासवर्ड (कम से कम 6 अक्षर)" else "New Password (min 6 chars)") },
                        singleLine = true,
                        visualTransformation = visualTransform,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { fbShowPassword = !fbShowPassword }) {
                                Icon(
                                    imageVector = if (fbShowPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (fbShowPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("settings_fb_new_password_input")
                    )
                    OutlinedTextField(
                        value = fbConfirmPassword,
                        onValueChange = {
                            fbConfirmPassword = it
                            fbPasswordFeedback = null
                        },
                        label = { Text(if (isHindi) "पासवर्ड दोबारा डालें" else "Confirm Password") },
                        singleLine = true,
                        visualTransformation = visualTransform,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("settings_fb_confirm_password_input")
                    )
                    if (!fbPasswordFeedback.isNullOrBlank()) {
                        Text(
                            text = fbPasswordFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (fbPasswordIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !fbPasswordBusy,
                    onClick = {
                        val user = Firebase.auth.currentUser
                        val userEmail = user?.email.orEmpty()
                        when {
                            user == null || userEmail.isBlank() -> {
                                fbPasswordIsError = true
                                fbPasswordFeedback = if (isHindi) "पहले लॉगिन करें।" else "Please sign in first."
                            }
                            fbNewPassword.length < 6 -> {
                                fbPasswordIsError = true
                                fbPasswordFeedback = if (isHindi) "पासवर्ड कम से कम 6 अक्षर का होना चाहिए।" else "Password must be at least 6 characters."
                            }
                            fbNewPassword != fbConfirmPassword -> {
                                fbPasswordIsError = true
                                fbPasswordFeedback = if (isHindi) "दोनों पासवर्ड मेल नहीं खा रहे।" else "Passwords do not match."
                            }
                            else -> {
                                fbPasswordBusy = true
                                fbPasswordFeedback = null
                                settingsScope.launch {
                                    try {
                                        val hasPasswordProvider = user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
                                        if (hasPasswordProvider) {
                                            user.updatePassword(fbNewPassword).await()
                                        } else {
                                            val cred = EmailAuthProvider.getCredential(userEmail, fbNewPassword)
                                            user.linkWithCredential(cred).await()
                                        }
                                        fbPasswordBusy = false
                                        fbPasswordIsError = false
                                        fbPasswordFeedback = if (isHindi) {
                                            "नया पासवर्ड सेव हो गया! अब आप इस Gmail और पासवर्ड से लॉगिन कर सकते हैं।"
                                        } else {
                                            "Password saved! You can now sign in using your Gmail and this password."
                                        }
                                    } catch (e: FirebaseAuthRecentLoginRequiredException) {
                                        runCatching { Firebase.auth.sendPasswordResetEmail(userEmail).await() }
                                        fbPasswordBusy = false
                                        fbPasswordIsError = false
                                        fbPasswordFeedback = if (isHindi) {
                                            "सुरक्षा के लिए $userEmail पर पासवर्ड रीसेट लिंक भेजा गया है — Gmail खोलकर नया पासवर्ड सेट करें।"
                                        } else {
                                            "For security, a password reset link was sent to $userEmail — open it to set your new password."
                                        }
                                    } catch (e: Exception) {
                                        fbPasswordBusy = false
                                        fbPasswordIsError = true
                                        fbPasswordFeedback = e.localizedMessage ?: if (isHindi) "पासवर्ड सेव नहीं हो सका।" else "Could not update password."
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("settings_fb_save_password_btn")
                ) {
                    Text(if (fbPasswordBusy) (if (isHindi) "सेव हो रहा है..." else "Saving...") else (if (isHindi) "सेव करें" else "Save"))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !fbPasswordBusy,
                    onClick = { showFirebasePasswordDialog = false }
                ) {
                    Text(if (isHindi) "बंद करें" else "Close")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account Permanently?") },
            text = { Text("This will delete all your Bhindla records from Cloud Firestore, clear local offline storage, and permanently remove your Firebase account.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAccount(onComplete = onSignOut)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Permanently") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showHeroPhotoCropDialog) {
        HeroPhotoCropDialog(
            sourceUri = pendingHeroPhotoUri,
            existingFilePath = if (pendingHeroPhotoUri == null) heroCardSettings.effectiveOriginalPhotoPath.ifBlank { null } else null,
            initialMode = if (pendingHeroPhotoUri != null) HeroPhotoScaleMode.AUTO_FIT else heroCardSettings.scaleMode,
            initialAspectRatio = heroCardSettings.aspectRatioOption,
            isHindi = isHindi,
            onPickAnother = {
                heroPhotoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemovePhoto = if (heroCardSettings.hasValidPhoto) {
                {
                    HeroCardSettingsStore.clearPhoto(context, viewModel.currentUserId)
                    pendingHeroPhotoUri = null
                    showHeroPhotoCropDialog = false
                    quoteSavedNotice = true
                }
            } else null,
            onSaved = { savedPath, originalPath, scaleMode, aspectRatio ->
                HeroCardSettingsStore.savePhoto(
                    context = context,
                    userId = viewModel.currentUserId,
                    photoPath = savedPath,
                    scaleMode = scaleMode,
                    aspectRatio = aspectRatio,
                    originalPhotoPath = originalPath
                )
                pendingHeroPhotoUri = null
                showHeroPhotoCropDialog = false
                quoteSavedNotice = true
            },
            onDismiss = {
                pendingHeroPhotoUri = null
                showHeroPhotoCropDialog = false
            }
        )
    }

    manualUpdateInfo?.let { info ->
        AppUpdateAvailableDialog(
            info = info,
            isHindi = isHindi,
            onDismiss = { manualUpdateInfo = null }
        )
    }

    activeDrinkReminderDialog?.let { reminderType ->
        val config = if (reminderType == DrinkReminderType.WATER) uiState.waterReminder else uiState.milkReminder
        CustomDrinkReminderDialog(
            initialConfig = config,
            isHindi = isHindi,
            onDismiss = { activeDrinkReminderDialog = null },
            onSave = { updated ->
                viewModel.saveDrinkReminder(updated)
                activeDrinkReminderDialog = null
            },
            onTestNotification = { preview ->
                viewModel.sendTestDrinkReminder(preview)
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
