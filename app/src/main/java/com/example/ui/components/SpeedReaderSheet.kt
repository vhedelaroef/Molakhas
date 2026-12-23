package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.LocalAppStrings
import kotlinx.coroutines.delay

enum class SpeedReadMode { BIONIC, RSVP }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedReaderSheet(
    title: String,
    markdownText: String,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val plainText = remember(markdownText) { stripMarkdownForSpeedRead(markdownText) }
    val words = remember(plainText) {
        plainText.split(Regex("\\s+")).filter { it.isNotBlank() }
    }

    var mode by remember { mutableStateOf(SpeedReadMode.BIONIC) }
    var wpm by remember { mutableFloatStateOf(300f) }
    var isPlaying by remember { mutableStateOf(false) }
    var wordIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(isPlaying, mode, wpm, words.size) {
        if (mode != SpeedReadMode.RSVP || !isPlaying || words.isEmpty()) return@LaunchedEffect
        val delayMs = (60_000f / wpm.coerceIn(120f, 750f)).toLong()
        while (isPlaying && wordIndex < words.lastIndex) {
            delay(delayMs)
            wordIndex++
        }
        if (wordIndex >= words.lastIndex) isPlaying = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.extra.speedReaderTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("speed_reader_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == SpeedReadMode.BIONIC,
                    onClick = {
                        mode = SpeedReadMode.BIONIC
                        isPlaying = false
                    },
                    label = { Text(strings.extra.bionicMode) },
                    modifier = Modifier.testTag("speed_mode_bionic")
                )
                FilterChip(
                    selected = mode == SpeedReadMode.RSVP,
                    onClick = { mode = SpeedReadMode.RSVP },
                    label = { Text(strings.extra.rsvpMode) },
                    modifier = Modifier.testTag("speed_mode_rsvp")
                )
            }

            if (mode == SpeedReadMode.BIONIC) {
                val bionicText = remember(plainText) { buildBionicAnnotated(plainText) }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        text = bionicText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 17.sp,
                            lineHeight = 29.sp
                        ),
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp)
                    )
                }
            } else {
                val currentWord = words.getOrNull(wordIndex).orEmpty()
                val progress = if (words.size > 1) wordIndex.toFloat() / words.lastIndex else 0f

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 210.dp)
                        .weight(1f),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = buildBionicAnnotated(currentWord),
                            fontSize = 36.sp,
                            lineHeight = 46.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${wordIndex + 1} / ${words.size.coerceAtLeast(1)}  •  ${strings.extra.wpmLabel(wpm.toInt())}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                Slider(
                    value = wpm,
                    onValueChange = { wpm = it },
                    valueRange = 150f..700f,
                    steps = 10
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { wordIndex = 0; isPlaying = false }) {
                        Icon(Icons.Rounded.Replay, contentDescription = "Restart")
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = { wordIndex = (wordIndex - 10).coerceAtLeast(0) }) {
                        Icon(Icons.Rounded.FastRewind, contentDescription = "Back 10 words")
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalIconButton(
                        onClick = {
                            if (wordIndex >= words.lastIndex) wordIndex = 0
                            isPlaying = !isPlaying
                        },
                        modifier = Modifier.testTag("rsvp_play_pause")
                    ) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) strings.tts.pause else strings.tts.play
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

private fun stripMarkdownForSpeedRead(md: String): String =
    md.replace(Regex("```[\\s\\S]*?```"), " ")
        .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
        .replace(Regex("[#*>`_|~]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

private fun buildBionicAnnotated(text: String): AnnotatedString = buildAnnotatedString {
    val tokens = text.split(Regex("(?<=\\s)|(?=\\s)"))
    tokens.forEach { tok ->
        if (tok.isBlank() || tok.length <= 1) {
            append(tok)
        } else {
            val leadLen = (tok.length * 0.45f).toInt().coerceIn(1, (tok.length - 1).coerceAtLeast(1))
            pushStyle(SpanStyle(fontWeight = FontWeight.ExtraBold))
            append(tok.substring(0, leadLen))
            pop()
            pushStyle(SpanStyle(fontWeight = FontWeight.Normal))
            append(tok.substring(leadLen))
            pop()
        }
    }
}
