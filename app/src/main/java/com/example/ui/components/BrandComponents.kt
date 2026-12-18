package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.annotation.DrawableRes
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import com.example.R
import com.example.model.AppStrings
import com.example.model.ContentType
import com.example.model.GlobalLanguage
import com.example.model.MediaContentItem
import com.example.model.SocialPlatform
import com.example.news.NewsPublisherSource
import com.example.sharing.SocialShareManager
import com.example.ui.theme.AmberGold
import com.example.ui.theme.FacebookBlue
import com.example.ui.theme.InstagramAmber
import com.example.ui.theme.InstagramRose
import com.example.ui.theme.TikTokAccent
import com.example.ui.theme.TikTokInk
import com.example.ui.theme.TwitterXInk

@Composable
fun MadarMediaImage(
    localMediaPath: String?,
    @DrawableRes fallbackRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val localFile = remember(localMediaPath) {
        localMediaPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }
    if (localFile != null) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(localFile)
                .crossfade(true)
                .build(),
            placeholder = painterResource(id = fallbackRes),
            error = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

@Composable
fun MadarWordmarkLogo(
    contentDescription: String = "Madar",
    cornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = Color(0xFF060D18),
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f)),
        modifier = modifier.aspectRatio(701f / 259f)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_madar_wordmark_banner),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MadarTopHeader(
    title: String,
    subtitle: String,
    language: GlobalLanguage,
    isDark: Boolean,
    onLanguageSelected: (GlobalLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    isSignedIn: Boolean = true,
    userAvatarPath: String? = null,
    onUserProfileClick: (() -> Unit)? = null,
    onSignOutClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showLanguageSheet by remember { mutableStateOf(false) }
    val strings = AppStrings.of(language)
    val context = LocalContext.current
    val avatarFile = remember(userAvatarPath) {
        userAvatarPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("top_header_brand_icon")
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_madar_cosmos),
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        MadarWordmarkLogo(
                            contentDescription = title,
                            cornerRadius = 9.dp,
                            modifier = Modifier
                                .widthIn(max = 108.dp)
                                .fillMaxWidth()
                                .testTag("top_header_wordmark")
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (onSignOutClick != null) {
                        IconButton(
                            onClick = onSignOutClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag(if (isSignedIn) "sign_out_button" else "header_sign_in_button")
                        ) {
                            Icon(
                                imageVector = if (isSignedIn) Icons.AutoMirrored.Filled.Logout else Icons.Filled.Login,
                                contentDescription = if (isSignedIn) {
                                    if (language.isRtl) "تسجيل الخروج" else "Sign out"
                                } else {
                                    if (language.isRtl) "تسجيل الدخول" else "Sign in"
                                },
                                tint = if (isSignedIn) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onUserProfileClick != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onUserProfileClick)
                            .testTag("user_profile_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (avatarFile != null) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context).data(avatarFile).build(),
                                    contentDescription = if (language.isRtl) "ملف مستخدم" else "User profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AccountCircle,
                                    contentDescription = if (language.isRtl) "ملف مستخدم" else "User profile",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (language.isRtl) "مستخدم" else "User",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { showLanguageSheet = true }
                        .testTag("language_selector_button")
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
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    if (showLanguageSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLanguageSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.languageDialogTitle,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showLanguageSheet = false }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close"
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(GlobalLanguage.entries, key = { it.code }) { lang ->
                        val isSelected = lang == language
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showLanguageSheet = false
                                    onLanguageSelected(lang)
                                }
                                .testTag("lang_option_${lang.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        Text(
                                            text = lang.code.uppercase(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = lang.nativeLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (lang.isRtl) {
                                        Text(
                                            text = "RTL",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
fun ContentTypeBadge(
    type: ContentType,
    language: GlobalLanguage,
    modifier: Modifier = Modifier
) {
    val strings = AppStrings.of(language)
    val (label, icon, containerColor, contentColor) = when (type) {
        ContentType.VIDEO -> Quadruple(
            strings.filterVideos,
            Icons.Filled.Movie,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        ContentType.ITEM -> Quadruple(
            strings.filterItems,
            Icons.AutoMirrored.Filled.Article,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        ContentType.IMAGE -> Quadruple(
            strings.filterImages,
            Icons.Filled.Image,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        ContentType.ALL -> Quadruple(
            strings.filterAll,
            Icons.Filled.Public,
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.onSurface
        )
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

fun SocialPlatform.brandColor(): Color = when (this) {
    SocialPlatform.FACEBOOK -> FacebookBlue
    SocialPlatform.TIKTOK -> TikTokInk
    SocialPlatform.INSTAGRAM -> InstagramRose
    SocialPlatform.TWITTER -> TwitterXInk
}

fun SocialPlatform.surfaceTintColor(isDark: Boolean): Color = when (this) {
    SocialPlatform.FACEBOOK -> if (isDark) Color(0xFF60A5FA) else FacebookBlue
    SocialPlatform.TIKTOK -> if (isDark) Color(0xFF25F4EE) else TikTokInk
    SocialPlatform.INSTAGRAM -> if (isDark) Color(0xFFFF6B9E) else InstagramRose
    SocialPlatform.TWITTER -> if (isDark) Color(0xFFF1F5F9) else TwitterXInk
}

fun SocialPlatform.brandIcon(): ImageVector = when (this) {
    SocialPlatform.FACEBOOK -> Icons.Filled.ThumbUp
    SocialPlatform.TIKTOK -> Icons.Filled.MusicNote
    SocialPlatform.INSTAGRAM -> Icons.Filled.PhotoCamera
    SocialPlatform.TWITTER -> Icons.Filled.Tag
}

@Composable
fun PlatformQuickButtonsRow(
    language: GlobalLanguage,
    onPlatformClick: (SocialPlatform) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SocialPlatform.entries.forEach { platform ->
            PlatformPillButton(
                platform = platform,
                language = language,
                onClick = { onPlatformClick(platform) }
            )
        }
    }
}

@Composable
fun PlatformPillButton(
    platform: SocialPlatform,
    language: GlobalLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgBrush = when (platform) {
        SocialPlatform.INSTAGRAM -> Brush.horizontalGradient(listOf(InstagramRose, InstagramAmber))
        SocialPlatform.TIKTOK -> Brush.horizontalGradient(listOf(TikTokInk, TikTokAccent))
        SocialPlatform.FACEBOOK -> Brush.horizontalGradient(listOf(FacebookBlue, Color(0xFF0C5DC7)))
        SocialPlatform.TWITTER -> Brush.horizontalGradient(listOf(TwitterXInk, Color(0xFF283340)))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(bgBrush)
            .clickable(onClick = onClick)
            .testTag("share_platform_${platform.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = platform.brandIcon(),
                contentDescription = platform.label(language),
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = platform.label(language),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectShareBottomSheet(
    item: MediaContentItem,
    language: GlobalLanguage,
    onDismiss: () -> Unit,
    onShareToPlatform: (SocialPlatform, String) -> Unit,
    onShareViaWebLink: (SocialPlatform, String) -> Unit = { _, _ -> },
    onQueueBackgroundPublish: (SocialPlatform, String) -> Unit = { _, _ -> },
    onShareToNewsPlatform: (NewsPublisherSource, String) -> Unit = { _, _ -> },
    onShareSystem: (String) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    val isArabic = language == GlobalLanguage.ARABIC
    val strings = AppStrings.of(language)
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedPlatform by remember { mutableStateOf(SocialPlatform.INSTAGRAM) }
    var includeBilingual by remember { mutableStateOf(true) }
    var captionText by remember(item.id, selectedPlatform, language, includeBilingual) {
        mutableStateOf(
            SocialShareManager.formatCaptionForPlatform(
                item = item,
                platform = selectedPlatform,
                language = language,
                includeBilingualBridge = includeBilingual
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.shareSheetTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.shareSheetSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_share_sheet")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = if (isArabic) "إغلاق" else "Close"
                    )
                }
            }

            // Preview miniature card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MadarMediaImage(
                        localMediaPath = item.localMediaPath,
                        fallbackRes = item.imageRes,
                        contentDescription = item.title.get(language),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        ContentTypeBadge(type = item.type, language = language)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.title.get(language),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Text(
                text = if (isArabic) "اختر المنصة لتخصيص الصيغة:" else "Optimize format for platform:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SocialPlatform.entries.forEach { platform ->
                    val selected = platform == selectedPlatform
                    FilterChip(
                        selected = selected,
                        onClick = { selectedPlatform = platform },
                        label = { Text(platform.label(isArabic)) },
                        leadingIcon = {
                            Icon(
                                imageVector = platform.brandIcon(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            iconColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = platform.brandColor(),
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        modifier = Modifier.testTag("sheet_chip_${platform.id}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "جسر الفهم العالمي (ملخص ثنائي اللغة)" else "Global Bridge (Bilingual Summary)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (isArabic) "يضيف ترجمة سريعة لزيادة الوصول الدولي" else "Adds a second language line for global reach",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = includeBilingual,
                    onCheckedChange = { includeBilingual = it },
                    modifier = Modifier.testTag("bilingual_bridge_switch")
                )
            }

            OutlinedTextField(
                value = captionText,
                onValueChange = { captionText = it },
                label = {
                    Text(
                        if (isArabic) {
                            "نص المشاركة المخصّص (${selectedPlatform.labelAr})"
                        } else {
                            "Custom Post Caption (${selectedPlatform.labelEn})"
                        }
                    )
                },
                supportingText = {
                    val count = captionText.length
                    val limitNote = if (selectedPlatform == SocialPlatform.TWITTER) " / 280" else ""
                    Text(if (isArabic) "عدد الأحرف: $count$limitNote" else "Characters: $count$limitNote")
                },
                minLines = 4,
                maxLines = 7,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_caption_input")
            )

            // Direct publish action buttons for all 4 platforms
            Text(
                text = strings.oneTapPublish,
                style = MaterialTheme.typography.labelLarge
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DirectPlatformActionButton(
                        platform = SocialPlatform.FACEBOOK,
                        isArabic = isArabic,
                        isInstalled = SocialShareManager.isAppInstalled(context, SocialPlatform.FACEBOOK),
                        onClick = { onShareToPlatform(SocialPlatform.FACEBOOK, captionText) },
                        modifier = Modifier.weight(1f)
                    )
                    DirectPlatformActionButton(
                        platform = SocialPlatform.TIKTOK,
                        isArabic = isArabic,
                        isInstalled = SocialShareManager.isAppInstalled(context, SocialPlatform.TIKTOK),
                        onClick = { onShareToPlatform(SocialPlatform.TIKTOK, captionText) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DirectPlatformActionButton(
                        platform = SocialPlatform.INSTAGRAM,
                        isArabic = isArabic,
                        isInstalled = SocialShareManager.isAppInstalled(context, SocialPlatform.INSTAGRAM),
                        onClick = { onShareToPlatform(SocialPlatform.INSTAGRAM, captionText) },
                        modifier = Modifier.weight(1f)
                    )
                    DirectPlatformActionButton(
                        platform = SocialPlatform.TWITTER,
                        isArabic = isArabic,
                        isInstalled = SocialShareManager.isAppInstalled(context, SocialPlatform.TWITTER),
                        onClick = { onShareToPlatform(SocialPlatform.TWITTER, captionText) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            NewsPlatformsQuickPublishRow(
                language = language,
                onSelectSource = { newsSource ->
                    onShareToNewsPlatform(newsSource, captionText)
                }
            )

            OutlinedButton(
                onClick = { onShareViaWebLink(selectedPlatform, captionText) },
                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("direct_web_share_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isArabic) {
                        "فتح رابط النشر المباشر على ${selectedPlatform.labelAr}"
                    } else {
                        "Open ${selectedPlatform.labelEn} Direct Web Link"
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = { onQueueBackgroundPublish(selectedPlatform, captionText) },
                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("sheet_queue_async_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ScheduleSend,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isArabic) {
                        "جدولة النشر التلقائي بالخلفية (${selectedPlatform.labelAr})"
                    } else {
                        "Queue Async Background Publish (${selectedPlatform.labelEn})"
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onCopyMessage(captionText) },
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_caption_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.copyText)
                }

                Button(
                    onClick = { onShareSystem(captionText) },
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("system_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.moreApps)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun DirectPlatformActionButton(
    platform: SocialPlatform,
    isArabic: Boolean,
    isInstalled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = platform.brandColor(),
            contentColor = Color.White
        ),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("direct_publish_${platform.id}")
    ) {
        Icon(
            imageVector = platform.brandIcon(),
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = platform.label(isArabic),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = if (isInstalled) {
                    if (isArabic) "تطبيق جاهز" else "App ready"
                } else {
                    if (isArabic) "مشاركة ذكية" else "Smart share"
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.96f),
                maxLines = 1
            )
        }
    }
}

@Composable
fun LikeActionPill(
    isLiked: Boolean,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isLiked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = "Like",
                tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = if (isLiked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
