package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignJustify
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.model.ReadingTheme
import com.example.data.model.SummaryFormatConfig
import com.example.data.model.SummaryTextAlign
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.resolveFontFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryFormatSheet(
    fontSizeSp: Float,
    formatConfig: SummaryFormatConfig,
    onFontSizeChange: (Float) -> Unit,
    onFormatConfigChange: (SummaryFormatConfig) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.formatSheetTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = strings.formatSheetSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live Preview Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = formatConfig.contentPaddingDp.dp,
                        vertical = 12.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.formatPreviewLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (formatConfig.showSectionDividers) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    val previewFamily = resolveFontFamily(formatConfig.fontOption, language)
                    val previewAlign = when (formatConfig.textAlignment) {
                        SummaryTextAlign.START -> TextAlign.Start
                        SummaryTextAlign.JUSTIFY -> TextAlign.Justify
                        SummaryTextAlign.CENTER -> TextAlign.Center
                    }
                    Text(
                        text = strings.formatPreviewSample,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = previewFamily,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * formatConfig.lineSpacingMultiplier).sp
                        ),
                        textAlign = previewAlign,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Reading Theme Picker (Night / OLED / Sepia / Light)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.readingThemeTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                ReadingThemePickerRow(
                    selectedTheme = formatConfig.readingTheme,
                    onSelectTheme = { onFormatConfigChange(formatConfig.copy(readingTheme = it)) }
                )
            }

            // Extra Night Dimmer Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                var draftDim by remember(formatConfig.nightDimLevel) {
                    mutableFloatStateOf(formatConfig.nightDimLevel)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Brightness4,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.nightDimLabel, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = if (draftDim < 0.02f) strings.nightDimOff
                        else "${(draftDim * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = draftDim,
                    onValueChange = { draftDim = it.coerceIn(0f, 0.45f) },
                    onValueChangeFinished = {
                        onFormatConfigChange(formatConfig.copy(nightDimLevel = draftDim))
                    },
                    valueRange = 0f..0.45f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("night_dim_slider")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // App-Wide Text Size Scale (85% - 140%)
            AppTextScaleControl(
                appFontScale = formatConfig.appFontScale,
                onScaleChange = { onFormatConfigChange(formatConfig.copy(appFontScale = it)) }
            )

            // Summary Reading Font Size (12sp - 30sp) + Presets
            SummaryFontSizeControl(
                fontSizeSp = fontSizeSp,
                onFontSizeChange = onFontSizeChange
            )

            // 15-Font Gallery Picker (Arabic, Latin, Coptic)
            FontGalleryPicker(
                selectedFont = formatConfig.fontOption,
                onSelectFont = { option ->
                    onFormatConfigChange(
                        formatConfig.copy(
                            fontOption = option,
                            fontFamily = option.legacyFamily
                        )
                    )
                }
            )

            // Line Spacing Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.lineSpacingTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = String.format(java.util.Locale.US, "%.2fx", formatConfig.lineSpacingMultiplier),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(
                        1.42f to strings.spacingCompact,
                        1.68f to strings.spacingBalanced,
                        2.0f to strings.spacingAiry
                    )
                    presets.forEach { (value, label) ->
                        val selected = kotlin.math.abs(formatConfig.lineSpacingMultiplier - value) < 0.08f
                        FilterChip(
                            selected = selected,
                            onClick = { onFormatConfigChange(formatConfig.copy(lineSpacingMultiplier = value)) },
                            label = { Text(label) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            // Paragraph Spacing Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                var draftParagraphSpacing by remember(formatConfig.paragraphSpacingDp) {
                    mutableFloatStateOf(formatConfig.paragraphSpacingDp.toFloat().coerceIn(6f, 20f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.paragraphSpacingTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${draftParagraphSpacing.roundToInt()} dp",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = draftParagraphSpacing,
                    onValueChange = { draftParagraphSpacing = it },
                    onValueChangeFinished = {
                        onFormatConfigChange(formatConfig.copy(paragraphSpacingDp = draftParagraphSpacing.roundToInt()))
                    },
                    valueRange = 6f..20f,
                    steps = 13
                )
            }

            // Text Alignment Chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.textAlignTitle, style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryTextAlign.entries.forEach { align ->
                        val icon = when (align) {
                            SummaryTextAlign.START -> Icons.AutoMirrored.Rounded.FormatAlignLeft
                            SummaryTextAlign.JUSTIFY -> Icons.Rounded.FormatAlignJustify
                            SummaryTextAlign.CENTER -> Icons.Rounded.FormatAlignCenter
                        }
                        FilterChip(
                            selected = formatConfig.textAlignment == align,
                            onClick = { onFormatConfigChange(formatConfig.copy(textAlignment = align)) },
                            label = { Text(strings.textAlignLabel(align), maxLines = 1) },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("align_chip_${align.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            // Side Margins Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.readingMarginsTitle, style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val marginPresets = listOf(
                        12 to strings.marginNarrow,
                        18 to strings.marginNormal,
                        26 to strings.marginWide
                    )
                    marginPresets.forEach { (dpValue, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(formatConfig.contentPaddingDp - dpValue) <= 2,
                            onClick = { onFormatConfigChange(formatConfig.copy(contentPaddingDp = dpValue)) },
                            label = { Text(label) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            // Section Dividers Toggle
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onFormatConfigChange(formatConfig.copy(showSectionDividers = !formatConfig.showSectionDividers))
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.sectionDividersLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = formatConfig.showSectionDividers,
                        onCheckedChange = { onFormatConfigChange(formatConfig.copy(showSectionDividers = it)) },
                        modifier = Modifier.testTag("section_dividers_switch")
                    )
                }
            }

            // Reset button
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reset_format_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.resetFormatBtn)
            }
        }
    }
}

@Composable
fun ReadingThemePickerRow(
    selectedTheme: ReadingTheme,
    onSelectTheme: (ReadingTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ReadingTheme.entries.forEach { theme ->
            val selected = theme == selectedTheme
            val swatchBg = when (theme) {
                ReadingTheme.DARK -> Color(0xFF131922)
                ReadingTheme.AMOLED -> Color(0xFF000000)
                ReadingTheme.SEPIA -> Color(0xFFF4ECD8)
                ReadingTheme.LIGHT -> Color(0xFFFFFFFF)
            }
            val swatchBorder = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            Surface(
                modifier = Modifier
                    .height(48.dp)
                    .testTag("theme_chip_${theme.name.lowercase()}")
                    .clickable { onSelectTheme(theme) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(swatchBg)
                            .border(1.5.dp, swatchBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (theme.isLight) Color(0xFF1A1A1A) else Color(0xFFE5A94C),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                    Text(
                        text = strings.readingThemeLabel(theme),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}
