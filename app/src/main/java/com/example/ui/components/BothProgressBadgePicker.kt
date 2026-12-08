package com.example.ui.components

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.util.DateTimeUtils
import java.io.File

data class BothProgressBadgePrefs(
    val mode: String = MODE_EMOJI, // "EMOJI" or "PHOTO"
    val emoji: String = DEFAULT_EMOJI,
    val photoPath: String = ""
) {
    val hasValidPhoto: Boolean
        get() = mode == MODE_PHOTO && photoPath.isNotBlank() &&
            (photoPath.startsWith("http") || File(photoPath).exists())

    companion object {
        const val MODE_EMOJI = "EMOJI"
        const val MODE_PHOTO = "PHOTO"
        const val DEFAULT_EMOJI = "🌟"
    }
}

object BothProgressBadgeStore {
    private const val PREFS_NAME = "bhindla_mood_prefs"
    private const val KEY_MODE = "both_progress_badge_mode"
    private const val KEY_EMOJI = "both_progress_badge_emoji"
    private const val KEY_PHOTO = "both_progress_badge_photo"

    fun load(context: Context): BothProgressBadgePrefs {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mode = prefs.getString(KEY_MODE, BothProgressBadgePrefs.MODE_EMOJI) ?: BothProgressBadgePrefs.MODE_EMOJI
        val emoji = prefs.getString(KEY_EMOJI, BothProgressBadgePrefs.DEFAULT_EMOJI)
            ?.ifBlank { BothProgressBadgePrefs.DEFAULT_EMOJI }
            ?: BothProgressBadgePrefs.DEFAULT_EMOJI
        val photo = prefs.getString(KEY_PHOTO, "") ?: ""
        return BothProgressBadgePrefs(mode = mode, emoji = emoji, photoPath = photo)
    }

    fun saveEmoji(context: Context, emoji: String): BothProgressBadgePrefs {
        val clean = emoji.trim().ifBlank { BothProgressBadgePrefs.DEFAULT_EMOJI }.take(8)
        val current = load(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, BothProgressBadgePrefs.MODE_EMOJI)
            .putString(KEY_EMOJI, clean)
            .apply()
        return current.copy(mode = BothProgressBadgePrefs.MODE_EMOJI, emoji = clean)
    }

    fun savePhoto(context: Context, path: String): BothProgressBadgePrefs {
        val current = load(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, BothProgressBadgePrefs.MODE_PHOTO)
            .putString(KEY_PHOTO, path)
            .apply()
        return current.copy(mode = BothProgressBadgePrefs.MODE_PHOTO, photoPath = path)
    }

    fun clearPhoto(context: Context): BothProgressBadgePrefs {
        val current = load(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, BothProgressBadgePrefs.MODE_EMOJI)
            .remove(KEY_PHOTO)
            .apply()
        return current.copy(mode = BothProgressBadgePrefs.MODE_EMOJI, photoPath = "")
    }
}

@Composable
fun BothProgressBadgeAvatar(
    badge: BothProgressBadgePrefs,
    size: Dp = 36.dp,
    showEditIndicator: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f))
            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (badge.hasValidPhoto) {
            val model: Any = if (badge.photoPath.startsWith("/")) File(badge.photoPath) else badge.photoPath
            AsyncImage(
                model = model,
                contentDescription = "Both progress custom photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Text(
                text = badge.emoji,
                fontSize = (size.value * 0.54f).sp
            )
        }

        if (showEditIndicator) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Change icon or photo",
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BothProgressBadgePickerDialog(
    current: BothProgressBadgePrefs,
    isHindi: Boolean,
    onUpdated: (BothProgressBadgePrefs) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedEmoji by remember(current.emoji) { mutableStateOf(current.emoji) }
    var customEmojiText by remember { mutableStateOf("") }

    val quickEmojis = remember {
        listOf("🌟", "✨", "🔥", "🎯", "🌸", "🦋", "👑", "🌈", "💫", "🍀", "💎", "🧸", "🎵", "🚀", "🏆", "🌻")
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = DateTimeUtils.copyPickedPhotoToInternal(context, uri, "both_progress_badge")
            if (savedPath != null) {
                val updated = BothProgressBadgeStore.savePhoto(context, savedPath)
                onUpdated(updated)
                onDismiss()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isHindi) "कस्टम फ़ोटो या इमोजी चुनें" else "Choose Custom Photo or Emoji",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BothProgressBadgeAvatar(
                        badge = if (current.hasValidPhoto) current else current.copy(mode = BothProgressBadgePrefs.MODE_EMOJI, emoji = selectedEmoji),
                        size = 54.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHindi) "दोनों की प्रगति का आइकन" else "Both Progress Icon",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isHindi) "अपनी पसंद की फ़ोटो लगाएँ या कोई भी इमोजी चुनें।" else "Pick any custom photo from gallery or choose an emoji.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Zero-permission Android Photo Picker button
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("both_badge_pick_photo_btn")
                ) {
                    Icon(Icons.Default.AddAPhoto, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "गैलरी से कस्टम फ़ोटो चुनें" else "Pick Custom Photo from Gallery",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (current.hasValidPhoto) {
                    TextButton(
                        onClick = {
                            val updated = BothProgressBadgeStore.clearPhoto(context)
                            onUpdated(updated)
                        },
                        modifier = Modifier.testTag("both_badge_remove_photo_btn")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isHindi) "फ़ोटो हटाएँ (इमोजी उपयोग करें)" else "Remove Photo (Use Emoji)")
                    }
                }

                Text(
                    text = if (isHindi) "या इमोजी चुनें" else "Or Choose an Emoji",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickEmojis.forEach { em ->
                        val selected = selectedEmoji == em
                        Surface(
                            onClick = {
                                selectedEmoji = em
                                customEmojiText = ""
                            },
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = em, fontSize = 21.sp)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customEmojiText,
                    onValueChange = {
                        customEmojiText = it.take(4)
                        if (it.isNotBlank()) selectedEmoji = it.trim().take(4)
                    },
                    label = { Text(if (isHindi) "अपना कोई भी इमोजी टाइप करें" else "Type any custom emoji") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("both_badge_custom_emoji_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = customEmojiText.trim().ifBlank { selectedEmoji }
                    val updated = BothProgressBadgeStore.saveEmoji(context, chosen)
                    onUpdated(updated)
                    onDismiss()
                },
                modifier = Modifier.testTag("both_badge_save_emoji_btn")
            ) {
                Text(if (isHindi) "इमोजी सेव करें" else "Save Emoji")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "बंद करें" else "Close")
            }
        }
    )
}
