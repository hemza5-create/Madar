package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.LocalAuthSession
import com.example.model.GlobalLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SessionsScreen(
    language: GlobalLanguage,
    isSignedIn: Boolean,
    userName: String,
    userEmail: String,
    savedSession: LocalAuthSession?,
    isWipingSessions: Boolean,
    onSignInClick: () -> Unit,
    onCreateAccountClick: () -> Unit,
    onSecureSignOutClick: () -> Unit,
    onWipeAllLocalSessions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRtl = language.isRtl
    val context = LocalContext.current
    val databaseId = remember(context) {
        runCatching { context.getString(R.string.firestore_database_id) }.getOrDefault("—")
    }
    var showWipeConfirmDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Active Session Vault Status Card
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = 1.2.dp,
                    color = if (isSignedIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.outline
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("active_session_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = if (isRtl) "خزنة الجلسة الحالية" else "Current Session Vault",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSignedIn) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = if (isSignedIn) {
                                    if (isRtl) "متصلة ومشفرة" else "ACTIVE"
                                } else {
                                    if (isRtl) "خالية" else "EMPTY"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSignedIn) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SessionTelemetryRow(
                        icon = Icons.Filled.VerifiedUser,
                        label = if (isRtl) "صاحب الجلسة" else "Session Holder",
                        value = if (isSignedIn) {
                            "${userName.ifBlank { "Madar User" }} • ${userEmail.ifBlank { "—" }}"
                        } else {
                            if (isRtl) "لا توجد جلسة مصادقة نشطة" else "No active authenticated session"
                        }
                    )

                    SessionTelemetryRow(
                        icon = Icons.Filled.Key,
                        label = if (isRtl) "حالة التشفير المحلي" else "Local Token Cipher",
                        value = if (savedSession?.isActive == true) {
                            if (isRtl) "AES-256-GCM (AndroidKeyStore)" else "AES-256-GCM (AndroidKeyStore)"
                        } else {
                            if (isRtl) "تم المسح / غير مخزّن" else "Cleared / None stored"
                        }
                    )

                    SessionTelemetryRow(
                        icon = Icons.Filled.Fingerprint,
                        label = if (isRtl) "معرّف التثبيت الحارس (Sentinel)" else "Install Sentinel Guard",
                        value = savedSession?.installSentinelId?.takeIf { it.isNotBlank() }?.take(18)?.plus("…")
                            ?: if (isRtl) "مفعّل للحماية من الاستعادة" else "Armed against backup restore",
                        isMono = true
                    )

                    SessionTelemetryRow(
                        icon = Icons.Filled.CloudDone,
                        label = if (isRtl) "قاعدة بيانات السحابة المرتبطة" else "Bound Firestore Instance",
                        value = databaseId,
                        isMono = true
                    )

                    if (savedSession != null && savedSession.authenticatedAtEpochMs > 0L) {
                        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", if (isRtl) Locale("ar") else Locale.US)
                        SessionTelemetryRow(
                            icon = Icons.Filled.CheckCircle,
                            label = if (isRtl) "وقت المصادقة" else "Authenticated At",
                            value = fmt.format(Date(savedSession.authenticatedAtEpochMs))
                        )
                    }
                }
            }

            // 2. Session Control Actions
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isRtl) "التحكم في الجلسات" else "Session Controls",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onSignInClick,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("sessions_sign_in_button")
                        ) {
                            Icon(imageVector = Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSignedIn) {
                                    if (isRtl) "تبديل الحساب" else "Switch"
                                } else {
                                    if (isRtl) "تسجيل الدخول" else "Sign In"
                                },
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onCreateAccountClick,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("sessions_create_account_button")
                        ) {
                            Icon(imageVector = Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRtl) "حساب جديد" else "Create",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    if (isSignedIn) {
                        Button(
                            onClick = onSecureSignOutClick,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("sessions_secure_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRtl) "تسجيل الخروج بأمان" else "Secure Sign Out",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showWipeConfirmDialog = true },
                        enabled = !isWipingSessions,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("wipe_local_sessions_button")
                    ) {
                        if (isWipingSessions) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isRtl) "جاري مسح جميع الجلسات..." else "Wiping all sessions...")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.CleaningServices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRtl) "مسح جميع الجلسات والبيانات المحلية" else "Wipe All Local Sessions",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. Active Session Security Policies Ledger
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isRtl) "سياسات الأمان المفعّلة" else "Active Security Policies",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    SecurityPolicyRow(
                        text = if (isRtl) {
                            "تعطيل النسخ الاحتياطي التلقائي للجهاز (allowBackup=false) لمنع عودة الجلسات القديمة."
                        } else {
                            "Android Auto Backup disabled (allowBackup=false) to block stale session restoration."
                        }
                    )
                    SecurityPolicyRow(
                        text = if (isRtl) {
                            "فحص الحارس المحلي (noBackupFilesDir) عند بدء التشغيل لمسح الجلسات تلقائياً عند تصفير التطبيق."
                        } else {
                            "Startup install sentinel check purges any residual sessions on app reset or reinstall."
                        }
                    )
                    SecurityPolicyRow(
                        text = if (isRtl) {
                            "تسجيل خروج غير قابل للإلغاء (NonCancellable) يمسح Firebase Auth و Credential Manager معاً."
                        } else {
                            "NonCancellable sign-out clears Firebase Auth, encrypted tokens, and Credential Manager state."
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showWipeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showWipeConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.CleaningServices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = if (isRtl) "مسح جميع الجلسات المحلية" else "Wipe All Local Sessions",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isRtl) {
                        "سيتم تسجيل الخروج فوراً ومسح جميع الجلسات المشفرة وحالة Credential Manager والبيانات المحلية المؤقتة."
                    } else {
                        "This will immediately sign out and purge all encrypted sessions, Credential Manager state, and local caches."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWipeConfirmDialog = false
                        onWipeAllLocalSessions()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_wipe_local_sessions_button")
                ) {
                    Text(if (isRtl) "تأكيد المسح" else "Confirm Wipe", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showWipeConfirmDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(if (isRtl) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun SessionTelemetryRow(
    icon: ImageVector,
    label: String,
    value: String,
    isMono: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = if (isMono) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SecurityPolicyRow(text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
