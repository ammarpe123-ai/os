package com.path.player.ui.ags

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.LocalOsDensity
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIconography
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.OsSpacing
import com.path.player.graphics.AgsAmbient
import com.path.player.graphics.AgsCapabilityProbe
import com.path.player.graphics.AgsConfiguration
import com.path.player.graphics.AgsDepth
import com.path.player.graphics.AgsControlCatalog
import com.path.player.graphics.AgsDeviceCapabilities
import com.path.player.graphics.AgsGlass
import com.path.player.graphics.AgsMotion
import com.path.player.graphics.AgsProfileId
import com.path.player.graphics.AgsRendererCatalog
import com.path.player.graphics.AgsTechEntry
import com.path.player.graphics.AgsTechStatus
import com.path.player.graphics.AgsTuning
import com.path.player.graphics.AgsVignette
import com.path.player.ui.components.Aurora3Dialog
import com.path.player.ui.components.AuroraNotice
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.Os6PillTone
import com.path.player.ui.components.Os6StatusPill
import com.path.player.ui.components.OsInlineState
import com.path.player.ui.components.OsInlineTone
import com.path.player.ui.components.OsSectionCard
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsSegmentedControl
import com.path.player.ui.components.OsStatTile
import com.path.player.ui.components.OsStatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class AgsPage { OVERVIEW, PROFILES, DIAGNOSTICS, COMPATIBILITY }

/**
 * AGS — the Aurora Graphics & Spatial control center. A first-class, phone-first area built
 * from the OS design system. Every applied control maps to a real setting; every unsupported
 * technology or effect is shown with a truthful reason instead of a dead toggle.
 */
@Composable
internal fun AgsScreen(
    state: AgsUiState,
    actions: AgsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf(AgsPage.OVERVIEW) }
    var pendingProfile by remember { mutableStateOf<AgsProfileId?>(null) }

    var capabilities by remember { mutableStateOf<AgsDeviceCapabilities?>(null) }
    var capabilityError by remember { mutableStateOf<String?>(null) }
    var probeAttempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(probeAttempt) {
        capabilities = null
        capabilityError = null
        val probed = withContext(Dispatchers.IO) {
            runCatching { AgsCapabilityProbe.probe(context) }.getOrNull()
        }
        capabilities = probed
        if (probed == null) {
            capabilityError = "خواندن اطلاعات گرافیکی دستگاه ممکن نشد. دوباره تلاش کن."
        }
    }

    BackHandler(enabled = page != AgsPage.OVERVIEW) { page = AgsPage.OVERVIEW }

    val headerBack: () -> Unit = { if (page == AgsPage.OVERVIEW) onBack() else page = AgsPage.OVERVIEW }

    val density = LocalOsDensity.current
    val caps = capabilities
    val contentPadding = PaddingValues(
        start = OsDimens.screenPadding(density),
        end = OsDimens.screenPadding(density),
        top = 14.dp,
        bottom = 120.dp
    )
    val gap = OsDimens.cardGap(density)

    when (page) {
        AgsPage.OVERVIEW -> LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            item {
                AgsHeader(
                    title = "مرکز گرافیک AGS",
                    subtitle = "ظاهر، عمق و جلوه‌ها — روی همین دستگاه",
                    onBack = headerBack
                )
            }
            item { EnvironmentCard(caps, capabilityError, state, onRetry = { probeAttempt++ }) }
            item { ActiveProfileCard(state, onManageProfiles = { page = AgsPage.PROFILES }) }
            item { ScopeNotice() }
            item {
                TechnologySection(
                    caps = caps,
                    onOpenCompatibility = { page = AgsPage.COMPATIBILITY }
                )
            }
            item {
                DiagnosticsEntry(
                    onOpenDiagnostics = { page = AgsPage.DIAGNOSTICS },
                    onOpenCompatibility = { page = AgsPage.COMPATIBILITY }
                )
            }
        }

        AgsPage.PROFILES -> ProfilesPage(
            state = state,
            actions = actions,
            headerBack = headerBack,
            contentPadding = contentPadding,
            gap = gap,
            onRequestActivate = { profile ->
                if (profile == state.activeProfile) {
                    // Already active: nothing to confirm.
                } else {
                    pendingProfile = profile
                }
            }
        )

        AgsPage.DIAGNOSTICS -> DiagnosticsPage(
            caps = caps,
            capabilityError = capabilityError,
            onRetry = { probeAttempt++ },
            headerBack = headerBack,
            contentPadding = contentPadding,
            gap = gap
        )

        AgsPage.COMPATIBILITY -> CompatibilityPage(
            headerBack = headerBack,
            contentPadding = contentPadding,
            gap = gap,
            onOpenProfiles = { page = AgsPage.PROFILES }
        )
    }

    pendingProfile?.let { profile ->
        Aurora3Dialog(
            title = "اعمال پروفایل «${profile.label}»؟",
            message = "این کار ظاهر گرافیکی فعلی را با پیکربندی پروفایل «${profile.label}» " +
                "جایگزین می‌کند. تنظیمات ذخیره‌شدهٔ پروفایل‌های دیگر دست‌نخورده می‌مانند.",
            confirmLabel = "اعمال پروفایل",
            onConfirm = {
                actions.onActivateProfile(profile)
                pendingProfile = null
            },
            dismissLabel = "انصراف",
            onDismiss = { pendingProfile = null }
        )
    }
}

