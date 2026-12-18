package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.auth.LocalAuthSession
import com.example.data.AccountProfile
import com.example.data.AccountUserMetadataSnapshot
import com.example.model.GlobalLanguage
import com.example.sharing.SocialShareManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    language: GlobalLanguage,
    isSignedIn: Boolean,
    userEmail: String,
    defaultDisplayName: String,
    accountProfile: AccountProfile?,
    accountSnapshot: AccountUserMetadataSnapshot,
    savedSession: LocalAuthSession?,
    onSignInClick: () -> Unit,
    onCreateAccountClick: () -> Unit,
    onSecureSignOutClick: () -> Unit,
    onOpenEditProfileClick: () -> Unit,
    onOpenDeleteAccountClick: () -> Unit,
    onCopyUid: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isRtl = language.isRtl
    val context = LocalContext.current

    val resolvedEmail = accountSnapshot.email.ifBlank {
        savedSession?.email.orEmpty().ifBlank { userEmail }
    }
    val resolvedName = accountProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: accountSnapshot.authDisplayName.takeIf { it.isNotBlank() }
        ?: savedSession?.displayName?.takeIf { it.isNotBlank() }
        ?: defaultDisplayName.takeIf { it.isNotBlank() }
        ?: resolvedEmail.substringBefore("@").takeIf { it.isNotBlank() }
        ?: if (isRtl) "مستخدم ضيف" else "Guest User"

    val avatarPath = accountProfile?.avatarPath?.takeIf { it.isNotBlank() && File(it).exists() }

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
            // 1. Hero Identity Card with User Name & Primary Status
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = 1.2.dp,
                    color = if (isSignedIn) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_identity_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                avatarPath != null -> AsyncImage(
                                    model = ImageRequest.Builder(context).data(File(avatarPath)).build(),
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
                                    contentDescription = resolvedName,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSignedIn) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                }
                            ) {
                                Text(
                                    text = if (isSignedIn) {
                                        if (isRtl) "جلسة حساب نشطة" else "ACTIVE SESSION"
                                    } else {
                                        if (isRtl) "لا توجد جلسة نشطة" else "GUEST • SIGNED OUT"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSignedIn) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            Text(
                                text = resolvedName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("profile_user_name")
                            )

                            Text(
                                text = if (isSignedIn) {
                                    resolvedEmail.ifBlank { if (isRtl) "حساب مدار النشط" else "Active Madar Account" }
                                } else {
                                    if (isRtl) "سجّل الدخول لعرض كامل بياناتك وإدارة الجلسات" else "Sign in to view full account data & sessions"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (isSignedIn && (!accountProfile?.bio.isNullOrBlank() || !accountProfile?.location.isNullOrBlank())) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                accountProfile?.location?.takeIf { it.isNotBlank() }?.let { loc ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = loc,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                accountProfile?.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                                    Text(
                                        text = bio,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Primary Account & Session Actions Panel (Sign In, Create Account, Edit, Secure Sign Out)
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_actions_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isRtl) "إجراءات الحساب والجلسة" else "Account & Session Actions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (!isSignedIn) {
                        Button(
                            onClick = onSignInClick,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("profile_sign_in_button")
                        ) {
                            Icon(imageVector = Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRtl) "تسجيل الدخول" else "Sign In",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onCreateAccountClick,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("profile_create_account_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PersonAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRtl) "إنشاء حساب جديد" else "Create New Account",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenEditProfileClick,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_edit_button")
                            ) {
                                Icon(imageVector = Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isRtl) "تعديل البيانات" else "Edit Profile",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            OutlinedButton(
                                onClick = onSignInClick,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_sign_in_button")
                            ) {
                                Icon(imageVector = Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isRtl) "تبديل الحساب" else "Switch Account",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onCreateAccountClick,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_create_account_button")
                        ) {
                            Icon(imageVector = Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRtl) "إنشاء حساب جديد" else "Create New Account",
                                fontWeight = FontWeight.Bold
                            )
                        }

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
                                .testTag("profile_secure_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRtl) "تسجيل الخروج بأمان" else "Secure Sign Out",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. Full Account Information Ledger
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_account_details_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isRtl) "بيانات الحساب التفصيلية" else "Complete Account Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    ProfileDetailLedgerRow(
                        icon = Icons.Filled.Person,
                        label = if (isRtl) "اسم المستخدم" else "Display Name",
                        value = resolvedName
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ProfileDetailLedgerRow(
                        icon = Icons.Filled.Email,
                        label = if (isRtl) "البريد الإلكتروني" else "Registered Email",
                        value = resolvedEmail.ifBlank { if (isRtl) "غير مسجل" else "Not signed in" }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    val uidValue = accountSnapshot.uid.ifBlank { savedSession?.uid.orEmpty() }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Badge,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isRtl) "معرّف الحساب (UID)" else "Account ID (UID)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = uidValue.ifBlank { "—" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (uidValue.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    SocialShareManager.copyToClipboard(context, "Madar UID", uidValue)
                                    onCopyUid(uidValue)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = if (isRtl) "نسخ معرّف الحساب" else "Copy UID",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ProfileDetailLedgerRow(
                        icon = Icons.Filled.Security,
                        label = if (isRtl) "مزوّد المصادقة" else "Authentication Provider",
                        value = if (isSignedIn) {
                            formatAuthProviders(accountSnapshot.providerIds, isRtl)
                        } else {
                            if (isRtl) "غير متصل" else "None (Guest)"
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ProfileDetailLedgerRow(
                        icon = Icons.Filled.CheckCircle,
                        label = if (isRtl) "حالة توثيق البريد" else "Email Verification",
                        value = when {
                            !isSignedIn -> if (isRtl) "غير متاح" else "Unavailable"
                            accountSnapshot.isEmailVerified -> if (isRtl) "موثّق بنجاح" else "Verified"
                            else -> if (isRtl) "يتطلب التوثيق عند التعديل" else "Verification required on edit"
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ProfileDetailLedgerRow(
                        icon = Icons.Filled.Schedule,
                        label = if (isRtl) "تاريخ إنشاء الحساب" else "Account Created",
                        value = formatTimestamp(accountSnapshot.createdAtEpochMs, isRtl)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ProfileDetailLedgerRow(
                        icon = Icons.Filled.VerifiedUser,
                        label = if (isRtl) "آخر تسجيل دخول" else "Last Sign-In",
                        value = formatTimestamp(
                            accountSnapshot.lastSignInAtEpochMs ?: savedSession?.authenticatedAtEpochMs,
                            isRtl
                        )
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ProfileDetailLedgerRow(
                        icon = Icons.Filled.Key,
                        label = if (isRtl) "تشفير الجلسة المحلية" else "Local Session Encryption",
                        value = if (savedSession?.isActive == true) {
                            if (isRtl) "AES-256-GCM نشط ومؤمّن" else "AES-256-GCM active & secured"
                        } else {
                            if (isRtl) "لا يوجد رمز مخزّن محلياً" else "No local session token stored"
                        },
                        isMono = false
                    )
                }
            }

            // 4. Permanent Account Deletion Danger Action (only when signed in)
            if (isSignedIn) {
                OutlinedButton(
                    onClick = onOpenDeleteAccountClick,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("open_delete_account_dialog_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRtl) "حذف الحساب وجميع البيانات نهائياً" else "Permanently Delete Account & Data",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ProfileDetailLedgerRow(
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
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun formatAuthProviders(providers: List<String>, isRtl: Boolean): String {
    if (providers.isEmpty()) return if (isRtl) "حساب مدار النشط" else "Active Madar Account"
    return providers.joinToString(" • ") { id ->
        when {
            "google" in id -> "Google"
            "password" in id -> if (isRtl) "البريد وكلمة المرور" else "Email & Password"
            "emailLink" in id -> if (isRtl) "رابط البريد الإلكتروني" else "Email Link"
            else -> id
        }
    }
}

private fun formatTimestamp(epochMs: Long?, isRtl: Boolean): String {
    if (epochMs == null || epochMs <= 0L) return if (isRtl) "غير متوفر" else "Unavailable"
    val locale = if (isRtl) Locale("ar") else Locale.US
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm", locale).format(Date(epochMs))
    }.getOrDefault("—")
}
