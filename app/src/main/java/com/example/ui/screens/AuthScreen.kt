package com.example.ui.screens

import android.content.Context
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.AuthActionMode
import com.example.auth.AuthFlowUiState
import com.example.auth.FirebaseAuthCoordinator
import com.example.model.AppStrings
import com.example.model.GlobalLanguage
import com.example.ui.components.MadarWordmarkLogo
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    scope.launch {
        when (FirebaseAuthCoordinator.attemptSilentSignIn(context, credentialManager)) {
            is AuthFlowUiState.Success -> onAuthSuccess()
            else -> onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    mode: AuthActionMode = AuthActionMode.SIGN_IN,
    language: GlobalLanguage = GlobalLanguage.ENGLISH
) {
    scope.launch {
        when (val result = FirebaseAuthCoordinator.authenticateWithGoogle(
            context = context,
            credentialManager = credentialManager,
            mode = mode,
            language = language
        )) {
            is AuthFlowUiState.Success -> onAuthSuccess()
            is AuthFlowUiState.Error -> onAuthError(result.message)
            AuthFlowUiState.Idle -> onAuthCancelled()
            else -> onAuthCancelled()
        }
    }
}

fun signOutFromMadar(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    sessionTokenManager: com.example.auth.SessionTokenManager? = null,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                sessionTokenManager?.clearSession()
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear saved session token: ${e.message}")
            }
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    language: GlobalLanguage,
    isDark: Boolean,
    justSignedOut: Boolean = false,
    justDeletedAccount: Boolean = false,
    skipSilentSignIn: Boolean = false,
    onConsumeSignedOutNotice: () -> Unit = {},
    onCycleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onAuthSuccess: (AuthFlowUiState.Success?) -> Unit,
    onOpenCreateAccount: () -> Unit,
    onSkipToHome: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val sessionTokenManager = remember(context) {
        runCatching { com.example.auth.SessionTokenManager(context.applicationContext) }.getOrNull()
    }
    val strings = AppStrings.of(language)
    val isRtl = language.isRtl

    val shouldSkipAuto = justSignedOut || skipSilentSignIn
    var authState by remember {
        mutableStateOf<AuthFlowUiState>(
            if (shouldSkipAuto) AuthFlowUiState.Idle else AuthFlowUiState.CheckingSilentSession
        )
    }
    var silentCheckJob by remember { mutableStateOf<Job?>(null) }
    var activeAuthJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(justSignedOut, skipSilentSignIn) {
        if (justSignedOut || skipSilentSignIn) {
            silentCheckJob?.cancel()
            silentCheckJob = null
            authState = AuthFlowUiState.Idle
            return@LaunchedEffect
        }
        val job = launch {
            val result = try {
                FirebaseAuthCoordinator.attemptSilentSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    sessionTokenManager = sessionTokenManager
                )
            } catch (e: CancellationException) {
                throw e
            }
            if (authState is AuthFlowUiState.CheckingSilentSession) {
                authState = result
                if (result is AuthFlowUiState.Success) {
                    onAuthSuccess(result)
                }
            }
        }
        silentCheckJob = job
    }

    val startFirebaseAuthFlow: (AuthActionMode) -> Unit = { mode ->
        if (authState !is AuthFlowUiState.Authenticating) {
            onConsumeSignedOutNotice()
            silentCheckJob?.cancel()
            silentCheckJob = null
            activeAuthJob?.cancel()
            authState = AuthFlowUiState.Authenticating(mode)
            activeAuthJob = scope.launch {
                val outcome = FirebaseAuthCoordinator.authenticateWithGoogle(
                    context = context,
                    credentialManager = credentialManager,
                    mode = mode,
                    language = language,
                    sessionTokenManager = sessionTokenManager
                )
                authState = outcome
                if (outcome is AuthFlowUiState.Success) {
                    onAuthSuccess(outcome)
                }
            }
        }
    }

    val cancelOngoingAuth: () -> Unit = {
        silentCheckJob?.cancel()
        silentCheckJob = null
        activeAuthJob?.cancel()
        activeAuthJob = null
        if (authState is AuthFlowUiState.CheckingSilentSession || authState is AuthFlowUiState.Authenticating) {
            authState = AuthFlowUiState.Idle
        }
    }

    val isAuthenticating = authState is AuthFlowUiState.Authenticating
    val activeMode = (authState as? AuthFlowUiState.Authenticating)?.mode

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onCycleLanguage)
                            .testTag("auth_language_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = strings.languageDialogTitle,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = language.nativeLabel,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auth_theme_button")
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = if (isDark) "Light Theme" else "Dark Theme",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 120 x 120 Image Container inside Column
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .size(120.dp)
                        .testTag("auth_logo_container_120")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_madar_cosmos),
                        contentDescription = "Madar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.authWelcomeHeading,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    MadarWordmarkLogo(
                        contentDescription = "Madar",
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .widthIn(max = 216.dp)
                            .fillMaxWidth()
                            .testTag("auth_madar_wordmark")
                    )
                }

                Text(
                    text = if (isRtl) {
                        "منصة عالمية لمشاركة الفيديوهات والقصص الثقافية مع مزامنة تلقائية بالخلفية وإرسال محتوى فوري."
                    } else {
                        "Share global visual stories with automatic background sync and instant interactive community publishing."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AuthFeatureRow(
                            icon = Icons.Filled.CloudSync,
                            text = if (isRtl) {
                                "تحديث تلقائي للبيانات عبر خدمة الخلفية"
                            } else {
                                "Automatic background data refresh & sync"
                            }
                        )
                        AuthFeatureRow(
                            icon = Icons.Filled.VerifiedUser,
                            text = if (isRtl) {
                                "حفظ آمن لمحتواك وإبداعاتك عبر مصادقة فايربيس"
                            } else {
                                "Secure cloud persistence via Firebase Authentication"
                            }
                        )
                    }
                }

                AnimatedVisibility(visible = (justSignedOut || justDeletedAccount) && authState is AuthFlowUiState.Idle) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (justDeletedAccount) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(
                            1.dp,
                            if (justDeletedAccount) MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_signed_out_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (justDeletedAccount) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = when {
                                    justDeletedAccount && isRtl ->
                                        "تم حذف حسابك نهائياً: تم مسح جميع الملفات من التخزين ثم سجلات قاعدة البيانات وإلغاء جميع الجلسات."
                                    justDeletedAccount ->
                                        "Account permanently deleted: all storage files and database records were erased and all sessions revoked."
                                    isRtl ->
                                        "تم تسجيل الخروج ومسح رمز الدخول محلياً. يمكنك العودة بنفس الحساب أو اختيار حساب آخر."
                                    else ->
                                        "Signed out and cleared local session token. Sign back in or switch accounts."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (justDeletedAccount) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = authState is AuthFlowUiState.Success) {
                    val success = authState as? AuthFlowUiState.Success
                    if (success != null) {
                        val successMsg = if (success.isNewUser || success.mode == AuthActionMode.CREATE_ACCOUNT) {
                            strings.authSuccessCreateAccount
                        } else {
                            strings.authSuccessSignIn
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_success_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = successMsg,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = successMsg,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    val identity = success.displayName.ifBlank { success.email }
                                    if (identity.isNotBlank()) {
                                        Text(
                                            text = identity,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = authState is AuthFlowUiState.Error) {
                    val err = authState as? AuthFlowUiState.Error
                    if (err != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_error_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = err.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { startFirebaseAuthFlow(err.mode) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("auth_retry_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.authRetryButton)
                                    }

                                    if (err.canAddDeviceAccount) {
                                        OutlinedButton(
                                            onClick = {
                                                FirebaseAuthCoordinator.openAddGoogleAccountSettings(context)
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("auth_add_account_button")
                                        ) {
                                            Text(strings.authAddGoogleAccountButton)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Sign In Button -> Bound to FirebaseAuthCoordinator (AuthActionMode.SIGN_IN)
                Button(
                    onClick = { startFirebaseAuthFlow(AuthActionMode.SIGN_IN) },
                    enabled = !isAuthenticating,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isAuthenticating && activeMode == AuthActionMode.SIGN_IN) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.authSigningInProgress,
                            style = MaterialTheme.typography.titleSmall
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Login,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.authSignInButton,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Create Account Button -> Navigates directly to dedicated SignUpScreen
                OutlinedButton(
                    onClick = {
                        cancelOngoingAuth()
                        onOpenCreateAccount()
                    },
                    enabled = !isAuthenticating,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("create_account_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.authCreateAccountButton,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Skip Button -> Cancels any pending silent/auth job and navigates directly to Home
                TextButton(
                    onClick = {
                        cancelOngoingAuth()
                        onSkipToHome()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("skip_to_home_button")
                ) {
                    Text(
                        text = strings.authSkipButton,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