@Composable
private fun AgsHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Os6PageHeader(
        eyebrow = "گرافیک و فضای بصری",
        title = title,
        subtitle = subtitle,
        onBack = onBack
    )
}

@Composable
private fun EnvironmentCard(
    caps: AgsDeviceCapabilities?,
    error: String?,
    state: AgsUiState,
    onRetry: () -> Unit
) {
    OsSectionCard(
        title = "محیط گرافیکی",
        subtitle = "خوانده‌شده از GPU و سکوی همین دستگاه",
        icon = OsIconography.aspectRatio
    ) {
        if (error != null) {
            OsInlineState(message = error, tone = OsInlineTone.ERROR)
            OutlinedButton(onClick = onRetry) { Text("تلاش دوباره") }
            return@OsSectionCard
        }
        if (caps == null) {
            OsInlineState(message = "در حال خواندن اطلاعات GPU…", tone = OsInlineTone.LOADING)
            return@OsSectionCard
        }
        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            OsStatTile(
                value = caps.gpuRenderer ?: "نامشخص",
                label = "رندرر GPU",
                modifier = Modifier.weight(1f)
            )
            OsStatTile(
                value = caps.glEsVersion.ifBlank { "نامشخص" },
                label = "نسخهٔ OpenGL ES",
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            OsStatTile(
                value = if (caps.vulkanSupported) "پشتیبانی" else "ندارد",
                label = "Vulkan",
                modifier = Modifier.weight(1f)
            )
            OsStatTile(
                value = if (caps.hdrDecodeSupported) "پشتیبانی" else "ندارد",
                label = "رمزگشایی HDR",
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            "معماری: " + OsBidiText.isolateLtr(caps.supportedAbis.ifEmpty { listOf("نامشخص") }.joinToString("، ")),
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelSmall
        )
        Text(
            "پروفایل فعال: ${state.activeProfile.label}" +
                (if (AgsTuning.isIdentity(state.activeConfig)) " (بدون تغییر محسوس)" else ""),
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun ActiveProfileCard(state: AgsUiState, onManageProfiles: () -> Unit) {
    val config = state.activeConfig
    OsSectionCard(
        title = "پروفایل فعال",
        subtitle = state.activeProfile.description,
        icon = OsIconography.tools,
        trailing = { Os6StatusPill(text = state.activeProfile.label, tone = Os6PillTone.ACCENT) }
    ) {
        ConfigSummary(config)
        OutlinedButton(onClick = onManageProfiles, modifier = Modifier.fillMaxWidth()) {
            Text("مدیریت و ویرایش پروفایل‌ها")
        }
    }
}

@Composable
private fun ConfigSummary(config: AgsConfiguration) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SummaryRow("پویانمایی", config.motion.label)
        SummaryRow("نورپردازی محیطی", config.ambient.label)
        SummaryRow("شفافیت شیشه", config.glass.label)
        SummaryRow("عمق سطوح", config.depth.label)
        SummaryRow("قاب لبه", config.vignette.label)
    }
}

/**
 * A live miniature of the profile drawn from the same numbers the theme applies, so the picker
 * cannot advertise a look the profile does not produce. Decorative: the label and the summary
 * rows below carry the meaning for screen readers.
 */
@Composable
private fun ProfilePreview(config: AgsConfiguration) {
    val tuning = AgsTuning.toGraphicsTuning(config)
    val ambient = tuning.normalizedAmbient
    val glass = tuning.normalizedGlass
    val depth = tuning.normalizedDepth
    val vignette = tuning.normalizedVignette
    val shape = RoundedCornerShape(OsRadius.sm)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(shape)
            .background(OsPalette.surfaceSunken)
    ) {
        if (ambient > 0f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            listOf(
                                OsPalette.accentGlow.copy(alpha = (0.30f * ambient).coerceIn(0f, 0.45f)),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        if (vignette > 0f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = vignette))
                        )
                    )
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .width(112.dp)
                .height(32.dp)
                .then(
                    if (depth > 0f) {
                        Modifier.shadow(elevation = (6f * depth).dp, shape = RoundedCornerShape(10.dp), clip = false)
                    } else {
                        Modifier
                    }
                )
                .clip(RoundedCornerShape(10.dp))
                .background(OsPalette.glassSurface.copy(alpha = (0.95f * glass).coerceIn(0.35f, 1f)))
                .border(BorderStroke(1.dp, OsPalette.glassBorder), RoundedCornerShape(10.dp))
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, color = OsPalette.textPrimary, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * States the architectural boundary in the place the user will look for a video control:
 * AGS tunes the interface only, and video fit lives in the player.
 */
@Composable
private fun ScopeNotice() {
    AuroraNotice(
        title = "AGS فقط ظاهر رابط را تغییر می‌دهد",
        message = "تنظیمات پروفایل روی نقاشی رابط اثر می‌گذارند: درخشش، شیشه، عمق، قاب و پویانمایی. " +
            "تناسب تصویر، برش، رمزگشا و رنگ ویدیو هرگز از این‌جا تغییر نمی‌کنند؛ " +
            "تناسب تصویر از کنترل پخش‌کننده و تنظیمات تغییر می‌کند."
    )
}

@Composable
private fun TechnologySection(caps: AgsDeviceCapabilities?, onOpenCompatibility: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
        OsSectionHeader(title = "فناوری‌های رندر", eyebrow = "دسته‌بندی")
        OsSectionCard(
            title = "چیزی که واقعاً در حال اجراست",
            subtitle = "این فناوری‌ها هم‌رده نیستند؛ نقش هرکدام متفاوت است",
            icon = OsIconography.info
        ) {
            val entries = caps?.let { AgsRendererCatalog.classify(it) }
                ?: AgsRendererCatalog.classify(AgsDeviceCapabilities.unknown(1))
            entries.forEach { entry -> TechRow(entry) }
            TextButton(onClick = onOpenCompatibility) {
                Text("سازگاری و کنترل‌های در دسترس", color = OsPalette.accent)
            }
        }
    }
}

@Composable
private fun TechRow(entry: AgsTechEntry) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                entry.tech.label,
                color = OsPalette.textPrimary,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Os6StatusPill(text = entry.tech.role.label, tone = Os6PillTone.NEUTRAL)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Os6StatusPill(text = entry.status.label, tone = techTone(entry.status))
        }
        Text(entry.detail, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
    }
}

