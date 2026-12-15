package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CoverTemplateOption
import com.example.data.SubmissionInput
import com.example.model.AppStrings
import com.example.model.ContentType
import com.example.model.GlobalLanguage
import com.example.model.TopicCategory

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubmitContentBottomSheet(
    language: GlobalLanguage,
    defaultAuthorName: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (SubmissionInput) -> Unit
) {
    val isArabic = language == GlobalLanguage.ARABIC
    val strings = AppStrings.of(language)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedType by remember { mutableStateOf(ContentType.VIDEO) }
    var selectedCategory by remember { mutableStateOf(TopicCategory.CULTURE) }
    var selectedTemplate by remember { mutableStateOf(CoverTemplateOption.HERO_GLOBAL) }
    var title by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var fullStory by remember { mutableStateOf("") }
    var culturalInsight by remember { mutableStateOf("") }
    var authorName by remember { mutableStateOf(defaultAuthorName.ifBlank { if (isArabic) "مبدع مدار" else "Madar Creator" }) }
    var location by remember { mutableStateOf(if (isArabic) "القاهرة • الرياض • دبي" else "Global Community") }
    var durationSeconds by remember { mutableFloatStateOf(75f) }
    var readMinutes by remember { mutableFloatStateOf(4f) }
    var newTagInput by remember { mutableStateOf("") }
    val hashtags = remember {
        mutableStateListOf("#مدار", "#GlobalUnderstanding", "#CultureConnect")
    }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.80f),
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
                        text = if (isArabic) "إرسال محتوى جديد إلى Madar" else "Submit New Content to Madar",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (isArabic) {
                            "أضف فيديو أو مقالاً أو صورة وسيتم حفظها ومزامنتها تلقائياً"
                        } else {
                            "Publish a video, story item, or photo with automatic cloud sync"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("close_submit_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = if (isArabic) "إغلاق" else "Close"
                    )
                }
            }

            // Smart Sample Fill Button
            OutlinedButton(
                onClick = {
                    localValidationError = null
                    if (isArabic) {
                        title = "ليالي الفنون الرقمية: التقاء الخط العربي بالتصميم التفاعلي"
                        summary = "تجربة بصرية تفاعلية تستعرض كيف يبتكر الشباب جسوراً بصرية حديثة بين التراث والتقنية."
                        fullStory = "في ورش عمل مفتوحة عبر عدة مدن، يجتمع المصممون لدمج الخط العربي والزخارف الهندسية مع الإضاءة التفاعلية والموسيقى الحيّة لإنتاج أعمال ملهمة تشارَك مع العالم."
                        culturalInsight = "القصص التي تمزج التراث بالابتكار الحديث تحصد أعلى تفاعل عالمي."
                        location = "الرياض • الدوحة • لندن"
                    } else {
                        title = "Digital Calligraphy Nights: Where Heritage Meets Motion"
                        summary = "An interactive showcase uniting classic geometric art with contemporary digital projection."
                        fullStory = "Creators across regional cultural hubs collaborate in open studios to transform timeless scripts into living interactive installations shared worldwide."
                        culturalInsight = "Blending heritage craft with modern tech drives strong cross-cultural dialogue."
                        location = "Amman • Cairo • Barcelona"
                    }
                },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_smart_fill_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isArabic) "تعبئة نموذج جاهز للتجربة السريعة" else "Quick-Fill Inspiration Template")
            }

            // Content Type Selector
            Text(
                text = if (isArabic) "نوع المحتوى:" else "Content Format:",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(ContentType.VIDEO, ContentType.ITEM, ContentType.IMAGE).forEach { type ->
                    val label = when (type) {
                        ContentType.VIDEO -> strings.filterVideos
                        ContentType.ITEM -> strings.filterItems
                        ContentType.IMAGE -> strings.filterImages
                        ContentType.ALL -> strings.filterAll
                    }
                    val icon = when (type) {
                        ContentType.VIDEO -> Icons.Filled.Movie
                        ContentType.ITEM -> Icons.AutoMirrored.Filled.Article
                        else -> Icons.Filled.Image
                    }
                    val selected = selectedType == type
                    FilterChip(
                        selected = selected,
                        onClick = { selectedType = type },
                        leadingIcon = {
                            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(label, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("submit_type_${type.name.lowercase()}")
                    )
                }
            }

            // Topic Category Selector
            Text(
                text = if (isArabic) "التصنيف الموضوعي:" else "Topic Category:",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TopicCategory.CULTURE,
                    TopicCategory.INNOVATION,
                    TopicCategory.NATURE,
                    TopicCategory.COMMUNITY
                ).forEach { cat ->
                    val label = when (cat) {
                        TopicCategory.CULTURE -> strings.topicCulture
                        TopicCategory.INNOVATION -> strings.topicInnovation
                        TopicCategory.NATURE -> strings.topicNature
                        TopicCategory.COMMUNITY -> strings.topicCommunity
                        TopicCategory.ALL -> strings.topicAll
                    }
                    val selected = selectedCategory == cat
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = cat },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.testTag("submit_category_${cat.name.lowercase()}")
                    )
                }
            }

            // Visual Cover Template Picker
            Text(
                text = if (isArabic) "الغلاف البصري:" else "Visual Cover Scene:",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CoverTemplateOption.entries.forEach { option ->
                    val isSelected = selectedTemplate == option
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .width(126.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedTemplate = option }
                            .testTag("submit_cover_${option.key}")
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = option.drawableRes),
                                    contentDescription = option.labelEn,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (isArabic) option.labelAr else option.labelEn,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Duration or Read-Time Slider
            if (selectedType == ContentType.VIDEO) {
                val secs = durationSeconds.toInt()
                Text(
                    text = if (isArabic) "مدة الفيديو: ${secs / 60}:${String.format("%02d", secs % 60)}" else "Video Duration: ${secs / 60}:${String.format("%02d", secs % 60)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = durationSeconds,
                    onValueChange = { durationSeconds = it },
                    valueRange = 15f..300f
                )
            } else if (selectedType == ContentType.ITEM) {
                val mins = readMinutes.toInt()
                Text(
                    text = if (isArabic) "مدة القراءة المقدّرة: $mins دقائق" else "Estimated Read Time: $mins min",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = readMinutes,
                    onValueChange = { readMinutes = it },
                    valueRange = 1f..20f
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 140) title = it
                    localValidationError = null
                },
                label = { Text(if (isArabic) "العنوان الرئيسي (3 - 140 حرف)" else "Headline (3 - 140 chars)") },
                supportingText = { Text("${title.trim().length} / 140") },
                singleLine = true,
                colors = textFieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_title_input")
            )

            OutlinedTextField(
                value = summary,
                onValueChange = {
                    if (it.length <= 400) summary = it
                    localValidationError = null
                },
                label = { Text(if (isArabic) "ملخص موجز للبطاقة (5 - 400 حرف)" else "Card Summary (5 - 400 chars)") },
                supportingText = { Text("${summary.trim().length} / 400") },
                minLines = 2,
                maxLines = 4,
                colors = textFieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_summary_input")
            )

            OutlinedTextField(
                value = fullStory,
                onValueChange = {
                    if (it.length <= 2000) fullStory = it
                    localValidationError = null
                },
                label = { Text(if (isArabic) "القصة أو التفاصيل الكاملة (5 - 2000 حرف)" else "Full Story / Details (5 - 2000 chars)") },
                supportingText = { Text("${fullStory.trim().length} / 2000") },
                minLines = 3,
                maxLines = 6,
                colors = textFieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_story_input")
            )

            OutlinedTextField(
                value = culturalInsight,
                onValueChange = { if (it.length <= 300) culturalInsight = it },
                label = { Text(if (isArabic) "رؤية أو ملاحظة ثقافية (اختياري)" else "Cultural Insight Note (Optional)") },
                singleLine = true,
                colors = textFieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_insight_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = authorName,
                    onValueChange = { if (it.length <= 80) authorName = it },
                    label = { Text(if (isArabic) "اسم الناشر" else "Author") },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("submit_author_input")
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { if (it.length <= 80) location = it },
                    label = { Text(if (isArabic) "المدينة / الموقع" else "Location") },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("submit_location_input")
                )
            }

            // Interactive Hashtags Manager
            Text(
                text = if (isArabic) "الوسوم التفاعلية (${hashtags.size}/10):" else "Interactive Hashtags (${hashtags.size}/10):",
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                hashtags.forEach { tag ->
                    InputChip(
                        selected = true,
                        onClick = { if (hashtags.size > 1) hashtags.remove(tag) },
                        label = { Text(tag) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove $tag",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newTagInput,
                    onValueChange = { if (it.length <= 35) newTagInput = it },
                    placeholder = { Text(if (isArabic) "أضف وسماً مثل #إبداع" else "Add hashtag e.g. #Creativity") },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("submit_hashtag_input")
                )
                OutlinedButton(
                    onClick = {
                        val cleaned = newTagInput.trim().replace(" ", "_")
                        if (cleaned.isNotEmpty() && hashtags.size < 10) {
                            val formatted = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
                            if (formatted !in hashtags) hashtags.add(formatted)
                            newTagInput = ""
                        }
                    },
                    enabled = newTagInput.isNotBlank() && hashtags.size < 10,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = "Add Tag")
                }
            }

            val displayError = localValidationError ?: errorMessage
            if (displayError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val t = title.trim()
                    val s = summary.trim()
                    val f = fullStory.trim()
                    val a = authorName.trim()
                    val l = location.trim()
                    when {
                        t.length < 3 -> localValidationError =
                            if (isArabic) "يرجى إدخال عنوان من 3 أحرف على الأقل" else "Title must be at least 3 characters"
                        s.length < 5 -> localValidationError =
                            if (isArabic) "يرجى إدخال ملخص من 5 أحرف على الأقل" else "Summary must be at least 5 characters"
                        f.length < 5 -> localValidationError =
                            if (isArabic) "يرجى إدخال تفاصيل القصة (5 أحرف فأكثر)" else "Story must be at least 5 characters"
                        a.isEmpty() || l.isEmpty() -> localValidationError =
                            if (isArabic) "يرجى إدخال اسم الناشر والموقع" else "Author name and location are required"
                        else -> {
                            localValidationError = null
                            onSubmit(
                                SubmissionInput(
                                    authorName = a,
                                    location = l,
                                    title = t,
                                    summary = s,
                                    fullStory = f,
                                    culturalInsight = culturalInsight.trim(),
                                    contentType = selectedType,
                                    topicCategory = selectedCategory,
                                    templateKey = selectedTemplate.key,
                                    hashtags = hashtags.toList(),
                                    durationSeconds = durationSeconds.toInt(),
                                    readMinutes = readMinutes.toInt()
                                )
                            )
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_content_publish_btn")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(if (isArabic) "جاري الإرسال والمزامنة..." else "Submitting & Syncing...")
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "نشر ومزامنة المحتوى الجديد" else "Publish & Sync New Content",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
