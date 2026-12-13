package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.util.ApkDownloadState
import com.example.util.ApkInstallCompatibility
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@Composable
fun AppUpdateAvailableDialog(
    info: AppUpdateInfo,
    isHindi: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloadState by remember(info.latestTag) { mutableStateOf<ApkDownloadState>(ApkDownloadState.Idle) }
    var activeDownloadJob by remember(info.latestTag) { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeDownloadJob?.cancel()
        }
    }

    fun triggerInstall(apkFile: File) {
        when (val compat = AppUpdateChecker.verifyApkCompatibility(context, apkFile)) {
            ApkInstallCompatibility.Compatible -> {
                if (AppUpdateChecker.canInstallPackages(context)) {
                    downloadState = ApkDownloadState.ReadyToInstall(apkFile)
                    val launched = AppUpdateChecker.launchInAppApkInstall(context, apkFile)
                    if (!launched) {
                        downloadState = ApkDownloadState.Failed(
                            if (isHindi) "इंस्टॉलर खुल नहीं सका। कृपया दोबारा कोशिश करें।"
                            else "Could not open Android installer. Please try again."
                        )
                    }
                } else {
                    downloadState = ApkDownloadState.NeedsInstallPermission(apkFile)
                }
            }

            is ApkInstallCompatibility.SignatureMismatch -> {
                downloadState = ApkDownloadState.SignatureConflict(
                    installedFingerprint = compat.installedFingerprint,
                    downloadedFingerprint = compat.downloadedFingerprint
                )
            }

            is ApkInstallCompatibility.DowngradeBlocked -> {
                downloadState = ApkDownloadState.Failed(
                    if (isHindi) {
                        "फ़ोन में पहले से नया वर्ज़न (Build ${compat.installedVersionCode}) इंस्टॉल है, इसलिए पुराना Build ${compat.downloadedVersionCode} ओवरराइट नहीं किया जा सकता।"
                    } else {
                        "Your phone already has a newer build (v${compat.installedVersionCode}) installed than this release (v${compat.downloadedVersionCode})."
                    }
                )
            }

            is ApkInstallCompatibility.PackageMismatch -> {
                downloadState = ApkDownloadState.Failed(
                    if (isHindi) "डाउनलोड किया गया APK पैकेज आईडी इस ऐप से मेल नहीं खाता।"
                    else "Downloaded APK package ID (${compat.actualPackage}) does not match this app."
                )
            }

            is ApkInstallCompatibility.UnreadableArchive -> {
                downloadState = ApkDownloadState.Failed(compat.reason)
            }
        }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val current = downloadState
        if (current is ApkDownloadState.NeedsInstallPermission) {
            if (AppUpdateChecker.canInstallPackages(context)) {
                triggerInstall(current.apkFile)
            }
        }
    }

    fun startInAppDownload() {
        activeDownloadJob?.cancel()
        downloadState = ApkDownloadState.Downloading(0L, info.apkSizeBytes)
        activeDownloadJob = scope.launch {
            try {
                val result = AppUpdateChecker.downloadApkInApp(
                    context = context,
                    info = info,
                    onProgress = { downloaded, total ->
                        downloadState = ApkDownloadState.Downloading(downloaded, total)
                    }
                )
                result.fold(
                    onSuccess = { apkFile ->
                        triggerInstall(apkFile)
                    },
                    onFailure = { error ->
                        downloadState = ApkDownloadState.Failed(
                            error.localizedMessage ?: if (isHindi) {
                                "अपडेट डाउनलोड नहीं हो सका। इंटरनेट जांचें और फिर कोशिश करें।"
                            } else {
                                "Update download failed. Check your connection and retry."
                            }
                        )
                    }
                )
            } catch (_: CancellationException) {
                downloadState = ApkDownloadState.Idle
            }
        }
    }

    val isDownloading = downloadState is ApkDownloadState.Downloading

    AlertDialog(
        onDismissRequest = {
            if (!isDownloading) onDismiss()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = !isDownloading
        ),
        icon = {
            val iconVector = when (downloadState) {
                is ApkDownloadState.ReadyToInstall -> Icons.Default.CheckCircle
                is ApkDownloadState.NeedsInstallPermission -> Icons.Default.Security
                is ApkDownloadState.SignatureConflict -> Icons.Default.WarningAmber
                is ApkDownloadState.Failed -> Icons.Default.ErrorOutline
                else -> Icons.Default.SystemUpdate
            }
            val iconTint = when (downloadState) {
                is ApkDownloadState.Failed, is ApkDownloadState.SignatureConflict -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = when (downloadState) {
                    is ApkDownloadState.Downloading ->
                        if (isHindi) "अपडेट डाउनलोड हो रहा है..." else "Downloading Update..."
                    is ApkDownloadState.NeedsInstallPermission ->
                        if (isHindi) "एक बार अनुमति दें" else "Allow In-App Updates"
                    is ApkDownloadState.ReadyToInstall ->
                        if (isHindi) "अपडेट इंस्टॉल के लिए तैयार" else "Ready to Install Update"
                    is ApkDownloadState.SignatureConflict ->
                        if (isHindi) "एक बार साफ़ इंस्टॉल ज़रूरी है" else "One-Time Clean Reinstall Needed"
                    is ApkDownloadState.Failed ->
                        if (isHindi) "अपडेट पूरा नहीं हो सका" else "Update Interrupted"
                    ApkDownloadState.Idle ->
                        if (isHindi) "नया ऐप अपडेट उपलब्ध है!" else "New App Update Available!"
                },
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (info.apkSizeBytes > 0L) {
                                "${if (isHindi) "वर्ज़न" else "Version"} • ${AppUpdateChecker.formatBytes(info.apkSizeBytes)}"
                            } else {
                                if (isHindi) "वर्ज़न अपडेट" else "Version"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${info.currentVersionLabel}  →  ${info.latestVersionLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                when (val state = downloadState) {
                    ApkDownloadState.Idle -> {
                        if (info.releaseNotes.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 170.dp)
                            ) {
                                Text(
                                    text = info.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(10.dp)
                                )
                            }
                        }

                        Text(
                            text = if (isHindi) {
                                "अपडेट यहीं ऐप के अंदर डाउनलोड होकर तुरंत इंस्टॉल होगा — किसी वेबसाइट पर नहीं जाना पड़ेगा और आपका सारा डेटा सुरक्षित रहेगा।"
                            } else {
                                "Updates directly inside Bhindla with no browser redirect — all your saved data stays safe."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    is ApkDownloadState.Downloading -> {
                        val fraction = state.progressFraction
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (fraction != null) {
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .testTag("app_update_progress_bar")
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .testTag("app_update_progress_bar")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val sizeText = if (state.totalBytes > 0L) {
                                    "${AppUpdateChecker.formatBytes(state.downloadedBytes)} / ${AppUpdateChecker.formatBytes(state.totalBytes)}"
                                } else {
                                    AppUpdateChecker.formatBytes(state.downloadedBytes)
                                }
                                Text(
                                    text = sizeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (fraction != null) "${(fraction * 100f).roundToInt()}%" else "...",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Text(
                                text = if (isHindi) {
                                    "कृपया ऐप खुला रखें — डाउनलोड पूरा होते ही इंस्टॉल पॉपअप अपने आप खुलेगा।"
                                } else {
                                    "Keep Bhindla open — the Android update prompt will appear automatically."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is ApkDownloadState.NeedsInstallPermission -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isHindi) {
                                    "अपडेट डाउनलोड हो चुका है! बस एक बार 'Allow from this source' ऑन करें — वापस आते ही Bhindla अपने आप अपडेट इंस्टॉल शुरू कर देगा।"
                                } else {
                                    "Update downloaded! Turn on 'Allow from this source' once — returning to Bhindla will launch the installer automatically."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    is ApkDownloadState.ReadyToInstall -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isHindi) {
                                    "अपडेट तैयार है। सिस्टम पॉपअप में 'Update' दबाएँ — इंस्टॉल होते ही नया Bhindla खुल जाएगा।"
                                } else {
                                    "Update package is ready. Tap 'Update' on the Android prompt to finish updating immediately."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    is ApkDownloadState.SignatureConflict -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isHindi) {
                                        "फ़ोन में पहले से इंस्टॉल पुराना वर्ज़न अलग साइनिंग की से बना था, इसलिए Android सीधे ओवरराइट नहीं करने देता।"
                                    } else {
                                        "The currently installed build was signed with a different signing key than this release, so Android blocks overwriting it directly."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = if (isHindi) {
                                        "आपका सारा क्लाउड डेटा Google अकाउंट में सुरक्षित है। बस एक बार पुराना ऐप अनइंस्टॉल करके नया APK इंस्टॉल करें — इसके बाद हर अपडेट सीधे ऐप के अंदर से होगा।"
                                    } else {
                                        "Your cloud data is safely backed up in your Google account. Uninstall the old build once and install this consistently signed release—all future in-app updates will install directly."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "Installed: ${state.installedFingerprint}\nUpdate: ${state.downloadedFingerprint}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    is ApkDownloadState.Failed -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (val state = downloadState) {
                ApkDownloadState.Idle -> {
                    Button(
                        onClick = { startInAppDownload() },
                        modifier = Modifier.testTag("app_update_download_btn")
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (isHindi) "अभी अपडेट करें" else "Update Now")
                    }
                }

                is ApkDownloadState.Downloading -> {
                    TextButton(
                        onClick = {
                            activeDownloadJob?.cancel()
                            downloadState = ApkDownloadState.Idle
                        },
                        modifier = Modifier.testTag("app_update_cancel_download_btn")
                    ) {
                        Text(if (isHindi) "रद्द करें" else "Cancel")
                    }
                }

                is ApkDownloadState.NeedsInstallPermission -> {
                    Button(
                        onClick = {
                            val settingsIntent = AppUpdateChecker.createUnknownAppSourcesSettingsIntent(context)
                            unknownSourcesLauncher.launch(settingsIntent)
                        },
                        modifier = Modifier.testTag("app_update_allow_install_btn")
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (isHindi) "अनुमति दें और अपडेट करें" else "Allow & Update")
                    }
                }

                is ApkDownloadState.ReadyToInstall -> {
                    Button(
                        onClick = { triggerInstall(state.apkFile) },
                        modifier = Modifier.testTag("app_update_install_now_btn")
                    ) {
                        Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (isHindi) "इंस्टॉल करें" else "Install Now")
                    }
                }

                is ApkDownloadState.SignatureConflict -> {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(AppUpdateChecker.createAppDetailsSettingsIntent(context))
                            }
                        },
                        modifier = Modifier.testTag("app_update_open_app_info_btn")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (isHindi) "App Info खोलें" else "Open App Info")
                    }
                }

                is ApkDownloadState.Failed -> {
                    Button(
                        onClick = { startInAppDownload() },
                        modifier = Modifier.testTag("app_update_retry_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (isHindi) "फिर कोशिश करें" else "Retry Update")
                    }
                }
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("app_update_later_btn")
                ) {
                    Text(if (isHindi) "बाद में" else "Later")
                }
            }
        }
    )
}
