package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppFontOption
import com.example.data.model.AppLanguage
import com.example.data.model.FontScriptGroup
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.resolveDirectFontFamily
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

private enum class FontFilterTab { ALL, ARABIC, LATIN, COPTIC }

private val APP_SCALE_PRESETS = listOf(0.85f, 1.0f, 1.15f, 1.30f)
private val SUMMARY_SIZE_PRESETS = listOf(13f, 15.5f, 18f, 22f, 26f)

/**
 * Interactive app-wide text scale slider (85% - 140%) with stepper buttons and presets.
 * Keeps drag state local and commits on release to prevent full-app recomposition & disk writes mid-drag.
 */
@Composable
fun AppTextScaleControl(
    appFontScale: Float,
    onScaleChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val committedScale = appFontScale.coerceIn(0.85f, 1.40f)
    var draftScale by remember(committedScale) { mutableFloatStateOf(committedScale) }
    val percent = (draftScale * 100f).roundToInt()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.FormatSize,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.appTextScaleLabel,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        val next = (draftScale - 0.05f).coerceAtLeast(0.85f)
                        draftScale = next
                        onScaleChange(next)
                    },
                    modifier = Modifier.testTag("app_scale_decrease")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TextDecrease,
                        contentDescription = strings.decreaseFontDesc,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                IconButton(
                    onClick = {
                        val next = (draftScale + 0.05f).coerceAtMost(1.40f)
                        draftScale = next
                        onScaleChange(next)
                    },
                    modifier = Modifier.testTag("app_scale_increase")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TextIncrease,
                        contentDescription = strings.increaseFontDesc,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Slider(
            value = draftScale,
            onValueChange = { raw ->
                draftScale = (round(raw * 20f) / 20f).coerceIn(0.85f, 1.40f)
            },
            onValueChangeFinished = {
                if (abs(draftScale - committedScale) >= 0.01f) {
                    onScaleChange(draftScale)
                }
            },
            valueRange = 0.85f..1.40f,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("app_scale_slider")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            APP_SCALE_PRESETS.forEach { preset ->
                val selected = abs(draftScale - preset) < 0.03f
                val label = when (preset) {
                    0.85f -> "${strings.sizeSmall} (85%)"
                    1.0f -> "${strings.sizeDefault} (100%)"
                    1.15f -> "${strings.sizeLarge} (115%)"
                    else -> "${strings.sizeExtraLarge} (130%)"
                }
                FilterChip(
                    selected = selected,
                    onClick = {
                        draftScale = preset
                        onScaleChange(preset)
                    },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("app_scale_preset_${(preset * 100).toInt()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }
    }
}

/**
 * Expanded summary reading font size slider (12sp - 30sp) with quick presets.
 * Commits to ViewModel/disk on release for silky 60fps dragging.
 */
@Composable
fun SummaryFontSizeControl(
    fontSizeSp: Float,
    onFontSizeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val committedSize = fontSizeSp.coerceIn(12f, 30f)
    var draftSize by remember(committedSize) { mutableFloatStateOf(committedSize) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.readingFontSizeLabel, style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        val next = (draftSize - 1f).coerceAtLeast(12f)
                        draftSize = next
                        onFontSizeChange(next)
                    },
                    modifier = Modifier.testTag("format_font_decrease")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TextDecrease,
                        contentDescription = strings.decreaseFontDesc,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = if (draftSize % 1f == 0f) "${draftSize.toInt()} sp" else "$draftSize sp",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = {
                        val next = (draftSize + 1f).coerceAtMost(30f)
                        draftSize = next
                        onFontSizeChange(next)
                    },
                    modifier = Modifier.testTag("format_font_increase")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TextIncrease,
                        contentDescription = strings.increaseFontDesc,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Slider(
            value = draftSize,
            onValueChange = { raw ->
                draftSize = (round(raw * 2f) / 2f).coerceIn(12f, 30f)
            },
            onValueChangeFinished = {
                if (abs(draftSize - committedSize) >= 0.1f) {
                    onFontSizeChange(draftSize)
                }
            },
            valueRange = 12f..30f,
            modifier = Modifier.testTag("summary_font_size_slider")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SUMMARY_SIZE_PRESETS.forEach { preset ->
                val selected = abs(draftSize - preset) < 0.4f
                FilterChip(
                    selected = selected,
                    onClick = {
                        draftSize = preset
                        onFontSizeChange(preset)
                    },
                    label = {
                        Text(
                            text = if (preset % 1f == 0f) "${preset.toInt()}" else "$preset",
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("summary_size_preset_${preset.toInt()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                )
            }
        }
    }
}

/**
 * Lazy 15-font picker gallery covering Arabic (8), Latin (6), and Coptic (1).
 * Uses LazyRow so only visible font preview cards are composed and loaded.
 */
@Composable
fun FontGalleryPicker(
    selectedFont: AppFontOption,
    onSelectFont: (AppFontOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    var filterTab by remember(language) {
        mutableStateOf(
            when (language) {
                AppLanguage.COP -> FontFilterTab.COPTIC
                else -> FontFilterTab.ALL
            }
        )
    }

    val visibleFonts = remember(filterTab) {
        when (filterTab) {
            FontFilterTab.ALL -> AppFontOption.entries
            FontFilterTab.ARABIC -> AppFontOption.entries.filter { it.scriptGroup == FontScriptGroup.ARABIC }
            FontFilterTab.LATIN -> AppFontOption.entries.filter { it.scriptGroup == FontScriptGroup.LATIN }
            FontFilterTab.COPTIC -> AppFontOption.entries.filter { it.scriptGroup == FontScriptGroup.COPTIC }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.fontFamilyTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = strings.fontCountBadge(AppFontOption.entries.size),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        // Script Group Filter Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                FontFilterTab.ALL to "${strings.fontGroupAll} (${AppFontOption.entries.size})",
                FontFilterTab.ARABIC to "${strings.fontGroupArabic} (8)",
                FontFilterTab.LATIN to "${strings.fontGroupLatin} (6)",
                FontFilterTab.COPTIC to "${strings.fontGroupCoptic} (1)"
            )
            tabs.forEach { (tab, label) ->
                val selected = filterTab == tab
                FilterChip(
                    selected = selected,
                    onClick = { filterTab = tab },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("font_filter_${tab.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        // Lazy horizontal gallery — only composes visible font cards for smooth performance
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(visibleFonts, key = { it.name }) { option ->
                val isSelected = selectedFont == option
                val fontFamily = remember(option) { resolveDirectFontFamily(option) }
                val groupLabel = when (option.scriptGroup) {
                    FontScriptGroup.ARABIC -> strings.fontGroupArabic
                    FontScriptGroup.LATIN -> strings.fontGroupLatin
                    FontScriptGroup.COPTIC -> strings.fontGroupCoptic
                }
                Surface(
                    modifier = Modifier
                        .width(178.dp)
                        .heightIn(min = 84.dp)
                        .bounceClick { onSelectFont(option) }
                        .testTag("font_option_${option.name.lowercase()}"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.8.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ) {
                                Text(
                                    text = groupLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = strings.selected,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Text(
                            text = option.displayName,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            ),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = option.sampleText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = fontFamily,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            ),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (language == AppLanguage.COP || filterTab == FontFilterTab.COPTIC) {
            Text(
                text = strings.copticFontNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
