package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.BibliographyGenerator
import com.example.data.model.AiChatSourceRef
import com.example.data.model.BibliographyStyle
import com.example.data.model.ReadingLevel
import com.example.ui.i18n.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CitationsSheet(
    sources: List<AiChatSourceRef>,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var style by remember { mutableStateOf(BibliographyStyle.APA) }
    val formatted = remember(sources, style) { BibliographyGenerator.format(sources, style) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    strings.extra.citationsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BibliographyStyle.entries.forEach { st ->
                    FilterChip(
                        selected = style == st,
                        onClick = { style = st },
                        label = { Text(st.label) },
                        modifier = Modifier.testTag("citation_style_${st.name.lowercase()}")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 320.dp)
            ) {
                Text(
                    text = formatted.ifBlank { strings.extra.globalSearchNoResults },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                )
            }

            Button(
                onClick = { onCopy(formatted) },
                enabled = formatted.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("copy_citations_button")
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                Text("  ${strings.copy}")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RewriteLevelSheet(
    currentLevel: ReadingLevel,
    rewrittenMarkdown: String,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectLevel: (ReadingLevel) -> Unit,
    onCopy: (String) -> Unit,
    onSaveCopy: (ReadingLevel, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    strings.extra.rewriteLevelTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = currentLevel == ReadingLevel.SIMPLE,
                    onClick = { onSelectLevel(ReadingLevel.SIMPLE) },
                    label = { Text(strings.extra.levelSimple) },
                    modifier = Modifier.testTag("level_simple")
                )
                FilterChip(
                    selected = currentLevel == ReadingLevel.STANDARD,
                    onClick = { onSelectLevel(ReadingLevel.STANDARD) },
                    label = { Text(strings.extra.levelStandard) },
                    modifier = Modifier.testTag("level_standard")
                )
                FilterChip(
                    selected = currentLevel == ReadingLevel.ACADEMIC,
                    onClick = { onSelectLevel(ReadingLevel.ACADEMIC) },
                    label = { Text(strings.extra.levelAcademic) },
                    modifier = Modifier.testTag("level_academic")
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 360.dp)
            ) {
                when {
                    isLoading -> Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator()
                            Text(strings.extra.studyGeneratingLabel)
                        }
                    }
                    !errorMessage.isNullOrBlank() -> Box(modifier = Modifier.padding(18.dp)) {
                        Text(errorMessage, color = MaterialTheme.colorScheme.error)
                    }
                    rewrittenMarkdown.isNotBlank() -> Text(
                        text = rewrittenMarkdown,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(14.dp)
                    )
                    else -> Box(modifier = Modifier.padding(18.dp)) {
                        Text(strings.extra.rewriteLevelTitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (rewrittenMarkdown.isNotBlank() && !isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCopy(rewrittenMarkdown) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Text("  ${strings.copy}")
                    }
                    Button(
                        onClick = { onSaveCopy(currentLevel, rewrittenMarkdown) },
                        modifier = Modifier.weight(1f).testTag("rewrite_save_copy_btn")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Text("  ${strings.extra.rewriteSaveCopy}")
                    }
                }
            }
        }
    }
}
