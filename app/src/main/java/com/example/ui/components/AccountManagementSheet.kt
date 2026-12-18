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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.AccountDeletionStep
import com.example.data.AccountIdentityChallenge
import com.example.data.AccountManagementUiState
import com.example.data.AccountProfile
import com.example.data.AccountProfileUpdateInput
import com.example.data.AccountUserMetadataSnapshot
import com.example.data.AccountVerificationInput
import com.example.data.CoverTemplateOption
import com.example.data.UserSubmission
import com.example.model.GlobalLanguage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountManagementBottomSheet(
    language: GlobalLanguage,
    isSignedIn: Boolean = true,
    userEmail: String,
    defaultDisplayName: String,
    hasSavedSessionToken: Boolean = false,
    savedCount: Int = 0,
    totalSharesCount: Int = 0,
    accountProfile: AccountProfile?,
    accountSnapshot: AccountUserMetadataSnapshot = AccountUserMetadataSnapshot(),
    userSubmissions: List<UserSubmission>,
    accountState: AccountManagementUiState,
    availableIdentityChallenges: List<AccountIdentityChallenge>,
    onDismiss: () -> Unit,
    onRequestSignIn: () -> Unit = {},
    onRequestProfileEditEmailCode: () -> Unit = {},
    onVerifyProfileEditEmailCode: (String) -> Unit = {},
    onSaveProfile: (AccountProfileUpdateInput) -> Unit,
    onEditSubmission: (UserSubmission) -> Unit,
    onDeleteSubmission: (UserSubmission) -> Unit,
    onWipeAllLocalSessions: () -> Unit = {},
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
    var emailVerificationCodeInput by rememberSaveable { mutableStateOf("") }

    var pendingDeleteSubmission by remember { mutableStateOf<UserSubmission?>(null) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showWipeLocalSessionsConfirm by remember { mutableStateOf(false) }

    val existingAvatarPath = accountProfile?.avatarPath?.takeIf { it.isNotBlank() && !removeAvatar }
    val resolvedEmail = accountSnapshot.email.ifBlank { userEmail }
    val resolvedName = accountProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: accountSnapshot.authDisplayName.takeIf { it.isNotBlank() }
        ?: defaultDisplayName.ifBlank { resolvedEmail.substringBefore("@") }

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
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = if (isRtl) "مستخدم • ملف الحساب الكامل" else "User • Account Profile",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isSignedIn) {
                                resolvedEmail.ifBlank { if (isRtl) "حساب مدار النشط" else "Active Madar Account" }
                            } else {
                                if (isRtl) "وضع الضيف — لم يتم تسجيل الدخول" else "Guest mode — Not signed in"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !accountState.isUpdatingProfile &&
                        !accountState.isWipingAllLocalSessions &&
                        accountState.deletionStep == AccountDeletionStep.IDLE,
                    modifier = Modifier.testTag("close_account_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = if (isRtl) "إغلاق" else "Close"
                    )
                }
            }

            if (!isSignedIn) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guest_user_profile_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isRtl) {
                                "أنت تتصفح التطبيق حالياً كضيف. سجّل الدخول لعرض معلومات حسابك الكاملة وتعديلها بأمان."
                            } else {
                                "You are browsing as a guest. Sign in to view and securely edit your full account information."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Button(
                            onClick = {
                                onDismiss()
                                onRequestSignIn()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("user_sheet_sign_in_button")
                        ) {
                            Icon(imageVector = Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRtl) "تسجيل الدخول أو إنشاء حساب" else "Sign In or Create Account",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                // Section 0: Complete User Account Information Card
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_profile_info_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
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
                                        contentDescription = resolvedName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    existingAvatarPath != null && File(existingAvatarPath).exists() -> AsyncImage(
                                        model = ImageRequest.Builder(context).data(File(existingAvatarPath)).build(),
                                        contentDescription = resolvedName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    !accountSnapshot.photoUrl.isNullOrBlank() -> AsyncImage(
                                        model = ImageRequest.Builder(context).data(accountSnapshot.photoUrl).build(),
                                        contentDescription = resolvedName,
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

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = resolvedName.ifBlank { if (isRtl) "مستخدم مدار" else "Madar User" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = resolvedEmail.ifBlank { if (isRtl) "بريد غير متوفر" else "No email" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (accountSnapshot.isEmailVerified) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    }
                                ) {
                                    Text(
                                        text = if (accountSnapshot.isEmailVerified) {
                                            if (isRtl) "بريد إلكتروني موثّق" else "Verified Email"
                                        } else {
                                            if (isRtl) "يتطلب التحقق بالبريد عند التعديل" else "Email Verification Available"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (accountSnapshot.isEmailVerified) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider()

                        Text(
                            text = if (isRtl) "معلومات حساب المستخدم الكاملة" else "Full Account Details",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        AccountDetailRow(
                            icon = Icons.Filled.Badge,
                            label = if (isRtl) "معرّف الحساب (UID)" else "Account ID (UID)",
                            value = accountSnapshot.uid.ifBlank { "-" }
                        )
                        AccountDetailRow(
                            icon = Icons.Filled.Email,
                            label = if (isRtl) "البريد الإلكتروني المسجّل" else "Registered Email",
                            value = resolvedEmail.ifBlank { "-" }
                        )
                        AccountDetailRow(
                            icon = Icons.Filled.Security,
                            label = if (isRtl) "طريقة المصادقة" else "Sign-In Provider",
                            value = formatProviderLabels(accountSnapshot.providerIds, isRtl)
                        )
                        AccountDetailRow(
                            icon = Icons.Filled.Schedule,
                            label = if (isRtl) "تاريخ إنشاء الحساب" else "Account Created",
                            value = formatEpochTimestamp(accountSnapshot.createdAtEpochMs, isRtl)
                        )
                        AccountDetailRow(
                            icon = Icons.Filled.VerifiedUser,
                            label = if (isRtl) "آخر تسجيل دخول" else "Last Sign-In",
                            value = formatEpochTimestamp(accountSnapshot.lastSignInAtEpochMs, isRtl)
                        )
                        AccountDetailRow(
                            icon = Icons.Filled.Person,
                            label = if (isRtl) "المدينة / النبذة" else "Location & Bio",
                            value = listOfNotNull(
                                accountProfile?.location?.takeIf { it.isNotBlank() },
                                accountProfile?.bio?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ").ifBlank {
                                if (isRtl) "لم تُضف بعد" else "Not set yet"
                            }
                        )
                        AccountDetailRow(
                            icon = Icons.Filled.CheckCircle,
                            label = if (isRtl) "الإحصائيات وحالة الجلسة" else "Stats & Session",
                            value = if (isRtl) {
                                "المنشورات: ${userSubmissions.size} • المحفوظات: $savedCount • المشاركات: $totalSharesCount • " +
                                    if (hasSavedSessionToken) "جلسة محلية مشفرة" else "جلسة نشطة"
                            } else {
                                "Posts: ${userSubmissions.size} • Saved: $savedCount • Shares: $totalSharesCount • " +
                                    if (hasSavedSessionToken) "Encrypted local token" else "Active session"
                            }
                        )
                    }
                }

                // Section 1: Account Profile Editor gated by Registered Email Verification Code
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (accountState.isProfileEditUnlocked) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_profile_edit_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (accountState.isProfileEditUnlocked) Icons.Filled.MarkEmailRead else Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (accountState.isProfileEditUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = if (isRtl) "تعديل بيانات الحساب (يتطلب رمز تحقق)" else "Edit Account Details (Email Code Required)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (!accountState.isProfileEditUnlocked) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (isRtl) {
                                            "لحماية حسابك، يجب طلب رمز تحقق إلى بريدك الإلكتروني المسجّل ($resolvedEmail) وتأكيده قبل فتح تعديل المعلومات والملفات."
                                        } else {
                                            "To protect your account, request a verification code to your registered email ($resolvedEmail) and confirm it before editing profile info."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )

                                    OutlinedButton(
                                        onClick = onRequestProfileEditEmailCode,
                                        enabled = !accountState.isSendingProfileEditEmailCode &&
                                            !accountState.isVerifyingProfileEditCode &&
                                            resolvedEmail.isNotBlank(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("request_profile_email_code_button")
                                    ) {
                                        if (accountState.isSendingProfileEditEmailCode) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(if (isRtl) "جاري إرسال الرمز..." else "Sending code...")
                                        } else {
                                            Icon(imageVector = Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (isRtl) "طلب رمز تحقق عبر البريد المسجّل" else "Request Verification Code to Email",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    if (!accountState.profileEditEmailSentTo.isNullOrBlank()) {
                                        Text(
                                            text = if (isRtl) {
                                                "تم إرسال رمز/رابط التحقق إلى: ${accountState.profileEditEmailSentTo}"
                                            } else {
                                                "Verification code/link sent to: ${accountState.profileEditEmailSentTo}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    OutlinedTextField(
                                        value = emailVerificationCodeInput,
                                        onValueChange = { emailVerificationCodeInput = it },
                                        label = {
                                            Text(
                                                if (isRtl) "أدخل رمز أو رابط التحقق المرسل لبريدك" else "Enter email verification code or link"
                                            )
                                        },
                                        singleLine = true,
                                        colors = textFieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("profile_email_code_input")
                                    )

                                    Button(
                                        onClick = { onVerifyProfileEditEmailCode(emailVerificationCodeInput) },
                                        enabled = !accountState.isVerifyingProfileEditCode &&
                                            emailVerificationCodeInput.trim().isNotEmpty(),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("verify_profile_email_code_button")
                                    ) {
                                        if (accountState.isVerifyingProfileEditCode) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(if (isRtl) "جاري التحقق..." else "Verifying...")
                                        } else {
                                            Icon(imageVector = Icons.Filled.MarkEmailRead, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (isRtl) "تأكيد الرمز وفتح التعديل" else "Confirm Code & Unlock Editing",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            if (!accountState.profileEditVerificationError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = accountState.profileEditVerificationError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isRtl) {
                                            "تم تأكيد البريد الإلكتروني بنجاح — يمكنك تعديل بياناتك وحفظها الآن."
                                        } else {
                                            "Registered email verified — you can edit and save your details now."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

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
                                            modifier = Modifier.size(32.dp)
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
            }

            // Section 3: App Wipe Protection & Local Session Cleanup
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("local_session_wipe_card")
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
                            imageVector = Icons.Filled.CleaningServices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = if (isRtl) "حماية مسح التطبيق والجلسات" else "App Wipe & Session Protection",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (isRtl) {
                            "عند مسح التطبيق أو إلغاء تثبيته تُمسح جميع الجلسات والحسابات المسجلة سابقاً تلقائياً دون استعادة من النسخ الاحتياطي. يمكنك أيضاً مسحها من هذا الجهاز فوراً."
                        } else {
                            "When the app is wiped or uninstalled, all previously registered sessions and accounts are erased automatically with cloud backup disabled. You can also clear them immediately here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showWipeLocalSessionsConfirm = true },
                        enabled = !accountState.isWipingAllLocalSessions &&
                            accountState.deletionStep == AccountDeletionStep.IDLE,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("wipe_local_sessions_button")
                    ) {
                        if (accountState.isWipingAllLocalSessions) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isRtl) "جاري مسح الجلسات..." else "Clearing sessions...")
                        } else {
                            Icon(imageVector = Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRtl) "مسح كل الجلسات والحسابات من الجهاز الآن" else "Erase All Sessions & Accounts from Device",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (isSignedIn) {
                HorizontalDivider()

                // Section 4: Danger Zone - Permanent Account Deletion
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

    if (showWipeLocalSessionsConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeLocalSessionsConfirm = false },
            title = {
                Text(if (isRtl) "مسح كل الجلسات والحسابات المسجلة؟" else "Erase All Saved Sessions?")
            },
            text = {
                Text(
                    if (isRtl) {
                        "سيتم تسجيل الخروج فوراً ومسح كافة رموز الجلسة وبيانات الاعتماد المحفوظة وملفات التخزين المؤقت من هذا الجهاز."
                    } else {
                        "This immediately signs out, clears all stored session tokens, saved credentials, and local cached app files on this device."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWipeLocalSessionsConfirm = false
                        onWipeAllLocalSessions()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (isRtl) "مسح الآن" else "Erase Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeLocalSessionsConfirm = false }) {
                    Text(if (isRtl) "إلغاء" else "Cancel")
                }
            }
        )
    }

    if (showDeleteAccountDialog && isSignedIn) {
        PermanentAccountDeletionDialog(
            language = language,
            userEmail = resolvedEmail,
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

@Composable
private fun AccountDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun formatEpochTimestamp(epochMs: Long?, isRtl: Boolean): String {
    if (epochMs == null || epochMs <= 0L) {
        return if (isRtl) "غير متوفر" else "Unavailable"
    }
    val locale = if (isRtl) Locale("ar") else Locale.ENGLISH
    return SimpleDateFormat("yyyy-MM-dd HH:mm", locale).format(Date(epochMs))
}

private fun formatProviderLabels(providerIds: List<String>, isRtl: Boolean): String {
    if (providerIds.isEmpty()) return if (isRtl) "جلسة محلية" else "Local Session"
    return providerIds.joinToString(" • ") { id ->
        when (id) {
            "google.com" -> "Google"
            "password" -> if (isRtl) "البريد وكلمة المرور" else "Email & Password"
            else -> id
        }
    }
}
