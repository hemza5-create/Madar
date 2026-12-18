package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.model.GlobalLanguage
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

enum class AuthActionMode {
    SIGN_IN,
    CREATE_ACCOUNT
}

enum class AuthErrorKind {
    VALIDATION,
    NO_CREDENTIAL,
    NETWORK,
    FIREBASE_AUTH,
    PROVIDER_DISABLED,
    CONFIGURATION,
    UNKNOWN
}

sealed interface AuthFlowUiState {
    data object Idle : AuthFlowUiState
    data object CheckingSilentSession : AuthFlowUiState
    data class Authenticating(val mode: AuthActionMode) : AuthFlowUiState
    data class Success(
        val uid: String,
        val displayName: String,
        val email: String,
        val isNewUser: Boolean,
        val mode: AuthActionMode
    ) : AuthFlowUiState

    data class Error(
        val kind: AuthErrorKind,
        val message: String,
        val mode: AuthActionMode,
        val canAddDeviceAccount: Boolean = false
    ) : AuthFlowUiState
}

internal tailrec fun Context?.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

object FirebaseAuthCoordinator {
    private const val TAG = "FirebaseAuthFlow"
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateSignUpInputs(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String,
        language: GlobalLanguage
    ): AuthFlowUiState.Error? {
        val strings = SignUpStrings.of(language)
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim()
        val message = when {
            trimmedName.length < 2 -> strings.emptyNameError
            trimmedEmail.isEmpty() || !EMAIL_REGEX.matches(trimmedEmail) -> strings.invalidEmailError
            password.length < 6 -> strings.shortPasswordError
            password != confirmPassword -> strings.passwordMismatchError
            else -> null
        } ?: return null

        return AuthFlowUiState.Error(
            kind = AuthErrorKind.VALIDATION,
            message = message,
            mode = AuthActionMode.CREATE_ACCOUNT
        )
    }