private fun techTone(status: AgsTechStatus): Os6PillTone = when (status) {
    AgsTechStatus.ACTIVE -> Os6PillTone.SUCCESS
    AgsTechStatus.PLATFORM_AVAILABLE, AgsTechStatus.DEVICE_DEPENDENT -> Os6PillTone.ACCENT
    AgsTechStatus.NOT_INTEGRATED, AgsTechStatus.UNAVAILABLE -> Os6PillTone.WARNING
}

@Composable
private fun DiagnosticsEntry(onOpenDiagnostics: () -> Unit, onOpenCompatibility: () -> Unit) {
    OsSectionCard(
        title = "عیب‌یابی و سازگاری",
        subtitle = "قابلیت‌های واقعی دستگاه و زمان فریم اندازه‌گیری‌شده",
        icon = OsIconography.warning
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
            OutlinedButton(onClick = onOpenDiagnostics, modifier = Modifier.weight(1f)) {
                Text("عیب‌یابی")
            }
            OutlinedButton(onClick = onOpenCompatibility, modifier = Modifier.weight(1f)) {
                Text("سازگاری")
            }
        }
    }
}

@Composable
private fun ProfilesPage(
    state: AgsUiState,
    actions: AgsActions,
    headerBack: () -> Unit,
    contentPadding: PaddingValues,
    gap: androidx.compose.ui.unit.Dp,
    onRequestActivate: (AgsProfileId) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        item {
            AgsHeader(
                title = "پروفایل‌های گرافیکی",
                subtitle = "هر پروفایل پیکربندی مستقل و ذخیره‌شدهٔ خودش را دارد",
                onBack = headerBack
            )
        }
        items(AgsProfileId.entries.toList()) { profile ->
            val config = state.ags.configFor(profile)
            val isActive = profile == state.activeProfile
            OsSectionCard(
                title = profile.label,
                subtitle = profile.description,
                icon = OsIconography.tools,
                trailing = {
                    if (isActive) Os6StatusPill(text = "فعال", tone = Os6PillTone.SUCCESS)
                }
            ) {
                ProfilePreview(config)
                ConfigSummary(config)
                Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                    OutlinedButton(
                        onClick = { onRequestActivate(profile) },
                        enabled = !isActive,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isActive) "همین حالا فعال است" else "فعال‌سازی")
                    }
                    OutlinedButton(
                        onClick = { expanded = if (expanded == profile.storageValue) null else profile.storageValue },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (expanded == profile.storageValue) "بستن ویرایش" else "ویرایش")
                    }
                }
                if (expanded == profile.storageValue) {
                    Spacer(Modifier.height(OsSpacing.xs))
                    ProfileEditor(profile = profile, config = config, onUpdate = actions.onUpdateConfig)
                }
            }
        }
    }
}

