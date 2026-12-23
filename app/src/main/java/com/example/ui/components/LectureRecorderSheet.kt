package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.ai.MultiProviderAiClient
import com.example.ui.i18n.LocalAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LectureRecorderSheet(
    isTranscribing: Boolean,
    errorMessage: String?,
    onRecordedAudioReady: (ByteArray) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var amplitude by remember { mutableFloatStateOf(0f) }
    var localError by remember { mutableStateOf<String?>(null) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }

    fun releaseRecorder() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
    }

    fun startRecording() {
        localError = null
        val file = File(context.cacheDir, "lecture_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        val started = runCatching {
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64_000)
            mr.setAudioSamplingRate(16_000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
        }
        if (started.isSuccess) {
            recorder = mr
            outputFile = file
            elapsedSec = 0
            isRecording = true
        } else {
            runCatching { mr.release() }
            localError = started.exceptionOrNull()?.localizedMessage ?: "Recorder error"
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) startRecording()
        else localError = strings.extra.recorderMicDenied
    }

    LaunchedEffect(isRecording) {
        if (!isRecording) return@LaunchedEffect
        var ticks = 0
        while (isRecording) {
            delay(250L)
            ticks++
            if (ticks % 4 == 0) elapsedSec++
            val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
            amplitude = (amp / 20_000f).coerceIn(0.05f, 1f)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isRecording) releaseRecorder()
            runCatching { outputFile?.delete() }
            outputFile = null
        }
    }

    val formattedTime = remember(elapsedSec) {
        String.format(Locale.US, "%02d:%02d", elapsedSec / 60, elapsedSec % 60)
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (isRecording) releaseRecorder()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    strings.extra.recorderTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    if (isRecording) releaseRecorder()
                    onDismiss()
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                }
            }

            Surface(
                shape = CircleShape,
                color = if (isRecording) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(88.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(22.dp)
                )
            }

            Text(
                text = formattedTime,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            if (isRecording) {
                Text(strings.extra.recorderRecording, style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(
                    progress = { amplitude },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = MaterialTheme.colorScheme.error
                )
            } else if (isTranscribing) {
                CircularProgressIndicator()
                Text(strings.extra.recorderTranscribing, style = MaterialTheme.typography.bodyMedium)
            }

            val err = localError ?: errorMessage
            if (!err.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            if (isRecording) {
                Button(
                    onClick = {
                        isRecording = false
                        releaseRecorder()
                        val file = outputFile
                        outputFile = null
                        if (file == null || !file.exists()) {
                            localError = "No audio captured"
                            return@Button
                        }
                        if (file.length() > MultiProviderAiClient.SAFE_INLINE_AUDIO_BYTES) {
                            runCatching { file.delete() }
                            localError = "Recording exceeds ${MultiProviderAiClient.SAFE_INLINE_AUDIO_BYTES / (1024 * 1024)} MB safe limit."
                            return@Button
                        }
                        coroutineScope.launch {
                            val bytes = withContext(Dispatchers.IO) {
                                try {
                                    file.readBytes()
                                } catch (_: Throwable) {
                                    null
                                } finally {
                                    runCatching { file.delete() }
                                }
                            }
                            if (bytes != null && bytes.isNotEmpty()) {
                                onRecordedAudioReady(bytes)
                            } else {
                                localError = "No audio captured"
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().testTag("recorder_stop_button")
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Text("  ${strings.extra.recorderStop}")
                }
            } else {
                Button(
                    onClick = {
                        if (hasMicPermission) startRecording()
                        else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    enabled = !isTranscribing,
                    modifier = Modifier.fillMaxWidth().testTag("recorder_start_button")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null)
                    Text("  ${strings.extra.recorderStart}")
                }
            }
        }
    }
}