    suspend fun createAccountWithEmailAndPassword(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String,
        language: GlobalLanguage,
        auth: FirebaseAuth = Firebase.auth,
        sessionTokenManager: SessionTokenManager? = null
    ): AuthFlowUiState {
        validateSignUpInputs(
            fullName = fullName,
            email = email,
            password = password,
            confirmPassword = confirmPassword,
            language = language
        )?.let { return it }

        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim()

        return try {
            val result = auth.createUserWithEmailAndPassword(trimmedEmail, password).await()
            val user = result.user ?: auth.currentUser
            if (user != null) {
                // AuthStateListener fires immediately after account creation and may pop SignUpScreen.
                // Run profile update and local session storage in NonCancellable so they finish reliably.
                withContext(NonCancellable) {
                    runCatching {
                        val profile = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                            .setDisplayName(trimmedName)
                            .build()
                        user.updateProfile(profile).await()
                    }.onFailure { err ->
                        Log.w(TAG, "Profile display name update warning: ${err.message}")
                    }
                    runCatching {
                        sessionTokenManager?.persistFirebaseUser(user)
                    }.onFailure { err ->
                        Log.w(TAG, "Local token persistence warning: ${err.message}")
                    }
                }
            }
            AuthFlowUiState.Success(
                uid = user?.uid.orEmpty(),
                displayName = trimmedName.ifBlank { user?.displayName.orEmpty() },
                email = user?.email ?: trimmedEmail,
                isNewUser = true,
                mode = AuthActionMode.CREATE_ACCOUNT
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Firebase email sign-up failed", t)
            classifyAuthError(
                exception = t,
                mode = AuthActionMode.CREATE_ACCOUNT,
                language = language
            )
        }
    }

    suspend fun attemptSilentSignIn(
        context: Context,
        credentialManager: CredentialManager?,
        auth: FirebaseAuth = Firebase.auth,
        sessionTokenManager: SessionTokenManager? = runCatching {
            SessionTokenManager(context.applicationContext)
        }.getOrNull()
    ): AuthFlowUiState {
        if (AppWipeSessionCleaner.shouldSuppressSilentSignIn()) {
            return AuthFlowUiState.Idle
        }

        val sentinelId = runCatching {
            AppWipeSessionCleaner.getOrCreateInstallSentinel(context.applicationContext)
        }.getOrDefault("")

        val existingUser = runCatching { auth.currentUser }.getOrNull()
        if (existingUser != null) {
            withContext(NonCancellable) {
                runCatching { sessionTokenManager?.persistFirebaseUser(existingUser, sentinelId) }
            }
            return AuthFlowUiState.Success(
                uid = existingUser.uid,
                displayName = existingUser.displayName.orEmpty(),
                email = existingUser.email.orEmpty(),
                isNewUser = false,
                mode = AuthActionMode.SIGN_IN
            )
        }

        if (credentialManager == null) return AuthFlowUiState.Idle
        val activity = context.findHostActivity()
            ?.takeIf { !it.isFinishing && !it.isDestroyed }
            ?: return AuthFlowUiState.Idle
        val clientId = runCatching { context.getString(R.string.default_web_client_id) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return AuthFlowUiState.Idle

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val response = credentialManager.getCredential(activity, request)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                completeFirebaseSignIn(
                    credential = GoogleAuthProvider.getCredential(idToken, null),
                    mode = AuthActionMode.SIGN_IN,
                    auth = auth,
                    sessionTokenManager = sessionTokenManager,
                    installSentinelId = sentinelId
                )
            } else {
                AuthFlowUiState.Idle
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.d(TAG, "Silent sign-in skipped: ${t.message}")
            AuthFlowUiState.Idle
        }
    }

    suspend fun authenticateWithGoogle(
        context: Context,
        credentialManager: CredentialManager?,
        mode: AuthActionMode,
        language: GlobalLanguage,
        auth: FirebaseAuth = Firebase.auth,
        sessionTokenManager: SessionTokenManager? = runCatching {
            SessionTokenManager(context.applicationContext)
        }.getOrNull()
    ): AuthFlowUiState {
        if (credentialManager == null) {
            return AuthFlowUiState.Error(
                kind = AuthErrorKind.CONFIGURATION,
                message = mapLocalizedErrorMessage(
                    kind = AuthErrorKind.CONFIGURATION,
                    rawMessage = "CredentialManager unavailable",
                    language = language
                ),
                mode = mode
            )
        }

        val activity = context.findHostActivity()
            ?.takeIf { !it.isFinishing && !it.isDestroyed }
            ?: return AuthFlowUiState.Error(
                kind = AuthErrorKind.CONFIGURATION,
                message = mapLocalizedErrorMessage(
                    kind = AuthErrorKind.CONFIGURATION,
                    rawMessage = "Activity context unavailable",
                    language = language
                ),
                mode = mode
            )

        val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
        if (clientId.isNullOrBlank()) {
            return AuthFlowUiState.Error(
                kind = AuthErrorKind.CONFIGURATION,
                message = mapLocalizedErrorMessage(
                    kind = AuthErrorKind.CONFIGURATION,
                    rawMessage = "default_web_client_id missing",
                    language = language
                ),
                mode = mode
            )
        }

        if (mode == AuthActionMode.CREATE_ACCOUNT) {
            runCatching {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            }
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val sentinelId = runCatching {
                    AppWipeSessionCleaner.getOrCreateInstallSentinel(context.applicationContext)
                }.getOrDefault("")
                completeFirebaseSignIn(
                    credential = GoogleAuthProvider.getCredential(idToken, null),
                    mode = mode,
                    auth = auth,
                    sessionTokenManager = sessionTokenManager,
                    installSentinelId = sentinelId
                )
            } else {
                AuthFlowUiState.Error(
                    kind = AuthErrorKind.CONFIGURATION,
                    message = mapLocalizedErrorMessage(
                        kind = AuthErrorKind.CONFIGURATION,
                        rawMessage = "Unexpected credential type",
                        language = language
                    ),
                    mode = mode
                )
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Auth flow cancelled by user or dismissed (${mode.name}): ${e.message}", e)
            AuthFlowUiState.Idle
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Firebase Authentication failed (${mode.name})", t)
            classifyAuthError(exception = t, mode = mode, language = language)
        }
    }

    suspend fun completeFirebaseSignIn(
        credential: AuthCredential,
        mode: AuthActionMode,
        auth: FirebaseAuth = Firebase.auth,
        sessionTokenManager: SessionTokenManager? = null,
        installSentinelId: String = ""
    ): AuthFlowUiState.Success {
        val result: AuthResult = auth.signInWithCredential(credential).await()
        val user = result.user ?: auth.currentUser
        AppWipeSessionCleaner.clearSilentSignInSuppression()
        if (user != null) {
            withContext(NonCancellable) {
                runCatching { sessionTokenManager?.persistFirebaseUser(user, installSentinelId) }
                    .onFailure { err -> Log.w(TAG, "Local token persistence warning: ${err.message}") }
            }
        }
        val uid = user?.uid.orEmpty()
        val name = user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@").orEmpty()
        val email = user?.email.orEmpty()
        val isNew = result.additionalUserInfo?.isNewUser == true
        return AuthFlowUiState.Success(
            uid = uid,
            displayName = name,
            email = email,
            isNewUser = isNew,
            mode = mode
        )
    }

    suspend fun signOutAndClearSession(
        credentialManager: CredentialManager?,
        sessionTokenManager: SessionTokenManager,
        auth: FirebaseAuth = Firebase.auth
    ) {
        withContext(NonCancellable) {
            runCatching { sessionTokenManager.clearSession() }
            runCatching { credentialManager?.clearCredentialState(ClearCredentialStateRequest()) }
                .onFailure { e -> Log.w(TAG, "Failed to clear credential state: ${e.message}") }
            runCatching { auth.signOut() }
                .onFailure { e -> Log.w(TAG, "Firebase signOut warning: ${e.message}") }
        }
    }

    fun classifyAuthError(
        exception: Throwable,
        mode: AuthActionMode,
        language: GlobalLanguage
    ): AuthFlowUiState.Error {
        val firebaseErrorCode = (exception as? FirebaseAuthException)?.errorCode
        val kind = when {
            exception is NoCredentialException -> AuthErrorKind.NO_CREDENTIAL
            exception is GetCredentialProviderConfigurationException -> AuthErrorKind.CONFIGURATION
            exception is GetCredentialUnsupportedException -> AuthErrorKind.CONFIGURATION
            exception is FirebaseNetworkException -> AuthErrorKind.NETWORK
            firebaseErrorCode == "ERROR_OPERATION_NOT_ALLOWED" -> AuthErrorKind.PROVIDER_DISABLED
            exception is FirebaseAuthException -> AuthErrorKind.FIREBASE_AUTH
            exception is GetCredentialException -> {
                val msg = exception.message.orEmpty().lowercase()
                when {
                    "no credentials" in msg || "no matching credential" in msg || "no account" in msg ->
                        AuthErrorKind.NO_CREDENTIAL
                    "provider" in msg || "developer console" in msg || "not configured" in msg ->
                        AuthErrorKind.CONFIGURATION
                    "network" in msg || "timeout" in msg ->
                        AuthErrorKind.NETWORK
                    else -> AuthErrorKind.UNKNOWN
                }
            }
            else -> {
                val msg = exception.message.orEmpty().lowercase()
                when {
                    "operation_not_allowed" in msg || "sign-in provider is disabled" in msg ->
                        AuthErrorKind.PROVIDER_DISABLED
                    "network" in msg || "timeout" in msg || "unable to resolve host" in msg ->
                        AuthErrorKind.NETWORK
                    "credential" in msg || "no account" in msg ->
                        AuthErrorKind.NO_CREDENTIAL
                    "play services" in msg || "provider" in msg ->
                        AuthErrorKind.CONFIGURATION
                    else -> AuthErrorKind.UNKNOWN
                }
            }
        }
        val detail = firebaseErrorCode ?: exception.localizedMessage
        return AuthFlowUiState.Error(
            kind = kind,
            message = mapLocalizedErrorMessage(kind = kind, rawMessage = detail, language = language),
            mode = mode,
            canAddDeviceAccount = kind == AuthErrorKind.NO_CREDENTIAL
        )
    }

    fun mapLocalizedErrorMessage(
        kind: AuthErrorKind,
        rawMessage: String?,
        language: GlobalLanguage
    ): String {
        val isRtl = language.isRtl
        return when (kind) {
            AuthErrorKind.VALIDATION -> rawMessage?.takeIf { it.isNotBlank() }
                ?: SignUpStrings.of(language).invalidEmailError
            AuthErrorKind.PROVIDER_DISABLED -> SignUpStrings.of(language).providerDisabledHint
            AuthErrorKind.NO_CREDENTIAL -> if (isRtl) {
                "لا يوجد حساب Google متاح على هذا الجهاز حالياً. أضف حساباً أو أعد المحاولة أو اضغط تخطي."
            } else {
                "No Google account is currently available on this device. Add an account, retry, or tap Skip."
            }
            AuthErrorKind.NETWORK -> if (isRtl) {
                "تعذر الاتصال بخدمة مصادقة فايربيس. تحقق من اتصالك بالإنترنت ثم أعد المحاولة."
            } else {
                "Cannot reach Firebase Authentication. Check your internet connection and retry."
            }
            AuthErrorKind.CONFIGURATION -> if (isRtl) {
                "تعذر تهيئة موفّر تسجيل الدخول عبر Google على هذا الجهاز. تأكد من تحديث خدمات Google Play أو استخدم التخطي."
            } else {
                "Google Sign-In provider is unavailable on this device. Ensure Google Play Services is enabled or use Skip."
            }
            AuthErrorKind.FIREBASE_AUTH -> {
                when (rawMessage) {
                    "ERROR_EMAIL_ALREADY_IN_USE" -> if (isRtl) {
                        "هذا البريد الإلكتروني مسجل مسبقاً. يرجى تسجيل الدخول بدلاً من ذلك."
                    } else {
                        "This email address is already registered. Please sign in instead."
                    }
                    "ERROR_WEAK_PASSWORD" -> SignUpStrings.of(language).shortPasswordError
                    "ERROR_INVALID_EMAIL" -> SignUpStrings.of(language).invalidEmailError
                    "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" -> if (isRtl) {
                        "بيانات الاعتماد غير صحيحة أو الحساب غير موجود."
                    } else {
                        "Invalid credentials or account not found."
                    }
                    "ERROR_USER_DISABLED" -> if (isRtl) {
                        "تم تعطيل هذا الحساب من قِبل الإدارة."
                    } else {
                        "This account has been disabled."
                    }
                    "ERROR_TOO_MANY_REQUESTS" -> if (isRtl) {
                        "تم تجاوز عدد المحاولات المسموح بها مؤقتاً. انتظر قليلاً ثم أعد المحاولة."
                    } else {
                        "Too many attempts. Please wait a moment and try again."
                    }
                    else -> {
                        val codeSuffix = rawMessage?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                        if (isRtl) {
                            "تعذر إتمام المصادقة في فايربيس$codeSuffix. يرجى المحاولة مرة أخرى."
                        } else {
                            "Firebase authentication error$codeSuffix. Please try again."
                        }
                    }
                }
            }
            AuthErrorKind.UNKNOWN -> {
                val reason = rawMessage?.takeIf { it.isNotBlank() }
                if (isRtl) {
                    reason?.let { "تعذر إتمام العملية: $it" }
                        ?: "حدث خطأ غير متوقع أثناء المصادقة. يرجى إعادة المحاولة."
                } else {
                    reason ?: "Unexpected authentication error occurred. Please retry."
                }
            }
        }
    }

    fun openAddGoogleAccountSettings(context: Context): Boolean {
        val addAccountIntent = Intent(Settings.ACTION_ADD_ACCOUNT).apply {
            putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val startedPrimary = runCatching {
            if (addAccountIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(addAccountIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (startedPrimary) return true

        val fallbackIntent = Intent(Settings.ACTION_SYNC_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(fallbackIntent)
            true
        }.getOrDefault(false)
    }
}
