package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import android.util.Patterns
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.i18n.LocalAppStrings
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

enum class AuthMode { LOGIN, REGISTER }

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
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
            Log.w("Auth", "Google Sign-In cancelled: ${e.message}", e)
            onAuthCancelled()
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credential available: ${e.message}", e)
            onAuthError("No Google account found on this device. Add a Google account in Settings or sign in with Email & Password.")
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

fun performSecureSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

private fun isEmailPasswordProviderDisabled(e: Exception): Boolean {
    if (e is FirebaseAuthException) {
        val code = e.errorCode
        val msg = e.message.orEmpty()
        if (code == "ERROR_OPERATION_NOT_ALLOWED" ||
            msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
            msg.contains("operation is not allowed", ignoreCase = true) ||
            msg.contains("sign-in provider is disabled", ignoreCase = true)
        ) {
            return true
        }
    }
    val rawMsg = e.message.orEmpty()
    return rawMsg.contains("operation is not allowed", ignoreCase = true) ||
        rawMsg.contains("sign-in provider is disabled", ignoreCase = true)
}

private fun mapFirebaseAuthError(e: Exception): String {
    if (e is FirebaseNetworkException) {
        return "Network error. Please check your internet connection and try again."
    }
    if (e is FirebaseAuthWeakPasswordException) {
        return "Password is too weak. Please use at least 6 characters."
    }
    if (e is FirebaseAuthUserCollisionException) {
        return "An account with this email already exists. Please log in instead."
    }
    if (e is FirebaseAuthInvalidUserException) {
        return "No account found with this email address. Please register first."
    }
    if (e is FirebaseAuthInvalidCredentialsException) {
        return "Invalid email or password. Please check your details or use Forgot Password."
    }
    if (isEmailPasswordProviderDisabled(e)) {
        return "Email & Password login is currently disabled in Firebase Console. Enable Authentication → Sign-in method → Email/Password in project gen-lang-client-0573655508."
    }
    if (e is FirebaseAuthException && e.errorCode == "ERROR_TOO_MANY_REQUESTS") {
        return "Too many attempts. Please wait a few moments and try again."
    }
    return e.localizedMessage ?: "Authentication failed. Please try again."
}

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
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authMode by remember { mutableStateOf(AuthMode.LOGIN) }

    // Login state
    var loginEmail by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var loginPasswordVisible by remember { mutableStateOf(false) }

    // Register state
    var registerName by remember { mutableStateOf("") }
    var registerEmail by remember { mutableStateOf("") }
    var registerPassword by remember { mutableStateOf("") }
    var registerConfirmPassword by remember { mutableStateOf("") }
    var registerPasswordVisible by remember { mutableStateOf(false) }
    var registerConfirmVisible by remember { mutableStateOf(false) }

    // Feedback state
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var showEmailProviderSetupCard by remember { mutableStateOf(false) }

    // Forgot password dialog state
    var showForgotDialog by remember { mutableStateOf(false) }
    var resetEmailInput by remember { mutableStateOf("") }

    BackHandler(enabled = authMode == AuthMode.REGISTER) {
        errorMessage = null
        infoMessage = null
        authMode = AuthMode.LOGIN
    }

    fun submitLogin() {
        val email = loginEmail.trim()
        val password = loginPassword
        errorMessage = null
        infoMessage = null
        showEmailProviderSetupCard = false

        if (email.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            errorMessage = "Please enter a valid Gmail or email address."
            return
        }
        if (password.isBlank()) {
            errorMessage = "Please enter your password."
            return
        }

        isLoading = true
        scope.launch {
            try {
                val result = Firebase.auth.signInWithEmailAndPassword(email, password).await()
                loginPassword = ""
                if (result.user != null) {
                    isLoading = false
                    onAuthSuccess()
                } else {
                    isLoading = false
                    errorMessage = "Unable to sign in. Please try again."
                }
            } catch (e: Exception) {
                Log.w("Auth", "Email login failed: ${e.message}")
                isLoading = false
                if (isEmailPasswordProviderDisabled(e)) {
                    showEmailProviderSetupCard = true
                    errorMessage = null
                } else {
                    errorMessage = mapFirebaseAuthError(e)
                }
            }
        }
    }

    fun submitRegistration() {
        val fullName = registerName.trim()
        val email = registerEmail.trim()
        val password = registerPassword
        val confirm = registerConfirmPassword
        errorMessage = null
        infoMessage = null
        showEmailProviderSetupCard = false

        if (fullName.length < 2) {
            errorMessage = "Please enter your full name (at least 2 characters)."
            return
        }
        if (email.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            errorMessage = "Please enter a valid Gmail or email address."
            return
        }
        if (password.length < 6) {
            errorMessage = "Password must be at least 6 characters long."
            return
        }
        if (password != confirm) {
            errorMessage = "Passwords do not match. Please re-enter carefully."
            return
        }

        isLoading = true
        onRegistrationInProgressChanged(true)
        scope.launch {
            try {
                val result = Firebase.auth.createUserWithEmailAndPassword(email, password).await()
                val user = result.user
                // Clear passwords from memory immediately
                registerPassword = ""
                registerConfirmPassword = ""
                if (user != null) {
                    val profileUpdates = userProfileChangeRequest {
                        displayName = fullName.take(80)
                    }
                    try {
                        user.updateProfile(profileUpdates).await()
                    } catch (e: Exception) {
                        Log.w("Auth", "Could not update displayName during sign-up: ${e.message}")
                    }
                    isLoading = false
                    onRegistrationInProgressChanged(false)
                    onAuthSuccess()
                } else {
                    isLoading = false
                    onRegistrationInProgressChanged(false)
                    errorMessage = "Registration succeeded but user session was unavailable."
                }
            } catch (e: Exception) {
                Log.w("Auth", "Email registration failed: ${e.message}")
                isLoading = false
                onRegistrationInProgressChanged(false)
                registerPassword = ""
                registerConfirmPassword = ""
                val isEmailInUse = e is FirebaseAuthUserCollisionException ||
                    (e is FirebaseAuthException && e.errorCode == "ERROR_EMAIL_ALREADY_IN_USE") ||
                    e.message.orEmpty().contains("already in use", ignoreCase = true)
                if (isEmailPasswordProviderDisabled(e)) {
                    showEmailProviderSetupCard = true
                    errorMessage = null
                } else if (isEmailInUse) {
                    loginEmail = email
                    resetEmailInput = email
                    authMode = AuthMode.LOGIN
                    errorMessage = null
                    infoMessage = "An account already exists for $email. Enter your password to log in, or tap Forgot Password to set or reset it."
                } else {
                    errorMessage = mapFirebaseAuthError(e)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Official Bhindla Branding Header Card with Language Switcher
            Card(
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF6D28D9),
                                    Color(0xFF8B5CF6),
                                    Color(0xFFEC4899)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Surface(
                        onClick = onLanguageToggle,
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.22f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("auth_language_toggle")
                    ) {
                        Text(
                            text = if (language == "hi") "English" else "हिंदी",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, end = 64.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_bhindla_logo),
                            contentDescription = "भिंडला (Bhindla) Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = strings.signInTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }

            // Status / Feedback banners
            if (showEmailProviderSetupCard) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3CD)),
                    border = BorderStroke(1.dp, Color(0xFFE5921A))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Setup required",
                                tint = Color(0xFFB45309)
                            )
                            Text(
                                text = "Enable Email/Password in Firebase Console",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF78350F)
                            )
                        }
                        Text(
                            text = "Firebase rejected Email/Password sign-in because this provider is still turned off for project gen-lang-client-0573655508:\n" +
                                "1. Open Firebase Console → gen-lang-client-0573655508\n" +
                                "2. Go to Authentication → Sign-in method → Add new provider\n" +
                                "3. Enable Email/Password and click Save",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF78350F)
                        )
                        Button(
                            onClick = {
                                showEmailProviderSetupCard = false
                                errorMessage = null
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isLoading = false
                                    }
                                )
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_fallback_google_button")
                        ) {
                            Text("Continue with Google Right Now")
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .testTag("auth_error_banner")
                    )
                }
            }

            if (!infoMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = infoMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .testTag("auth_info_banner")
                    )
                }
            }

            when (authMode) {
                AuthMode.LOGIN -> {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = strings.loginTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            OutlinedTextField(
                                value = loginEmail,
                                onValueChange = { loginEmail = it },
                                label = { Text(strings.emailLabel) },
                                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_email_input")
                            )

                            OutlinedTextField(
                                value = loginPassword,
                                onValueChange = { loginPassword = it },
                                label = { Text(strings.passwordLabel) },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { loginPasswordVisible = !loginPasswordVisible },
                                        modifier = Modifier.testTag("login_password_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (loginPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (loginPasswordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (loginPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { if (!isLoading) submitLogin() }),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_password_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        resetEmailInput = loginEmail.trim()
                                        showForgotDialog = true
                                    },
                                    modifier = Modifier.testTag("forgot_password_button")
                                ) {
                                    Text(strings.forgotPassword)
                                }
                            }

                            Button(
                                onClick = { submitLogin() },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("login_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = strings.loginButton,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    authMode = AuthMode.REGISTER
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("go_to_register_button")
                            ) {
                                Text(
                                    text = strings.createNewAccount,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Compact Two-Phone Sync Mode Selector
                    TwoPhoneModeCard(
                        selectedConnectionMode = selectedConnectionMode,
                        onConnectionModeChanged = onConnectionModeChanged
                    )

                    // Optional non-forced Google Sign-In link
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = "OR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    TextButton(
                        onClick = {
                            errorMessage = null
                            infoMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_sign_in_button")
                    ) {
                        Text(
                            text = strings.signInWithGoogleOptional,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                AuthMode.REGISTER -> {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        errorMessage = null
                                        infoMessage = null
                                        authMode = AuthMode.LOGIN
                                    },
                                    modifier = Modifier.testTag("register_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to Login"
                                    )
                                }
                                Text(
                                    text = strings.registerTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedTextField(
                                value = registerName,
                                onValueChange = { registerName = it.take(80) },
                                label = { Text(strings.fullNameLabel) },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_name_input")
                            )

                            OutlinedTextField(
                                value = registerEmail,
                                onValueChange = { registerEmail = it },
                                label = { Text(strings.emailLabel) },
                                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_email_input")
                            )

                            OutlinedTextField(
                                value = registerPassword,
                                onValueChange = { registerPassword = it },
                                label = { Text(strings.createPasswordLabel) },
                                supportingText = { Text("Minimum 6 characters") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { registerPasswordVisible = !registerPasswordVisible },
                                        modifier = Modifier.testTag("register_password_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (registerPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (registerPasswordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (registerPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_password_input")
                            )

                            OutlinedTextField(
                                value = registerConfirmPassword,
                                onValueChange = { registerConfirmPassword = it },
                                label = { Text(strings.confirmPasswordLabel) },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { registerConfirmVisible = !registerConfirmVisible },
                                        modifier = Modifier.testTag("register_confirm_password_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (registerConfirmVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (registerConfirmVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (registerConfirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { if (!isLoading) submitRegistration() }),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_confirm_password_input")
                            )

                            Button(
                                onClick = { submitRegistration() },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("register_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = strings.registerButton,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            TextButton(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    authMode = AuthMode.LOGIN
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("go_to_login_button")
                            ) {
                                Text(strings.alreadyHaveAccount)
                            }
                        }
                    }
                }
            }

            // Security footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Passwords are secured by Firebase Auth • Never stored in Firestore",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showForgotDialog) {
        var resetError by remember { mutableStateOf<String?>(null) }
        var isSendingReset by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isSendingReset) showForgotDialog = false },
            title = { Text(strings.resetPasswordTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.resetPasswordDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = resetEmailInput,
                        onValueChange = { resetEmailInput = it },
                        label = { Text(strings.emailLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_password_email_input")
                    )
                    if (!resetError.isNullOrBlank()) {
                        Text(
                            text = resetError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSendingReset,
                    onClick = {
                        val target = resetEmailInput.trim()
                        if (target.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(target).matches()) {
                            resetError = "Please enter a valid email address."
                            return@Button
                        }
                        resetError = null
                        isSendingReset = true
                        scope.launch {
                            try {
                                Firebase.auth.sendPasswordResetEmail(target).await()
                                isSendingReset = false
                                showForgotDialog = false
                                errorMessage = null
                                infoMessage = "Password reset email sent to $target. Check your inbox."
                            } catch (e: Exception) {
                                isSendingReset = false
                                resetError = mapFirebaseAuthError(e)
                            }
                        }
                    },
                    modifier = Modifier.testTag("send_reset_email_button")
                ) {
                    Text(if (isSendingReset) "Sending..." else strings.sendResetLinkButton)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSendingReset,
                    onClick = { showForgotDialog = false }
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun TwoPhoneModeCard(
    selectedConnectionMode: String,
    onConnectionModeChanged: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Two-Phone Sync Mode",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedConnectionMode == "separate",
                    onClick = { onConnectionModeChanged("separate") },
                    label = { Text("Separate Accounts") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (selectedConnectionMode == "separate") Icons.Default.CheckCircle else Icons.Default.Group,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("auth_option_separate")
                )
                FilterChip(
                    selected = selectedConnectionMode == "same_account",
                    onClick = { onConnectionModeChanged("same_account") },
                    label = { Text("Same Account") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (selectedConnectionMode == "same_account") Icons.Default.CheckCircle else Icons.Default.Devices,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("auth_option_same_account")
                )
            }
            Text(
                text = if (selectedConnectionMode == "same_account") strings.optionBDesc else strings.optionADesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (selectedConnectionMode == "same_account") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFF3CD),
                    border = BorderStroke(1.dp, Color(0xFFE5921A))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Warning",
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.sameAccountWarning,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF78350F)
                        )
                    }
                }
            }
        }
    }
}
