package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.AccountManagementUiState
import com.example.data.AccountProfile
import com.example.data.AccountProfileUpdateInput
import com.example.data.AccountUserMetadataSnapshot
import com.example.model.GlobalLanguage
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditSheet(
    language: GlobalLanguage,
    userEmail: String,
    defaultDisplayName: String,
    accountProfile: AccountProfile?,
    accountSnapshot: AccountUserMetadataSnapshot,
    accountState: AccountManagementUiState,
    onRequestProfileEditEmailCode: () -> Unit,
    onVerifyProfileEditEmailCode: (String) -> Unit,
    onSaveProfile: (AccountProfileUpdateInput) -> Unit,
    onDismiss: () -> Unit
) {
    val isRtl = language.isRtl
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var displayName by remember(accountProfile?.displayName, defaultDisplayName) {
        mutableStateOf(
            accountProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: accountSnapshot.authDisplayName.takeIf { it.isNotBlank() }
                ?: defaultDisplayName
        )
    }
    var location by remember(accountProfile?.location) {
        mutableStateOf(accountProfile?.location.orEmpty())
    }
    var bio by remember(accountProfile?.bio) {
        mutableStateOf(accountProfile?.bio.orEmpty())
    }
    var pickedAvatarUri by remember(accountProfile?.avatarPath) { mutableStateOf<Uri?>(null) }
    var removeAvatar by remember(accountProfile?.avatarPath) { mutableStateOf(false) }
    var emailCodeInput by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val existingAvatarPath = accountProfile?.avatarPath?.takeIf { it.isNotBlank() && !removeAvatar }
    val resolvedEmail = accountSnapshot.email.ifBlank { userEmail }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedAvatarUri = uri
            removeAvatar = false
            localError = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!accountState.isUpdatingProfile) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRtl) "تعديل بيانات الحساب" else "Edit Account Profile",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = resolvedEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !accountState.isUpdatingProfile,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = if (isRtl) "إغلاق" else "Close"
                    )
                }
            }

            if (!accountState.isProfileEditUnlocked) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_edit_verification_gate")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isRtl) {
                                    "تأكيد البريد الإلكتروني مطلوب قبل تعديل البيانات"
                                } else {
                                    "Email verification required before editing"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = if (isRtl) {
                                "اطلب رمز التحقق إلى بريدك المسجّل (${resolvedEmail.ifBlank { "-" }}) ثم أدخله أدناه لفتح التعديل."
                            } else {
                                "Request a verification code to (${resolvedEmail.ifBlank { "-" }}) and confirm below to unlock editing."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedButton(
                            onClick = onRequestProfileEditEmailCode,
                            enabled = !accountState.isSendingProfileEditEmailCode && resolvedEmail.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("request_profile_edit_email_code_button")
                        ) {
                            if (accountState.isSendingProfileEditEmailCode) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isRtl) "جاري الإرسال..." else "Sending...")
                            } else {
                                Icon(imageVector = Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (accountState.profileEditEmailSentTo != null) {
                                        if (isRtl) "إعادة إرسال رمز التحقق" else "Resend Verification Code"
                                    } else {
                                        if (isRtl) "طلب رمز تحقق إلى البريد" else "Send Verification Email"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (!accountState.profileEditEmailSentTo.isNullOrBlank()) {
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
                                    text = if (isRtl) {
                                        "تم الإرسال إلى ${accountState.profileEditEmailSentTo}"
                                    } else {
                                        "Sent to ${accountState.profileEditEmailSentTo}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = emailCodeInput,
                            onValueChange = { emailCodeInput = it },
                            singleLine = true,
                            label = { Text(if (isRtl) "أدخل رمز أو رابط التحقق" else "Enter code or verification link") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_edit_email_code_input")
                        )

                        if (!accountState.profileEditVerificationError.isNullOrBlank()) {
                            Text(
                                text = accountState.profileEditVerificationError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = { onVerifyProfileEditEmailCode(emailCodeInput) },
                            enabled = !accountState.isVerifyingProfileEditCode && emailCodeInput.trim().length >= 6,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("verify_profile_edit_code_button")
                        ) {
                            if (accountState.isVerifyingProfileEditCode) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isRtl) "جاري التحقق..." else "Verifying...")
                            } else {
                                Icon(imageVector = Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isRtl) "تأكيد الرمز وفتح التعديل" else "Verify & Unlock Edit", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            pickedAvatarUri != null -> AsyncImage(
                                model = ImageRequest.Builder(context).data(pickedAvatarUri).build(),
                                contentDescription = displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            existingAvatarPath != null && File(existingAvatarPath).exists() -> AsyncImage(
                                model = ImageRequest.Builder(context).data(File(existingAvatarPath)).build(),
                                contentDescription = displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(imageVector = Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isRtl) "تغيير الصورة" else "Photo")
                        }
                        if (pickedAvatarUri != null || existingAvatarPath != null) {
                            TextButton(
                                onClick = {
                                    pickedAvatarUri = null
                                    removeAvatar = true
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isRtl) "حذف" else "Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        localError = null
                    },
                    singleLine = true,
                    label = { Text(if (isRtl) "اسم المستخدم" else "Display Name") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_edit_name_input")
                )

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    singleLine = true,
                    label = { Text(if (isRtl) "المدينة / البلد" else "City / Country") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    minLines = 2,
                    maxLines = 4,
                    label = { Text(if (isRtl) "النبذة التعريفية" else "Bio") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                val err = localError ?: accountState.profileErrorMessage
                if (!err.isNullOrBlank()) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        val trimmed = displayName.trim()
                        if (trimmed.length < 2) {
                            localError = if (isRtl) {
                                "يرجى إدخال اسم لا يقل عن حرفين."
                            } else {
                                "Display name must be at least 2 characters."
                            }
                            return@Button
                        }
                        onSaveProfile(
                            AccountProfileUpdateInput(
                                displayName = trimmed,
                                bio = bio.trim(),
                                location = location.trim(),
                                newAvatarUri = pickedAvatarUri,
                                removeAvatar = removeAvatar
                            )
                        )
                    },
                    enabled = !accountState.isUpdatingProfile,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("save_profile_changes_button")
                ) {
                    if (accountState.isUpdatingProfile) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isRtl) "جاري الحفظ..." else "Saving...")
                    } else {
                        Icon(imageVector = Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isRtl) "حفظ التعديلات" else "Save Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
