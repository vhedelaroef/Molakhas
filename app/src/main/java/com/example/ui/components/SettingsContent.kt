package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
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
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.AppLanguage
import com.example.data.model.ConnectionTestState
import com.example.ui.i18n.LocalAppStrings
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
    onUpdateLanguage: (AppLanguage) -> Unit,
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
    val appCheckDiag = remember(context, active) { getAppCheckDiagnostics(context) }
    val diagScope = rememberCoroutineScope()
    var appCheckProbeMsg by remember { mutableStateOf<String?>(null) }
    var isProbingAppCheck by remember { mutableStateOf(false) }
    var showKey by remember(active) { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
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

        // Language Picker Card (7 languages: AR, EN, FR, DE, IT, ES, NL)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = strings.languageHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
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
            }
        }

        // Live Firebase / App Check diagnostics card when Built-in Gemini is selected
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
                        text = "تشخيص Firebase App Check",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "المشروع: ${appCheckDiag.projectId} • المزود: ${appCheckDiag.providerMode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "مفتاح reCAPTCHA: ${if (appCheckDiag.hasRecaptchaKey) "موجود ✓" else "مفقود ✕"} • الحزمة: ${appCheckDiag.packageName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            diagScope.launch {
                                val res = probeAppCheckToken(forceRefresh = true)
                                appCheckProbeMsg = if (res.isSuccess) {
                                    "✓ تم الحصول على رمز App Check صالح بنجاح."
                                } else {
                                    val err = res.exceptionOrNull()?.localizedMessage ?: "خطأ غير معروف"
                                    "✕ فشل إصدار الرمز: $err"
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
                            Text("جارٍ فحص رمز App Check...")
                        } else {
                            Text("تجديد وفحص رمز App Check")
                        }
                    }
                }
            }
        }

        // Provider Selector Cards
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "اختر المزود النشط (بدون قيود داخل التطبيق)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            AiProviderType.entries.forEach { provider ->
                val isSelected = provider == active
                val isBuiltInUnconfigured = provider == AiProviderType.BUILT_IN_GEMINI && !firebaseReady
                val isReady = if (provider == AiProviderType.BUILT_IN_GEMINI) {
                    firebaseReady
                } else {
                    settings.configs[provider]?.apiKey?.isNotBlank() == true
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
                                    text = provider.displayNameAr,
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
                                            text = "OCR رؤية",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = provider.subtitleAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isBuiltInUnconfigured) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Firebase غير مهيّأ في هذه النسخة",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        } else if (isReady) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = if (!provider.requiresApiKey) "جاهز بدون مفتاح" else "مفتاح محفوظ",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Missing Firebase config notice when Built-in Gemini is selected in an APK built without google-services.json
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
                            text = "هذا الـ APK مبني بدون ملف app/google-services.json، لذلك «Gemini المدمج» غير مهيّأ هنا. للعمل فوراً بدون Firebase انتقل إلى «Gemini API (مفتاح خاص)» أو أضف الملف/السر GOOGLE_SERVICES_JSON عند بناء الـ APK في GitHub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    Button(
                        onClick = { onSelectProvider(AiProviderType.GEMINI) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("switch_to_gemini_api_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("التبديل إلى Gemini API (مفتاح خاص)")
                    }
                }
            }
        }

        // Free tier info hint banner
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
                    text = active.freeHintAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        // Base URL input (always editable for Custom, optional view for others)
        if (active == AiProviderType.CUSTOM || active == AiProviderType.OPENROUTER) {
            LtrInputWrapper {
                OutlinedTextField(
                    value = currentConfig.baseUrl,
                    onValueChange = { onUpdateBaseUrl(active, it) },
                    label = {
                        Text(
                            if (active == AiProviderType.CUSTOM) "Base URL (OpenAI-Compatible)"
                            else "OpenRouter Base URL"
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

        // API Key Input with Show/Hide toggle (only for providers requiring a manual key)
        if (active.requiresApiKey) {
            LtrInputWrapper {
                OutlinedTextField(
                    value = currentConfig.apiKey,
                    onValueChange = { onUpdateKey(active, it) },
                    label = {
                        Text("مفتاح API (${active.displayNameAr})")
                    },
                    placeholder = {
                        Text(
                            when (active) {
                                AiProviderType.BUILT_IN_GEMINI -> ""
                                AiProviderType.GEMINI -> "AIza..."
                                AiProviderType.OPENROUTER -> "sk-or-v1-..."
                                AiProviderType.DEEPSEEK -> "sk-..."
                                AiProviderType.CUSTOM -> "اختياري للخوادم المحلية (Ollama)"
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
                                contentDescription = "إظهار أو إخفاء المفتاح",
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

            // Quick preset model chips
            if (active.presetModels.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "موديلات مقترحة (اضغط للاختيار السريع)",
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
                    label = { Text("اسم الموديل (يدوي أو من المقترحات)") },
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

        // Test Connection Button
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
                Text("جارٍ اختبار الاتصال...")
            } else {
                Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("اختبار الاتصال الآن")
            }
        }

        // Connection Test Feedback Banner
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
                                    text = "زمن الاستجابة: ${connectionTestState.latencyMs} مللي ثانية",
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

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Performance & Map-Reduce Controls
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "ضبط المعالجة المرحلية والأداء الشخصي",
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("حجم الجزء الأقصى (Map-Reduce)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${settings.maxChunkWords} كلمة",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.maxChunkWords.toFloat().coerceIn(1000f, 25000f),
                            onValueChange = { onUpdateMaxChunkWords((it / 500f).roundToInt() * 500) },
                            valueRange = 1000f..25000f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Text(
                            "التطبيق لا يفرض أي حد على عدد الصفحات أو الفصول؛ الأجزاء الأكبر تعني طلبات أقل وسرعة أعلى.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Delay between requests
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("الانتظار الاختياري بين الأجزاء", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (settings.delayBetweenRequestsSec == 0) "بدون انتظار" else "${settings.delayBetweenRequestsSec} ثانية",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = settings.delayBetweenRequestsSec.toFloat().coerceIn(0f, 10f),
                            onValueChange = { onUpdateDelaySeconds(it.roundToInt()) },
                            valueRange = 0f..10f,
                            steps = 9,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                        Text(
                            "اتركه على «بدون انتظار» لأقصى سرعة، وزِده فقط لو فرض خادم المزود نفسه حداً في الدقيقة (429).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Reading font size
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("حجم خط قراءة الملخص", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${settings.summaryFontSizeSp.toInt()} sp",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.summaryFontSizeSp.coerceIn(13f, 22f),
                            onValueChange = onUpdateFontSize,
                            valueRange = 13f..22f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }
        }

        // Clear Keys Safety Control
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
                Text("مسح جميع المفاتيح المحفوظة محلياً")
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
                        "هل أنت متأكد من مسح المفاتيح؟",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { confirmClear = false }) {
                        Text("إلغاء", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                    TextButton(onClick = {
                        onClearAllKeys()
                        confirmClear = false
                    }) {
                        Text("نعم، امسح", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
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
