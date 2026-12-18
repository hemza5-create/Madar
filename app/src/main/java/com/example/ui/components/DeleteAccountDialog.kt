package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AccountDeletionStep
import com.example.data.AccountIdentityChallenge
import com.example.data.AccountVerificationInput
import com.example.model.GlobalLanguage

@Composable
fun PermanentAccountDeletionDialog(
    language: GlobalLanguage,
    userEmail: String,
    availableChallenges: List<AccountIdentityChallenge>,
    deletionStep: AccountDeletionStep,
    isSendingEmailCode: Boolean,
    emailSentTo: String?,
    errorMessage: String?,
    onSendVerificationEmail: () -> Unit,
    onClearError: () -> Unit,
    onConfirmDelete: (AccountVerificationInput) -> Unit,
    onDismiss: () -> Unit
) {
    val isRtl = language.isRtl
    val challenges = remember(availableChallenges) {
        availableChallenges.ifEmpty {
            listOf(AccountIdentityChallenge.PASSWORD, AccountIdentityChallenge.EMAIL_CODE)
        }
    }
    var selectedChallenge by remember(challenges) {
        mutableStateOf(challenges.first())
    }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var emailCodeOrLink by remember { mutableStateOf("") }
    var confirmedIrreversible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val isRunning = deletionStep != AccountDeletionStep.IDLE

    AlertDialog(
        onDismissRequest = { if (!isRunning) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (isRtl) "تأكيد الحذف النهائي للحساب" else "Confirm Permanent Account Deletion",
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.error
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_account_irreversible_warning")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isRtl) {
                                "تحذير: هذا الإجراء نهائي ولا يمكن التراجع عنه!"
                            } else {
                                "Warning: This action is permanent and cannot be undone!"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = if (isRtl) {
                                "سيتم مسح جميع ملفاتك (الصورة الشخصية والوسائط المرفقة) أولاً، ثم حذف جميع منشوراتك وبياناتك من قاعدة البيانات نهائياً دون سلة محذوفات، وإلغاء جميع الجلسات وتسجيل خروجك تلقائياً."
                            } else {
                                "All your stored files (avatar & media) will be permanently erased first without trash/recycle bin, followed by all cloud & local database records, revoking every active session and signing you out automatically."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                if (isRunning) {
                    DeletionProgressPanel(
                        step = deletionStep,
                        isRtl = isRtl
                    )
                } else {
                    Text(
                        text = if (isRtl) "تأكيد الهوية أولاً:" else "Confirm your identity first:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        challenges.forEach { method ->
                            val selected = selectedChallenge == method
                            val label = when (method) {
                                AccountIdentityChallenge.PASSWORD ->
                                    if (isRtl) "كلمة المرور" else "Password"
                                AccountIdentityChallenge.EMAIL_CODE ->
                                    if (isRtl) "رمز البريد" else "Email Code"
                                AccountIdentityChallenge.GOOGLE_CREDENTIAL ->
                                    "Google"
                            }
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedChallenge = method
                                    localError = null
                                    onClearError()
                                },
                                label = { Text(label, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("delete_verify_tab_${method.name.lowercase()}")
                            )
                        }
                    }

                    when (selectedChallenge) {
                        AccountIdentityChallenge.PASSWORD -> {
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = {
                                    passwordInput = it
                                    localError = null
                                    onClearError()
                                },
                                label = { Text(if (isRtl) "كلمة المرور الحالية" else "Current Password") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(imageVector = Icons.Filled.Lock, contentDescription = null)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (isRtl) "إظهار أو إخفاء كلمة المرور" else "Toggle password visibility"
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delete_password_input")
                            )
                        }

                        AccountIdentityChallenge.EMAIL_CODE -> {
                            Text(
                                text = if (isRtl) {
                                    "سيتم إرسال رابط/رمز تحقق رسمي إلى البريد المسجّل: ${userEmail.ifBlank { "غير متوفر" }}"
                                } else {
                                    "Send an official verification link/code to: ${userEmail.ifBlank { "Not available" }}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedButton(
                                onClick = {
                                    localError = null
                                    onClearError()
                                    onSendVerificationEmail()
                                },
                                enabled = !isSendingEmailCode && userEmail.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("delete_send_email_code_button")
                            ) {
                                if (isSendingEmailCode) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (isRtl) "جاري إرسال الرمز..." else "Sending...")
                                } else {
                                    Icon(imageVector = Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        if (emailSentTo != null) {
                                            if (isRtl) "إعادة إرسال الرمز للبريد" else "Resend Email Verification"
                                        } else {
                                            if (isRtl) "إرسال رمز التحقق إلى البريد" else "Send Verification to Email"
                                        }
                                    )
                                }
                            }

                            if (!emailSentTo.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MarkEmailRead,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isRtl) "تم الإرسال إلى $emailSentTo" else "Sent to $emailSentTo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = emailCodeOrLink,
                                onValueChange = {
                                    emailCodeOrLink = it
                                    localError = null
                                    onClearError()
                                },
                                label = { Text(if (isRtl) "الصق الرمز أو رابط التحقق" else "Paste Code or Verification Link") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delete_email_code_input")
                            )
                        }

                        AccountIdentityChallenge.GOOGLE_CREDENTIAL -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (isRtl) {
                                            "عند الضغط على تأكيد الحذف النهائي، ستظهر نافذة Google لتأكيد هويتك قبل مسح أي بيانات."
                                        } else {
                                            "When you tap Confirm Delete, Google Sign-In will verify your identity before deleting any data."
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = confirmedIrreversible,
                            onCheckedChange = {
                                confirmedIrreversible = it
                                localError = null
                            },
                            modifier = Modifier.testTag("delete_irreversible_checkbox")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isRtl) {
                                "أدرك أن الحذف نهائي ولا يمكن استعادة الملفات أو البيانات لاحقاً."
                            } else {
                                "I understand deletion is permanent and irreversible."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val combinedError = localError ?: errorMessage
                if (!combinedError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_account_error_banner")
                    ) {
                        Text(
                            text = combinedError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!confirmedIrreversible) {
                        localError = if (isRtl) {
                            "يرجى تفعيل مربع التأكيد على أن الحذف نهائي."
                        } else {
                            "Please check the irreversible deletion confirmation box."
                        }
                        return@Button
                    }
                    when (selectedChallenge) {
                        AccountIdentityChallenge.PASSWORD -> {
                            if (passwordInput.length < 6) {
                                localError = if (isRtl) {
                                    "يرجى إدخال كلمة المرور الصحيحة (6 أحرف فأكثر)."
                                } else {
                                    "Please enter your valid password (min 6 chars)."
                                }
                                return@Button
                            }
                            onConfirmDelete(AccountVerificationInput.Password(passwordInput))
                        }

                        AccountIdentityChallenge.EMAIL_CODE -> {
                            if (emailCodeOrLink.trim().length < 6) {
                                localError = if (isRtl) {
                                    "يرجى إدخال رمز أو رابط التحقق المرسل لبريدك."
                                } else {
                                    "Please enter the verification code or link sent to your email."
                                }
                                return@Button
                            }
                            onConfirmDelete(AccountVerificationInput.EmailVerificationCode(emailCodeOrLink.trim()))
                        }

                        AccountIdentityChallenge.GOOGLE_CREDENTIAL -> {
                            onConfirmDelete(AccountVerificationInput.GoogleCredential)
                        }
                    }
                },
                enabled = !isRunning,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_permanent_delete_account_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isRtl) "حذف الحساب نهائياً" else "Delete Account Permanently",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isRunning,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("cancel_delete_account_btn")
            ) {
                Text(if (isRtl) "إلغاء" else "Cancel")
            }
        }
    )
}

