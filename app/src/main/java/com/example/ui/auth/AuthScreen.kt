package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import android.util.Patterns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.i18n.LocalAppStrings
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private enum class AuthFormMode {
    LOGIN,
    REGISTER,
    RESET_PASSWORD
}

/**
 * Silent auto sign-in on startup using previously authorized Google account.
 * Uses a single GetGoogleIdOption per GetCredentialRequest (API 36 bottom-sheet safety).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (runCatching { Firebase.auth.currentUser }.getOrNull() != null) {
        onAuthSuccess()
        return
    }
    if (credentialManager == null) {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        ""
    }
    if (clientId.isBlank()) {
        onUnauthenticated()
        return
    }
    val request = runCatching {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
    }.getOrNull() ?: run {
        onUnauthenticated()
        return
    }
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In flow via Jetpack Credential Manager.
 * Uses a single GetSignInWithGoogleOption per GetCredentialRequest.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (credentialManager == null) {
        onAuthError("Google Sign-In is unavailable on this device. Please sign in with Gmail & Password.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        ""
    }
    if (clientId.isBlank()) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }
    val request = runCatching {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
    }.getOrElse {
        onAuthError("Unable to start Google Sign-In: ${it.localizedMessage ?: "invalid configuration"}")
        return
    }
    scope.launch {
        try {
            val activity = context as? Activity
                ?: throw IllegalStateException("Activity context required for Google Sign-In")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credential available on device: ${e.message}", e)
            onAuthError("No Gmail account found on this device. Please sign in with Email & Password or add a Google account in Settings.")
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

fun performSecureSignOut(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

private fun mapFriendlyAuthError(e: Exception, isHindi: Boolean): String {
    return when (e) {
        is FirebaseAuthWeakPasswordException -> {
            if (isHindi) "पासवर्ड कम से कम 6 अक्षर का होना चाहिए।"
            else "Password must be at least 6 characters long."
        }
        is FirebaseAuthUserCollisionException -> {
            if (isHindi) "यह Gmail पहले से रजिस्टर है। कृपया लॉग इन करें या पासवर्ड रीसेट करें।"
            else "This Gmail is already registered. Please log in or reset your password."
        }
        is FirebaseAuthInvalidUserException -> {
            if (isHindi) "इस Gmail का खाता नहीं मिला। कृपया 'नया खाता बनाएँ' पर टैप करें।"
            else "No account found for this Gmail. Please tap Create New Account."
        }
        is FirebaseAuthInvalidCredentialsException -> {
            if (isHindi) "पासवर्ड गलत है या यह Gmail पहले से Google Sign-In से जुड़ा है। नीचे 'Google से लॉगिन' दबाएँ या नया पासवर्ड सेट करने के लिए 'रीसेट लिंक भेजें' पर टैप करें।"
            else "Wrong password, or this Gmail is linked to Google Sign-In. Tap 'Google Login' below or 'Send Reset Link' to set a new password."
        }
        is FirebaseAuthException -> {
            if (e.errorCode == "ERROR_OPERATION_NOT_ALLOWED") {
                if (isHindi) "Email/Password लॉगिन Firebase में बंद है। कृपया नीचे Google से लॉगिन करें।"
                else "Email/Password sign-in is disabled in Firebase. Please continue with Google below."
            } else {
                e.localizedMessage ?: if (isHindi) "लॉगिन विफल रहा, फिर से कोशिश करें।" else "Authentication failed. Please try again."
            }
        }
        else -> {
            e.localizedMessage ?: if (isHindi) "कुछ गलत हो गया, कृपया फिर से कोशिश करें।" else "Something went wrong. Please try again."
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    selectedConnectionMode: String,
    onConnectionModeChanged: (String) -> Unit,
    language: String,
    onLanguageToggle: () -> Unit,
    onRegistrationInProgressChanged: (Boolean) -> Unit = {},
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val isHindi = language == "hi"

    var formMode by remember { mutableStateOf(AuthFormMode.LOGIN) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var showRecoveryActions by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRegistrationInProgressChanged(false)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { /* Keep simple login screen visible */ },
            scope = scope
        )
    }

    fun sendResetLinkNow(targetEmail: String) {
        val normalized = targetEmail.trim().lowercase()
        if (normalized.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(normalized).matches()) {
            errorMessage = if (isHindi) "कृपया सही Gmail / ईमेल पता डालें।" else "Please enter a valid Gmail / email address."
            return
        }
        errorMessage = null
        infoMessage = null
        showRecoveryActions = false
        isLoading = true
        scope.launch {
            try {
                Firebase.auth.sendPasswordResetEmail(normalized).await()
                isLoading = false
                infoMessage = if (isHindi) {
                    "$normalized पर पासवर्ड रीसेट लिंक भेज दिया गया है। Gmail इनबॉक्स (या Spam) में लिंक खोलकर नया पासवर्ड सेट करें।"
                } else {
                    "Password reset link sent to $normalized. Open the link in your Gmail inbox (or Spam) to set a new password."
                }
            } catch (e: Exception) {
                isLoading = false
                Log.w("Auth", "Reset password failed: ${e.message}")
                errorMessage = mapFriendlyAuthError(e, isHindi)
            }
        }
    }

    fun submitEmailAuth() {
        focusManager.clearFocus()
        errorMessage = null
        infoMessage = null
        showRecoveryActions = false

        val trimmedEmail = email.trim().lowercase()
        val rawPassword = password
        val trimmedName = fullName.trim()

        if (trimmedEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            errorMessage = if (isHindi) "कृपया सही Gmail / ईमेल पता डालें।" else "Please enter a valid Gmail / email address."
            return
        }

        when (formMode) {
            AuthFormMode.LOGIN -> {
                if (rawPassword.length < 6) {
                    errorMessage = if (isHindi) "कृपया कम से कम 6 अक्षर का पासवर्ड डालें।" else "Please enter your password (at least 6 characters)."
                    return
                }
                isLoading = true
                scope.launch {
                    try {
                        Firebase.auth.signInWithEmailAndPassword(trimmedEmail, rawPassword).await()
                        isLoading = false
                        onAuthSuccess()
                    } catch (e: Exception) {
                        isLoading = false
                        Log.w("Auth", "Email login failed: ${e.message}")
                        errorMessage = mapFriendlyAuthError(e, isHindi)
                        showRecoveryActions = e is FirebaseAuthInvalidCredentialsException
                    }
                }
            }

            AuthFormMode.REGISTER -> {
                if (trimmedName.isEmpty()) {
                    errorMessage = if (isHindi) "कृपया अपना नाम डालें।" else "Please enter your name."
                    return
                }
                if (rawPassword.length < 6) {
                    errorMessage = if (isHindi) "पासवर्ड कम से कम 6 अक्षर का होना चाहिए।" else "Password must be at least 6 characters."
                    return
                }
                if (rawPassword != confirmPassword) {
                    errorMessage = if (isHindi) "दोनों पासवर्ड मेल नहीं खा रहे हैं।" else "Passwords do not match."
                    return
                }
                isLoading = true
                onRegistrationInProgressChanged(true)
                scope.launch {
                    try {
                        val result = Firebase.auth.createUserWithEmailAndPassword(trimmedEmail, rawPassword).await()
                        val createdUser = result.user
                        if (createdUser != null) {
                            runCatching {
                                createdUser.updateProfile(
                                    userProfileChangeRequest { displayName = trimmedName }
                                ).await()
                                createdUser.reload().await()
                            }
                        }
                        isLoading = false
                        onRegistrationInProgressChanged(false)
                        onAuthSuccess()
                    } catch (e: Exception) {
                        isLoading = false
                        onRegistrationInProgressChanged(false)
                        Log.w("Auth", "Registration failed: ${e.message}")
                        errorMessage = mapFriendlyAuthError(e, isHindi)
                        showRecoveryActions = e is FirebaseAuthUserCollisionException
                    }
                }
            }

            AuthFormMode.RESET_PASSWORD -> {
                sendResetLinkNow(trimmedEmail)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Language Toggle Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilterChip(
                    selected = isHindi,
                    onClick = onLanguageToggle,
                    label = {
                        Text(
                            text = if (isHindi) "हिंदी / EN" else "EN / हिंदी",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("auth_language_toggle")
                )
            }

            // Compact Logo & Title
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_bhindla_logo),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Text(
                text = strings.signInTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            // Simple Gmail + Password Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = when (formMode) {
                            AuthFormMode.LOGIN -> strings.loginTitle
                            AuthFormMode.REGISTER -> strings.registerTitle
                            AuthFormMode.RESET_PASSWORD -> strings.resetPasswordTitle
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (formMode == AuthFormMode.RESET_PASSWORD) {
                        Text(
                            text = strings.resetPasswordDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Full Name (Register only)
                    if (formMode == AuthFormMode.REGISTER) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = {
                                fullName = it
                                errorMessage = null
                            },
                            label = { Text(strings.fullNameLabel) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_name_input")
                        )
                    }

                    // Gmail / Email Field
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMessage = null
                            infoMessage = null
                        },
                        label = { Text(strings.emailLabel) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = if (formMode == AuthFormMode.RESET_PASSWORD) ImeAction.Done else ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                            onDone = { submitEmailAuth() }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_email_input")
                    )

                    // Password Field (Login & Register)
                    if (formMode != AuthFormMode.RESET_PASSWORD) {
                        val visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        }

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorMessage = null
                            },
                            label = {
                                Text(
                                    if (formMode == AuthFormMode.REGISTER) strings.createPasswordLabel
                                    else strings.passwordLabel
                                )
                            },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showPassword = !showPassword },
                                    modifier = Modifier.testTag("auth_toggle_password_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (showPassword) "Hide password" else "Show password"
                                    )
                                }
                            },
                            visualTransformation = visualTransformation,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (formMode == AuthFormMode.REGISTER) ImeAction.Next else ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                onDone = { submitEmailAuth() }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_input")
                        )

                        // Confirm Password (Register only)
                        if (formMode == AuthFormMode.REGISTER) {
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    errorMessage = null
                                },
                                label = { Text(strings.confirmPasswordLabel) },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                visualTransformation = visualTransformation,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { submitEmailAuth() }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_confirm_password_input")
                            )
                        }
                    }

                    // Forgot Password Link (Login only)
                    if (formMode == AuthFormMode.LOGIN) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    formMode = AuthFormMode.RESET_PASSWORD
                                },
                                modifier = Modifier.testTag("auth_forgot_password_button")
                            ) {
                                Text(strings.forgotPassword)
                            }
                        }
                    }

                    // Error Banner with 1-tap Recovery Actions
                    AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_error_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (showRecoveryActions) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { sendResetLinkNow(email) },
                                            enabled = !isLoading,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("auth_quick_reset_button")
                                        ) {
                                            Text(
                                                text = if (isHindi) "रीसेट लिंक भेजें" else "Send Reset Link",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                        if (formMode == AuthFormMode.REGISTER) {
                                            Button(
                                                onClick = {
                                                    errorMessage = null
                                                    showRecoveryActions = false
                                                    formMode = AuthFormMode.LOGIN
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("auth_quick_switch_login_button")
                                            ) {
                                                Text(
                                                    text = if (isHindi) "लॉग इन करें" else "Go to Login",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            }
                                        } else {
                                            Button(
                                                onClick = {
                                                    errorMessage = null
                                                    infoMessage = null
                                                    showRecoveryActions = false
                                                    isGoogleLoading = true
                                                    onGoogleSignInClicked(
                                                        context = context,
                                                        credentialManager = credentialManager,
                                                        onAuthSuccess = {
                                                            isGoogleLoading = false
                                                            onAuthSuccess()
                                                        },
                                                        onAuthError = { msg ->
                                                            isGoogleLoading = false
                                                            errorMessage = msg
                                                        },
                                                        scope = scope,
                                                        onAuthCancelled = {
                                                            isGoogleLoading = false
                                                        }
                                                    )
                                                },
                                                enabled = !isLoading && !isGoogleLoading,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("auth_quick_google_login_button")
                                            ) {
                                                Text(
                                                    text = if (isHindi) "Google से लॉगिन" else "Google Login",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Info / Success Banner
                    AnimatedVisibility(visible = !infoMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_info_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = infoMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Primary Submit Button
                    Button(
                        onClick = { submitEmailAuth() },
                        enabled = !isLoading && !isGoogleLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("auth_submit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(if (isHindi) "कृपया प्रतीक्षा करें..." else "Please wait...")
                        } else {
                            Text(
                                text = when (formMode) {
                                    AuthFormMode.LOGIN -> strings.loginButton
                                    AuthFormMode.REGISTER -> strings.registerButton
                                    AuthFormMode.RESET_PASSWORD -> strings.sendResetLinkButton
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Switch between Login / Register / Back to Login
                    TextButton(
                        onClick = {
                            errorMessage = null
                            infoMessage = null
                            formMode = when (formMode) {
                                AuthFormMode.LOGIN -> AuthFormMode.REGISTER
                                AuthFormMode.REGISTER -> AuthFormMode.LOGIN
                                AuthFormMode.RESET_PASSWORD -> AuthFormMode.LOGIN
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_switch_mode_button")
                    ) {
                        Text(
                            text = when (formMode) {
                                AuthFormMode.LOGIN -> strings.createNewAccount
                                AuthFormMode.REGISTER -> strings.alreadyHaveAccount
                                AuthFormMode.RESET_PASSWORD -> strings.alreadyHaveAccount
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Divider + Direct Google Sign-In Option
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = if (isHindi) "या" else "OR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    OutlinedButton(
                        onClick = {
                            errorMessage = null
                            infoMessage = null
                            isGoogleLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isGoogleLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isGoogleLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isGoogleLoading = false
                                }
                            )
                        },
                        enabled = !isLoading && !isGoogleLoading,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isGoogleLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isHindi) "Google से जुड़ रहा है..." else "Connecting Google...")
                        } else {
                            Text(
                                text = strings.signInWithGoogleOptional,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Compact Two-Phone Sync Mode Selector
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isHindi) "दो फ़ोन सिंक मोड" else "Two-Phone Sync Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    val isSameAccount = selectedConnectionMode == "same_account"
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !isSameAccount,
                            onClick = { onConnectionModeChanged("separate") },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("auth_mode_separate")
                        ) {
                            Text(
                                text = if (isHindi) "अलग खाता" else "Separate",
                                maxLines = 1,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        SegmentedButton(
                            selected = isSameAccount,
                            onClick = { onConnectionModeChanged("same_account") },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Devices,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("auth_mode_same")
                        ) {
                            Text(
                                text = if (isHindi) "एक ही खाता" else "Same Account",
                                maxLines = 1,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
