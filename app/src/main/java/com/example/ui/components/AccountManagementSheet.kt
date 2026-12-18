package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.AccountDeletionStep
import com.example.data.AccountIdentityChallenge
import com.example.data.AccountManagementUiState
import com.example.data.AccountProfile
import com.example.data.AccountProfileUpdateInput
import com.example.data.AccountVerificationInput
import com.example.data.CoverTemplateOption
import com.example.data.UserSubmission
import com.example.model.GlobalLanguage
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountManagementBottomSheet(
    language: GlobalLanguage,
    userEmail: String,
    defaultDisplayName: String,
    accountProfile: AccountProfile?,
    userSubmissions: List<UserSubmission>,
    accountState: AccountManagementUiState,
    availableIdentityChallenges: List<AccountIdentityChallenge>,
    onDismiss: () -> Unit,
    onSaveProfile: (AccountProfileUpdateInput) -> Unit,
    onEditSubmission: (UserSubmission) -> Unit,
    onDeleteSubmission: (UserSubmission) -> Unit,
    onSendVerificationEmail: () -> Unit,
    onClearDeletionError: () -> Unit,
    onConfirmPermanentDeleteAccount: (AccountVerificationInput) -> Unit
) {
    val isRtl = language.isRtl
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var displayName by remember(accountProfile?.displayName, defaultDisplayName) {
        mutableStateOf(
            accountProfile?.displayName?.takeIf { it.isNotBlank() }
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
    var localProfileError by remember { mutableStateOf<String?>(null) }

    var pendingDeleteSubmission by remember { mutableStateOf<UserSubmission?>(null) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    val existingAvatarPath = accountProfile?.avatarPath?.takeIf { it.isNotBlank() && !removeAvatar }
    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedAvatarUri = uri
            removeAvatar = false
            localProfileError = null
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRtl) "إدارة الحساب والمحتوى" else "Account & Content Management",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = userEmail.ifBlank {
                            if (isRtl) "حساب مدار النشط" else "Active Madar Account"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !accountState.isUpdatingProfile && accountState.deletionStep == AccountDeletionStep.IDLE,
                    modifier = Modifier.testTag("close_account_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = if (isRtl) "إغلاق" else "Close"
                    )
                }
            }

            // Section 1: Account Profile & Avatar Editor
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isRtl) "بيانات الحساب والصورة الشخصية" else "Account Profile & Avatar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                pickedAvatarUri != null -> AsyncImage(
                                    model = ImageRequest.Builder(context).data(pickedAvatarUri).build(),
                                    contentDescription = if (isRtl) "الصورة الشخصية الجديدة" else "New profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                existingAvatarPath != null && File(existingAvatarPath).exists() -> AsyncImage(
                                    model = ImageRequest.Builder(context).data(File(existingAvatarPath)).build(),
                                    contentDescription = if (isRtl) "الصورة الشخصية" else "Profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                else -> Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !accountState.isUpdatingProfile,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("account_pick_avatar_button")
                            ) {
                                Icon(imageVector = Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (pickedAvatarUri != null || existingAvatarPath != null) {
                                        if (isRtl) "استبدال الصورة (يحذف القديمة)" else "Replace Photo (Deletes Old)"
                                    } else {
                                        if (isRtl) "إضافة صورة شخصية" else "Upload Avatar"
                                    }
                                )
                            }

                            if (pickedAvatarUri != null || existingAvatarPath != null) {
                                TextButton(
                                    onClick = {
                                        pickedAvatarUri = null
                                        removeAvatar = true
                                    },
                                    enabled = !accountState.isUpdatingProfile,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("account_remove_avatar_button")
                                ) {
                                    Icon(imageVector = Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isRtl) "حذف الصورة نهائياً" else "Delete Avatar Permanently")
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            if (it.length <= 80) displayName = it
                            localProfileError = null
                        },
                        label = { Text(if (isRtl) "الاسم المعروض" else "Display Name") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_display_name_input")
                    )

                    OutlinedTextField(
                        value = location,
                        onValueChange = { if (it.length <= 80) location = it },
                        label = { Text(if (isRtl) "المدينة / البلد" else "City / Region") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_location_input")
                    )

                    OutlinedTextField(
                        value = bio,
                        onValueChange = { if (it.length <= 300) bio = it },
                        label = { Text(if (isRtl) "نبذة عن الحساب" else "Bio") },
                        minLines = 2,
                        maxLines = 4,
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_bio_input")
                    )

                    val profileError = localProfileError ?: accountState.profileErrorMessage
                    if (!profileError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = profileError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val trimmed = displayName.trim()
                            if (trimmed.length < 2) {
                                localProfileError = if (isRtl) {
                                    "يجب أن يحتوي الاسم على حرفين على الأقل."
                                } else {
                                    "Display name must be at least 2 characters."
                                }
                            } else {
                                localProfileError = null
                                onSaveProfile(
                                    AccountProfileUpdateInput(
                                        displayName = trimmed,
                                        bio = bio.trim(),
                                        location = location.trim(),
                                        newAvatarUri = pickedAvatarUri,
                                        removeAvatar = removeAvatar
                                    )
                                )
                            }
                        },
                        enabled = !accountState.isUpdatingProfile,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("account_save_profile_button")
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
                            Text(if (isRtl) "حفظ بيانات الحساب" else "Save Account Details", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Section 2: User's Authored Content Manager
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isRtl) {
                            "تعديل محتوى الحساب (${userSubmissions.size})"
                        } else {
                            "Edit Published Content (${userSubmissions.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (userSubmissions.isEmpty()) {
                        Text(
                            text = if (isRtl) {
                                "لا توجد منشورات مضافة باسمك حالياً."
                            } else {
                                "You have no published submissions yet."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        userSubmissions.forEach { submission ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("account_submission_row_${submission.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MadarMediaImage(
                                        localMediaPath = submission.mediaPath,
                                        fallbackRes = CoverTemplateOption.drawableForKey(submission.templateKey),
                                        contentDescription = submission.title,
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = submission.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (!submission.mediaPath.isNullOrBlank()) {
                                                if (isRtl) "يحتوي على ملف مرفق" else "Includes attached file"
                                            } else {
                                                submission.location
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onEditSubmission(submission) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("account_edit_submission_${submission.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = if (isRtl) "تعديل المحتوى" else "Edit content",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteSubmission = submission },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("account_delete_submission_${submission.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = if (isRtl) "حذف المحتوى نهائياً" else "Delete content permanently",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Section 3: Danger Zone - Permanent Account Deletion
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("danger_zone_delete_account_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = if (isRtl) "حذف الحساب نهائياً" else "Permanent Account Deletion",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = if (isRtl) {
                            "يتم تأكيد هويتك أولاً، ثم تُحذف جميع ملفاتك من التخزين، تليها جميع سجلات قاعدة البيانات بدون سلة محذوفات، وتُلغى جميع الجلسات تلقائياً."
                        } else {
                            "Requires identity verification first. Permanently deletes all stored files first, then removes all database records with no recycle bin, and revokes all sessions."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Button(
                        onClick = {
                            onClearDeletionError()
                            showDeleteAccountDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("open_delete_account_dialog_button")
                    ) {
                        Icon(imageVector = Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isRtl) "بدء حذف الحساب نهائياً" else "Permanently Delete Account",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    val targetSub = pendingDeleteSubmission
    if (targetSub != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteSubmission = null },
            title = {
                Text(if (isRtl) "حذف المحتوى نهائياً؟" else "Delete Content Permanently?")
            },
            text = {
                Text(
                    if (isRtl) {
                        "سيتم حذف الملف المرفق (إن وُجد) نهائياً من التخزين ثم إزالة السجل من قاعدة البيانات دون إمكانية الاسترجاع."
                    } else {
                        "Any attached media file will be permanently deleted from storage first, followed by permanent removal from the database."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sub = targetSub
                        pendingDeleteSubmission = null
                        onDeleteSubmission(sub)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isRtl) "حذف نهائي" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSubmission = null }) {
                    Text(if (isRtl) "إلغاء" else "Cancel")
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        PermanentAccountDeletionDialog(
            language = language,
            userEmail = userEmail,
            availableChallenges = availableIdentityChallenges,
            deletionStep = accountState.deletionStep,
            isSendingEmailCode = accountState.isSendingDeletionEmailCode,
            emailSentTo = accountState.deletionEmailSentTo,
            errorMessage = accountState.deletionErrorMessage,
            onSendVerificationEmail = onSendVerificationEmail,
            onClearError = onClearDeletionError,
            onConfirmDelete = onConfirmPermanentDeleteAccount,
            onDismiss = { showDeleteAccountDialog = false }
        )
    }
}
