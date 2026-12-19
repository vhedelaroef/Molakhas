package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.ShortText
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.model.OutputMode
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.data.model.formatTargetSizeLabel
import com.example.ui.i18n.LocalAppStrings

@Composable
fun OutputModeSelector(
    selectedMode: OutputMode,
    onModeChange: (OutputMode) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "output_mode"
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = strings.outputModeTitle,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val entries = OutputMode.entries
            entries.forEachIndexed { idx, mode ->
                val label = when (mode) {
                    OutputMode.SUMMARIZE -> strings.modeSummarize
                    OutputMode.BALANCED -> strings.modeBalanced
                    OutputMode.EXPAND -> strings.modeExpand
                }
                val icon = when (mode) {
                    OutputMode.SUMMARIZE -> Icons.Rounded.Compress
                    OutputMode.BALANCED -> Icons.Rounded.ViewAgenda
                    OutputMode.EXPAND -> Icons.Rounded.UnfoldMore
                }
                SegmentedButton(
                    selected = mode == selectedMode,
                    onClick = { onModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(idx, entries.size),
                    icon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("${tagPrefix}_${mode.name.lowercase()}")
                ) {
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Text(
            text = selectedMode.descAr,
            style = MaterialTheme.typography.labelSmall,
            color = if (selectedMode == OutputMode.EXPAND) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
fun CompactOutputConfiguratorCard(
    selectedMode: OutputMode,
    selectedStyle: SummaryStyle,
    selectedUnit: TargetSizeUnit,
    valueText: String,
    onModeChange: (OutputMode) -> Unit,
    onUnitChange: (TargetSizeUnit) -> Unit,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "compact_output"
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (selectedMode == OutputMode.EXPAND) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutputModeSelector(
                selectedMode = selectedMode,
                onModeChange = onModeChange,
                tagPrefix = "${tagPrefix}_mode"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            TargetSizeSelector(
                selectedStyle = selectedStyle,
                selectedUnit = selectedUnit,
                valueText = valueText,
                onUnitChange = onUnitChange,
                onValueChange = onValueChange,
                tagPrefix = "${tagPrefix}_size"
            )
        }
    }
}

@Composable
fun TargetSizeSelector(
    selectedStyle: SummaryStyle,
    selectedUnit: TargetSizeUnit,
    valueText: String,
    onUnitChange: (TargetSizeUnit) -> Unit,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "target_size"
) {
    val activeBadge = formatTargetSizeLabel(selectedUnit, valueText)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "تخصيص حجم الملخص الدقيق",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (activeBadge.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = activeBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Unit selector chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TargetSizeUnit.entries.forEach { unit ->
                val isSelected = unit == selectedUnit
                val emphasizeBullet = unit == TargetSizeUnit.BULLET_COUNT &&
                    selectedStyle == SummaryStyle.BULLET_POINTS &&
                    !isSelected
                FilterChip(
                    selected = isSelected,
                    onClick = { onUnitChange(unit) },
                    leadingIcon = {
                        Icon(
                            imageVector = targetUnitIcon(unit),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(unit.labelAr) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("${tagPrefix}_unit_${unit.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                        containerColor = if (emphasizeBullet) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        labelColor = if (emphasizeBullet) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        iconColor = if (emphasizeBullet) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                )
            }
        }

        // Preset chips + numeric field when custom unit is chosen
        AnimatedVisibility(visible = selectedUnit != TargetSizeUnit.AUTO) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectedUnit.presets.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "سريع:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        selectedUnit.presets.forEach { preset ->
                            val isPresetSelected = valueText.trim() == preset
                            FilterChip(
                                selected = isPresetSelected,
                                onClick = { onValueChange(preset) },
                                label = {
                                    Text(
                                        text = when (selectedUnit) {
                                            TargetSizeUnit.PAGES -> "$preset ص"
                                            TargetSizeUnit.BULLET_COUNT -> "$preset نقطة"
                                            else -> preset
                                        }
                                    )
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("${tagPrefix}_preset_$preset"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = valueText,
                    onValueChange = { raw ->
                        onValueChange(raw.filter(Char::isDigit).take(6))
                    },
                    label = {
                        Text(
                            when (selectedUnit) {
                                TargetSizeUnit.WORDS -> "عدد الكلمات المطلوب"
                                TargetSizeUnit.CHARACTERS -> "عدد الحروف المطلوب"
                                TargetSizeUnit.PAGES -> "عدد الصفحات المطلوب"
                                TargetSizeUnit.BULLET_COUNT -> "عدد النقاط المطلوب"
                                TargetSizeUnit.AUTO -> ""
                            }
                        )
                    },
                    placeholder = { Text(selectedUnit.hintAr) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        if (valueText.isNotEmpty()) {
                            IconButton(
                                onClick = { onValueChange("") },
                                modifier = Modifier.testTag("${tagPrefix}_clear_value")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "مسح القيمة",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${tagPrefix}_value_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                Text(
                    text = when (selectedUnit) {
                        TargetSizeUnit.PAGES ->
                            "تُحسب الصفحة العربية بمتوسط ≈ 450 كلمة، ويتم التوسيع التلقائي على أقسام منظمة للوصول للعدد المطلوب."
                        TargetSizeUnit.BULLET_COUNT ->
                            if (selectedStyle == SummaryStyle.BULLET_POINTS) {
                                "سيُلتزم بإخراج هذا العدد من النقاط المركزة بالضبط قدر الإمكان."
                            } else {
                                "سيتم تنسيق الأفكار الرئيسية في قائمة بعدد النقاط المحدد."
                            }
                        TargetSizeUnit.WORDS ->
                            "سيستهدف الذكاء الاصطناعي هذا العدد من الكلمات تقريباً ويتجاوز خيار الطول العام أعلاه."
                        TargetSizeUnit.CHARACTERS ->
                            "سيستهدف الذكاء الاصطناعي هذا العدد من الحروف تقريباً (شاملة المسافات)."
                        TargetSizeUnit.AUTO -> ""
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun targetUnitIcon(unit: TargetSizeUnit): ImageVector = when (unit) {
    TargetSizeUnit.AUTO -> Icons.Rounded.AutoAwesome
    TargetSizeUnit.WORDS -> Icons.Rounded.ShortText
    TargetSizeUnit.CHARACTERS -> Icons.Rounded.Tune
    TargetSizeUnit.PAGES -> Icons.Rounded.MenuBook
    TargetSizeUnit.BULLET_COUNT -> Icons.Rounded.FormatListNumbered
}