@Composable
private fun ProfileEditor(
    profile: AgsProfileId,
    config: AgsConfiguration,
    onUpdate: (AgsProfileId, AgsConfiguration) -> Unit
) {
    Text("کیفیت پویانمایی", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
    OsSegmentedControl(
        options = AgsMotion.entries.toList(),
        selected = config.motion,
        label = { it.label },
        onSelect = { onUpdate(profile, config.copy(motion = it)) }
    )
    Text("نورپردازی محیطی", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
    OsSegmentedControl(
        options = AgsAmbient.entries.toList(),
        selected = config.ambient,
        label = { it.label },
        onSelect = { onUpdate(profile, config.copy(ambient = it)) }
    )
    Text("شفافیت شیشه", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
    OsSegmentedControl(
        options = AgsGlass.entries.toList(),
        selected = config.glass,
        label = { it.label },
        onSelect = { onUpdate(profile, config.copy(glass = it)) }
    )
    Text("عمق سطوح", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
    OsSegmentedControl(
        options = AgsDepth.entries.toList(),
        selected = config.depth,
        label = { it.label },
        onSelect = { onUpdate(profile, config.copy(depth = it)) }
    )
    Text("قاب لبه", color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
    OsSegmentedControl(
        options = AgsVignette.entries.toList(),
        selected = config.vignette,
        label = { it.label },
        onSelect = { onUpdate(profile, config.copy(vignette = it)) }
    )
    if (profile == AgsProfileId.CUSTOM) {
        Text(
            "پروفایل سفارشی مستقل است؛ تغییر آن پروفایل‌های دیگر را تغییر نمی‌دهد.",
            color = OsPalette.textMuted,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun DiagnosticsPage(
    caps: AgsDeviceCapabilities?,
    capabilityError: String?,
    onRetry: () -> Unit,
    headerBack: () -> Unit,
    contentPadding: PaddingValues,
    gap: androidx.compose.ui.unit.Dp
) {
    val frameStats = rememberUiFrameStats(enabled = true)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        item {
            AgsHeader(
                title = "عیب‌یابی گرافیک",
                subtitle = "هر عدد از دستگاه خوانده یا اندازه‌گیری شده است",
                onBack = headerBack
            )
        }
        item {
            OsSectionCard(
                title = "قابلیت‌های دستگاه",
                subtitle = "از EGL، PackageManager و MediaCodecList",
                icon = OsIconography.info
            ) {
                if (capabilityError != null) {
                    OsInlineState(message = capabilityError, tone = OsInlineTone.ERROR)
                    OutlinedButton(onClick = onRetry) { Text("تلاش دوباره") }
                } else if (caps == null) {
                    OsInlineState(message = "در حال خواندن اطلاعات GPU…", tone = OsInlineTone.LOADING)
                } else {
                    DiagnosticRow("رندرر GPU", caps.gpuRenderer ?: "نامشخص")
                    DiagnosticRow("سازندهٔ GPU", caps.gpuVendor ?: "نامشخص")
                    DiagnosticRow("نسخهٔ GL", caps.glVersion ?: "نامشخص")
                    DiagnosticRow("نسخهٔ OpenGL ES", caps.glEsVersion.ifBlank { "نامشخص" })
                    DiagnosticRow("Vulkan", if (caps.vulkanSupported) "پشتیبانی می‌شود" else "پشتیبانی نمی‌شود")
                    DiagnosticRow("رمزگشایی HDR", if (caps.hdrDecodeSupported) "پشتیبانی می‌شود" else "پشتیبانی نمی‌شود")
                    DiagnosticRow("تصویر در تصویر", if (caps.pictureInPictureSupported) "پشتیبانی می‌شود" else "پشتیبانی نمی‌شود")
                    DiagnosticRow("معماری", caps.supportedAbis.ifEmpty { listOf("نامشخص") }.joinToString("، "))
                    DiagnosticRow("سطح API", caps.probedOnApi.toString())
                }
            }
        }
        item {
            OsSectionCard(
                title = "زمان فریم رابط کاربری",
                subtitle = "فقط تا وقتی این صفحه باز است اندازه‌گیری می‌شود",
                icon = OsIconography.speed
            ) {
                if (frameStats.measured) {
                    Row(horizontalArrangement = Arrangement.spacedBy(OsSpacing.sm)) {
                        OsStatTile(
                            value = String.format(java.util.Locale.US, "%.0f", frameStats.averageFps),
                            label = "فریم بر ثانیه",
                            modifier = Modifier.weight(1f)
                        )
                        OsStatTile(
                            value = String.format(java.util.Locale.US, "%.1f ms", frameStats.p95FrameMs),
                            label = "فریم ۹۵٪",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        "میانگین روی ${frameStats.sampleCount} فریم اخیر رابط کاربری.",
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                } else {
                    OsInlineState(message = "در حال اندازه‌گیری فریم‌ها…", tone = OsInlineTone.LOADING)
                }
                Text(
                    "این عدد نرخ فریم رابط کاربری است، نه نرخ رمزگشایی ویدیو.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        item {
            OsSectionCard(
                title = "جمع‌آوری نمی‌شود",
                subtitle = "OS این معیارها را اندازه‌گیری یا ارسال نمی‌کند",
                icon = OsIconography.warning
            ) {
                NotCollectedRow("نرخ فریم رمزگشای ویدیو")
                NotCollectedRow("بار پردازندهٔ گرافیکی (GPU)")
                NotCollectedRow("دما و محدودسازی حرارتی")
                NotCollectedRow("هیچ داده‌ای به بیرون ارسال نمی‌شود")
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(OsBidiText.isolateLtr(value), color = OsPalette.textPrimary, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun NotCollectedRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("•", color = OsPalette.warning, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(OsSpacing.sm))
        Text(text, color = OsPalette.textSecondary, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CompatibilityPage(
    headerBack: () -> Unit,
    contentPadding: PaddingValues,
    gap: androidx.compose.ui.unit.Dp,
    onOpenProfiles: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        item {
            AgsHeader(
                title = "سازگاری و کنترل‌ها",
                subtitle = "چه چیزی واقعاً اعمال می‌شود و چه چیزی نه",
                onBack = headerBack
            )
        }
        item {
            OsSectionCard(
                title = "کنترل‌های اعمال‌شده",
                subtitle = "این‌ها روی ظاهر یا پخش زنده اثر می‌گذارند",
                icon = OsIconography.success
            ) {
                AgsControlCatalog.applied.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Text(entry.detail, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.width(OsSpacing.sm))
                        OsStatusPill(text = entry.status.label, positive = true)
                    }
                }
                TextButton(onClick = onOpenProfiles) {
                    Text("ویرایش در پروفایل‌ها", color = OsPalette.accent)
                }
            }
        }
        item {
            OsSectionCard(
                title = "کنترل‌های پخش‌کننده",
                subtitle = "واقعی‌اند، اما مال پخش‌کننده‌اند و AGS آن‌ها را تغییر نمی‌دهد",
                icon = OsIconography.movie
            ) {
                AgsControlCatalog.playerOwned.forEach { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(entry.title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Os6StatusPill(text = entry.status.label, tone = Os6PillTone.NEUTRAL)
                        }
                        Text(entry.detail, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            OsSectionCard(
                title = "کنترل‌های اعمال‌نشده",
                subtitle = "به‌جای جعبه‌های بی‌اثر، دلیل واقعی را می‌بینی",
                icon = OsIconography.warning
            ) {
                AgsControlCatalog.informational.forEach { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(entry.title, color = OsPalette.textPrimary, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Os6StatusPill(text = "اعمال نمی‌شود", tone = Os6PillTone.WARNING)
                        }
                        Text(entry.detail, color = OsPalette.textMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Text(
                "OS فقط فناوری‌هایی را فعال نشان می‌دهد که واقعاً در مسیر پخش یا رابط استفاده می‌شوند. " +
                    "Filament و ANGLE در این نسخه یکپارچه نشده‌اند و Vulkan به‌عنوان بک‌اند پخش به‌کار نمی‌رود. " +
                    "AGS هیچ موتور گرافیکی سفارشی، بک‌اند Vulkan یا خط لولهٔ سایه‌زن ندارد؛ " +
                    "همهٔ کنترل‌های آن جلوه‌های رابط با Compose هستند و خط لولهٔ ویدیو دست‌نخورده می‌ماند.",
                color = OsPalette.textMuted,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