@Composable
private fun DeletionProgressPanel(
    step: AccountDeletionStep,
    isRtl: Boolean
) {
    val (progress, label) = when (step) {
        AccountDeletionStep.REAUTHENTICATING -> 0.2f to if (isRtl) {
            "جاري تأكيد الهوية بأمان..."
        } else {
            "Verifying identity..."
        }
        AccountDeletionStep.DELETING_STORAGE_FILES -> 0.45f to if (isRtl) {
            "1/3 جاري حذف جميع الملفات نهائياً من التخزين..."
        } else {
            "1/3 Permanently deleting all storage files..."
        }
        AccountDeletionStep.DELETING_DATABASE_RECORDS -> 0.75f to if (isRtl) {
            "2/3 جاري حذف جميع سجلات قاعدة البيانات..."
        } else {
            "2/3 Permanently deleting all database records..."
        }
        AccountDeletionStep.REVOKING_SESSIONS_AND_AUTH -> 0.92f to if (isRtl) {
            "3/3 جاري إلغاء جميع الجلسات وتسجيل الخروج..."
        } else {
            "3/3 Revoking sessions and signing out..."
        }
        AccountDeletionStep.COMPLETED -> 1f to if (isRtl) {
            "اكتمل الحذف النهائي."
        } else {
            "Account permanently deleted."
        }
        AccountDeletionStep.IDLE -> 0f to ""
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("delete_account_progress_panel")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )
        }
    }
}
