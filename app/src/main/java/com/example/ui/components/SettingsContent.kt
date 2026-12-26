package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.ai.getAppCheckDiagnostics
import com.example.data.ai.isFirebaseInitialized
import com.example.data.ai.probeAppCheckToken
import com.example.data.ai.trySwitchAppCheckFallbackProvider
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.AppLanguage
import com.example.data.model.ConnectionTestState
import com.example.data.model.SummaryFontFamily
import com.example.data.model.SummaryFormatConfig
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.IbmPlexArabicFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsContent(
    settings: ApiSettings,
    connectionTestState: ConnectionTestState,
    onSelectProvider: (AiProviderType) -> Unit,
    onUpdateKey: (AiProviderType, String) -> Unit,
    onUpdateModel: (AiProviderType, String) -> Unit,
    onUpdateBaseUrl: (AiProviderType, String) -> Unit,
    onUpdateMaxChunkWords: (Int) -> Unit,
    onUpdateDelaySeconds: (Int) -> Unit,
    onUpdateFontSize: (Float) -> Unit,
    onUpdateFormatConfig: (SummaryFormatConfig) -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateSearchSpeedMode: (com.example.data.model.SearchSpeedMode) -> Unit = {},
    onUpdateAutoFallback: (Boolean) -> Unit = {},
    onUpdateSearchApiProvider: (com.example.data.model.SearchApiProvider) -> Unit = {},
    onUpdateSearchApiKey: (String) -> Unit = {},
    onUpdateNotebookPersona: (com.example.data.model.NotebookPersona) -> Unit = {},
    onUpdateChatSpeedMode: (com.example.data.model.ChatSpeedMode) -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onTestConnection: () -> Unit,
    onClearAllKeys: () -> Unit,
    showHeader: Boolean = true,
    modifier: Modifier = Modifier
) {
    val active = settings.activeProvider
    val currentConfig = settings.currentConfig
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val firebaseReady = remember(context) { isFirebaseInitialized(context) }
    var appCheckDiag by remember(context, active) { mutableStateOf(getAppCheckDiagnostics(context)) }
    val diagScope = rememberCoroutineScope()
    var appCheckProbeMsg by remember { mutableStateOf<String?>(null) }
    var isProbingAppCheck by remember { mutableStateOf(false) }
    var debugTokenCopied by remember { mutableStateOf(false) }
    var showKey by remember(active) { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }

    // Accent colors are @Composable (they read the color scheme), so they must be
    // resolved here in composable context — NOT inside the LazyListScope below.
    val isArabicUi = settings.appLanguage.usesArabicUi
    val mintAccent = com.example.ui.theme.neonMintAccent()
    val cyanAccent = com.example.ui.theme.neonCyanAccent()
    val violetAccent = com.example.ui.theme.neonVioletAccent()
    val goldAccent = com.example.ui.theme.neonGoldAccent()

    val settingsListState = rememberLazyListState()
    LazyColumn(
        state = settingsListState,
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
        if (showHeader) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = strings.settingsSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }

        // Language Picker Card (38 languages with quick chips + searchable sheet)
        item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.languageSectionTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = settings.appLanguage.nativeName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = strings.languageHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val quickLanguages = remember(settings.appLanguage) {
                    val defaults = listOf(
                        AppLanguage.AR,
                        AppLanguage.EN,
                        AppLanguage.LA_CLASSICAL,
                        AppLanguage.ENM,
                        AppLanguage.GRC,
                        AppLanguage.COP,
                        AppLanguage.FR,
                        AppLanguage.ES
                    )
                    (listOf(settings.appLanguage) + defaults).distinct().take(8)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickLanguages.forEach { lang ->
                        val isSelected = lang == settings.appLanguage
                        FilterChip(
                            selected = isSelected,
                            onClick = { onUpdateLanguage(lang) },
                            label = {
                                Text(
                                    text = lang.nativeName,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("lang_chip_${lang.code}")
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showLanguagePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_all_languages_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.common.allLanguagesBtn(AppLanguage.entries.size),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        }

        item {
        if (showLanguagePicker) {
            LanguagePickerSheet(
                selectedLanguage = settings.appLanguage,
                onSelectLanguage = onUpdateLanguage,
                onDismiss = { showLanguagePicker = false }
            )
        }
        }

        // NotebookLM Persona & Fast AI Chatbot Mode Card
        // (isArabicUi / neon accents are resolved above the LazyColumn — see note there)
        item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, com.example.ui.theme.LuxuryTokens.subtleBorderBrush)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isArabicUi) "استوديو NotebookLM وسرعة المحادثة" else "NotebookLM Studio & Chat Speed",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple(com.example.data.model.ChatSpeedMode.FAST, if (isArabicUi) "⚡ سريع" else "⚡ Fast", mintAccent),
                        Triple(com.example.data.model.ChatSpeedMode.AUTO, if (isArabicUi) "🧠 ذكي" else "🧠 Auto", cyanAccent),
                        Triple(com.example.data.model.ChatSpeedMode.DEEP, if (isArabicUi) "🔬 عميق" else "🔬 Deep", violetAccent)
                    ).forEach { (mode, label, accent) ->
                        FilterChip(
                            selected = settings.chatSpeedMode == mode,
                            onClick = { onUpdateChatSpeedMode(mode) },
                            label = { Text(label, maxLines = 1, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.20f),
                                selectedLabelColor = accent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.example.data.model.NotebookPersona.entries.forEach { persona ->
                        FilterChip(
                            selected = settings.notebookPersona == persona,
                            onClick = { onUpdateNotebookPersona(persona) },
                            label = {
                                Text(
                                    text = if (isArabicUi) persona.labelAr else persona.labelEn,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = goldAccent.copy(alpha = 0.18f),
                                selectedLabelColor = goldAccent
                            )
                        )
                    }
                }
            }
        }
        }

        // Search Speed & Data Mode Card
        item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.speedModeTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val fastSelected = settings.searchSpeedMode == com.example.data.model.SearchSpeedMode.FAST
                    FilterChip(
                        selected = fastSelected,
                        onClick = { onUpdateSearchSpeedMode(com.example.data.model.SearchSpeedMode.FAST) },
                        label = { Text(strings.speedModeFast, maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("speed_mode_fast_chip")
                    )
                    FilterChip(
                        selected = !fastSelected,
                        onClick = { onUpdateSearchSpeedMode(com.example.data.model.SearchSpeedMode.THOROUGH) },
                        label = { Text(strings.speedModeThorough, maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("speed_mode_thorough_chip")
                    )
                }
                Text(
                    text = if (settings.searchSpeedMode == com.example.data.model.SearchSpeedMode.FAST) {
                        strings.speedModeFastDesc
                    } else {
                        strings.speedModeThoroughDesc
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }

        // Manual Local Backup & Restore Card
        item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.backupSectionTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = strings.backupSectionDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onExportBackup,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_export_backup_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(strings.backupExportBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onImportBackup,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_import_backup_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(strings.backupImportBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        }

        // Biometric App Lock Card
        item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = strings.extra.biometricTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.extra.biometricDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                androidx.compose.material3.Switch(
                    checked = settings.biometricLockEnabled,
                    onCheckedChange = { enabled ->
                        if (!enabled || com.example.security.BiometricLockHelper.isDeviceAuthAvailable(context)) {
                            onToggleBiometricLock(enabled)
                        } else {
                            android.widget.Toast.makeText(
                                context,
                                strings.extra.biometricUnavailable,
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.testTag("settings_biometric_lock_switch")
                )
            }
        }
        }

        // Appearance & Night Reading Mode Card
        item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.appearanceSectionTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                ReadingThemePickerRow(
                    selectedTheme = settings.formatConfig.readingTheme,
                    onSelectTheme = { theme ->
                        onUpdateFormatConfig(settings.formatConfig.copy(readingTheme = theme))
                    }
                )

                // Extra Night Dimmer
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    var draftDim by remember(settings.formatConfig.nightDimLevel) {
                        mutableStateOf(settings.formatConfig.nightDimLevel)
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
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.nightDimLabel, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            text = if (draftDim < 0.02f) strings.nightDimOff
                            else "${(draftDim * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = draftDim,
                        onValueChange = { draftDim = it.coerceIn(0f, 0.45f) },
                        onValueChangeFinished = {
                            onUpdateFormatConfig(settings.formatConfig.copy(nightDimLevel = draftDim))
                        },
                        valueRange = 0f..0.45f
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // App-Wide Text Size Scale (85% - 140%)
                AppTextScaleControl(
                    appFontScale = settings.formatConfig.appFontScale,
                    onScaleChange = { scale ->
                        onUpdateFormatConfig(settings.formatConfig.copy(appFontScale = scale))
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Summary Reading Font Size (12sp - 30sp)
                SummaryFontSizeControl(
                    fontSizeSp = settings.summaryFontSizeSp,
                    onFontSizeChange = onUpdateFontSize
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // 15-Font Gallery Picker (Arabic, Latin, Coptic)
                FontGalleryPicker(
                    selectedFont = settings.formatConfig.fontOption,
                    onSelectFont = { option ->
                        onUpdateFormatConfig(
                            settings.formatConfig.copy(
                                fontOption = option,
                                fontFamily = option.legacyFamily
                            )
                        )
                    }
                )
            }
        }
        }

        // Live Firebase / App Check diagnostics card when Built-in Gemini is selected
        item {
        if (active == AiProviderType.BUILT_IN_GEMINI && firebaseReady) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.appCheckDiagTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.appCheckProjectLine(appCheckDiag.projectId, appCheckDiag.providerMode),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = strings.appCheckRecaptchaLine(appCheckDiag.hasRecaptchaKey, appCheckDiag.packageName),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (settings.appLanguage.usesArabicUi) {
                            "في نسخ Release APK يعمل Gemini المدمج تلقائياً عبر reCAPTCHA Enterprise دون إدخال أي رمز. راجع ملف FIREBASE_RELEASE_SETUP.md لإعداد التوقيع لمرة واحدة."
                        } else {
                            "In signed Release APKs, Built-in Gemini authenticates automatically via reCAPTCHA Enterprise with no manual token. See FIREBASE_RELEASE_SETUP.md for one-time setup."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (!appCheckProbeMsg.isNullOrBlank()) {
                        Text(
                            text = appCheckProbeMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (appCheckProbeMsg?.startsWith("✓") == true) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            isProbingAppCheck = true
                            appCheckProbeMsg = null
                            debugTokenCopied = false
                            diagScope.launch {
                                var res = probeAppCheckToken(forceRefresh = true)
                                if (res.isFailure && trySwitchAppCheckFallbackProvider(context)) {
                                    res = probeAppCheckToken(forceRefresh = true)
                                }
                                appCheckDiag = getAppCheckDiagnostics(context)
                                appCheckProbeMsg = if (res.isSuccess) {
                                    strings.appCheckProbeOk
                                } else {
                                    val err = res.exceptionOrNull()?.localizedMessage ?: "unknown error"
                                    strings.appCheckProbeFail(err)
                                }
                                isProbingAppCheck = false
                            }
                        },
                        enabled = !isProbingAppCheck,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("probe_appcheck_button")
                    ) {
                        if (isProbingAppCheck) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.appCheckProbingBtn)
                        } else {
                            Text(strings.appCheckProbeBtn)
                        }
                    }
                    val localDebugSecret = appCheckDiag.debugSecret
                    if (!localDebugSecret.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "App Check Debug Token (Debug APK فقط)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = localDebugSecret,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("App Check Debug Token", localDebugSecret))
                                        debugTokenCopied = true
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("copy_debug_token_button")
                                ) {
                                    Text(if (debugTokenCopied) "✓ تم نسخ Debug Token" else "نسخ Debug Token لإضافته في Firebase Console")
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Provider Selector Cards
        item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = strings.selectProviderTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            AiProviderType.entries.forEach { provider ->
                val isSelected = provider == active
                val isBuiltInUnconfigured = provider == AiProviderType.BUILT_IN_GEMINI && !firebaseReady
                val isReady = when {
                    provider == AiProviderType.BUILT_IN_GEMINI -> firebaseReady
                    !provider.requiresApiKey -> settings.configs[provider]?.baseUrl?.isNotBlank() == true
                    else -> settings.configs[provider]?.apiKey?.isNotBlank() == true
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("provider_card_${provider.name.lowercase()}")
                        .clickable { onSelectProvider(provider) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = strings.providerName(provider),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                if (provider.supportsVision) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = strings.visionBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = strings.providerSubtitle(provider),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isBuiltInUnconfigured) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = strings.firebaseNotReadyCd,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        } else if (isReady) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = if (!provider.requiresApiKey) strings.readyNoKeyCd else strings.keySavedCd,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
        }

        // Missing Firebase config notice when Built-in Gemini is selected in an APK built without google-services.json
        item {
        if (active == AiProviderType.BUILT_IN_GEMINI && !firebaseReady) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.missingFirebaseBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
        }

        // Free tier info hint banner
        item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = strings.providerFreeHint(active),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        }

        // Base URL input (always editable for Custom, OpenRouter, and local Ollama/LM Studio)
        item {
        if (active == AiProviderType.CUSTOM || active == AiProviderType.OPENROUTER || active == AiProviderType.OLLAMA) {
            LtrInputWrapper {
                OutlinedTextField(
                    value = currentConfig.baseUrl,
                    onValueChange = { onUpdateBaseUrl(active, it) },
                    label = {
                        Text(
                            when (active) {
                                AiProviderType.CUSTOM -> "Base URL (OpenAI-Compatible)"
                                AiProviderType.OPENROUTER -> "OpenRouter Base URL"
                                AiProviderType.OLLAMA -> "Ollama / LM Studio Base URL"
                                else -> "Base URL"
                            }
                        )
                    },
                    placeholder = { Text(active.defaultBaseUrl) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_base_url_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        }
        }

        // API Key Input with Show/Hide toggle (only for providers requiring a manual key)
        item {
        if (active.requiresApiKey) {
            LtrInputWrapper {
                OutlinedTextField(
                    value = currentConfig.apiKey,
                    onValueChange = { onUpdateKey(active, it) },
                    label = {
                        Text(strings.apiKeyLabel(strings.providerName(active)))
                    },
                    placeholder = {
                        Text(
                            when (active) {
                                AiProviderType.BUILT_IN_GEMINI -> ""
                                AiProviderType.GEMINI -> "AIza..."
                                AiProviderType.GROQ -> "gsk_..."
                                AiProviderType.OPENAI -> "sk-..."
                                AiProviderType.CLAUDE -> "sk-ant-..."
                                AiProviderType.PERPLEXITY -> "pplx-..."
                                AiProviderType.OPENROUTER -> "sk-or-v1-..."
                                AiProviderType.DEEPSEEK -> "sk-..."
                                AiProviderType.MISTRAL -> "API key..."
                                AiProviderType.XAI -> "xai-..."
                                AiProviderType.OLLAMA -> ""
                                AiProviderType.CUSTOM -> strings.customKeyPlaceholder
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { showKey = !showKey },
                            modifier = Modifier.testTag("toggle_key_visibility_button")
                        ) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = strings.toggleKeyVisibilityCd,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        }
        }

        // Preset model chips & manual model input (for all external/local providers, including Ollama)
        item {
        if (active != AiProviderType.BUILT_IN_GEMINI) {
            // Quick preset model chips
            if (active.presetModels.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.presetModelsTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        active.presetModels.forEach { (modelId, label) ->
                            val selected = currentConfig.modelName.trim() == modelId
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateModel(active, modelId) },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
            }

            // Manual Model Name Input
            LtrInputWrapper {
                OutlinedTextField(
                    value = currentConfig.modelName,
                    onValueChange = { onUpdateModel(active, it) },
                    label = { Text(strings.modelNameLabel) },
                    placeholder = { Text(active.defaultModel) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("model_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        }
        }

        // Auto-Fallback Switch (external configured providers only — preserves Built-in Gemini isolation)
        item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (settings.appLanguage.usesArabicUi) "تحويل تلقائي بين المزوّدين المهيّأين" else "Auto-Fallback Across Configured Providers",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (settings.appLanguage.usesArabicUi) {
                            "عند اختيار مزوّد بمفتاح API وتوقف الخدمة أو بلوغ الحد، ينتقل تلقائياً لمزوّد آخر محفوظ لديك (لا يشمل Gemini المدمج)."
                        } else {
                            "When an external key provider hits rate limits or outages, automatically retry your next configured provider (keeps Built-in Gemini isolated)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                androidx.compose.material3.Switch(
                    checked = settings.autoFallbackEnabled,
                    onCheckedChange = onUpdateAutoFallback,
                    modifier = Modifier.testTag("auto_fallback_switch")
                )
            }
        }
        }

        // Search Engine API Integration Card (Serper Google / Brave / Tavily for faster Web, TikTok, IG & AI Chat)
        item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (settings.appLanguage.usesArabicUi) "محرك البحث المتقدم (الويب • TikTok • Instagram • الدردشة)" else "Enhanced Search API (Web • TikTok • Instagram • AI Chat)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (settings.appLanguage.usesArabicUi) {
                        settings.searchApiProvider.hintAr
                    } else {
                        settings.searchApiProvider.hintEn
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.example.data.model.SearchApiProvider.entries.forEach { sp ->
                        val selected = settings.searchApiProvider == sp
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateSearchApiProvider(sp) },
                            label = {
                                Text(
                                    text = if (sp == com.example.data.model.SearchApiProvider.AUTO_FREE) {
                                        if (settings.appLanguage.usesArabicUi) "مجاني تلقائي" else "Auto Free"
                                    } else sp.name.lowercase().replaceFirstChar { it.uppercase() },
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("search_api_${sp.name.lowercase()}")
                        )
                    }
                }
                if (settings.searchApiProvider != com.example.data.model.SearchApiProvider.AUTO_FREE) {
                    var showSearchKey by remember(settings.searchApiProvider) { mutableStateOf(false) }
                    LtrInputWrapper {
                        OutlinedTextField(
                            value = settings.searchApiKey,
                            onValueChange = onUpdateSearchApiKey,
                            label = {
                                Text(
                                    if (settings.appLanguage.usesArabicUi) "مفتاح ${settings.searchApiProvider.displayNameAr}" else "${settings.searchApiProvider.displayNameEn} Key"
                                )
                            },
                            placeholder = { Text("API key...") },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            trailingIcon = {
                                IconButton(onClick = { showSearchKey = !showSearchKey }) {
                                    Icon(
                                        imageVector = if (showSearchKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null
                                    )
                                }
                            },
                            visualTransformation = if (showSearchKey) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_api_key_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            )
                        )
                    }
                }
            }
        }
        }

        // Test Connection Button
        item {
        Button(
            onClick = onTestConnection,
            enabled = connectionTestState !is ConnectionTestState.Testing,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("test_connection_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            if (connectionTestState is ConnectionTestState.Testing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(strings.testingConnectionBtn)
            } else {
                Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.testConnectionBtn)
            }
        }
        }

        // Connection Test Feedback Banner
        item {
        AnimatedVisibility(visible = connectionTestState !is ConnectionTestState.Idle && connectionTestState !is ConnectionTestState.Testing) {
            when (connectionTestState) {
                is ConnectionTestState.Success -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = connectionTestState.message,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = strings.responseLatency(connectionTestState.latencyMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
                is ConnectionTestState.Error -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (connectionTestState.isRateLimitOrQuota) {
                                    Icons.Rounded.WarningAmber
                                } else {
                                    Icons.Rounded.ErrorOutline
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = connectionTestState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                else -> {}
            }
        }
        }

        item {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        // Performance & Map-Reduce Controls
        item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.perfSectionTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Max chunk words
                    Column {
                        var draftChunkWords by remember(settings.maxChunkWords) {
                            mutableStateOf(settings.maxChunkWords.toFloat().coerceIn(1000f, 25000f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.maxChunkLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${(draftChunkWords / 500f).roundToInt() * 500} ${strings.wordsUnitShort}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = draftChunkWords,
                            onValueChange = { draftChunkWords = it },
                            onValueChangeFinished = {
                                onUpdateMaxChunkWords((draftChunkWords / 500f).roundToInt() * 500)
                            },
                            valueRange = 1000f..25000f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Text(
                            strings.maxChunkDesc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Delay between requests
                    Column {
                        var draftDelay by remember(settings.delayBetweenRequestsSec) {
                            mutableStateOf(settings.delayBetweenRequestsSec.toFloat().coerceIn(0f, 10f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.delayLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (draftDelay.roundToInt() == 0) strings.delayNone
                                else strings.delaySeconds(draftDelay.roundToInt()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = draftDelay,
                            onValueChange = { draftDelay = it },
                            onValueChangeFinished = {
                                onUpdateDelaySeconds(draftDelay.roundToInt())
                            },
                            valueRange = 0f..10f,
                            steps = 9,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                        Text(
                            strings.delayDesc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        }

        // Clear Keys Safety Control
        item {
        if (!confirmClear) {
            OutlinedButton(
                onClick = { confirmClear = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("clear_keys_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.clearKeysBtn)
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        strings.confirmClearKeysTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { confirmClear = false }) {
                        Text(strings.cancel, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                    TextButton(onClick = {
                        onClearAllKeys()
                        confirmClear = false
                    }) {
                        Text(strings.confirmClearKeysYes, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun LtrInputWrapper(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        content()
    }
}
