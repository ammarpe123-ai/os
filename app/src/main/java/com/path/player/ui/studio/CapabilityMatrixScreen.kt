package com.path.player.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDimens
import com.path.player.designsystem.OsIdentity
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsSpacing
import com.path.player.os4.AndroidMediaCapabilityProbe
import com.path.player.os4.MediaCapabilityReport
import com.path.player.os4.OsFeatureCatalog
import com.path.player.os4.OsFeaturePillar
import com.path.player.os4.OsFeatureStatus
import com.path.player.ui.components.Os6PageHeader
import com.path.player.ui.components.OsSectionHeader
import com.path.player.ui.components.OsStatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders the real feature catalog and the probed device capability report. This screen is
 * the proof that the product does not claim capabilities it cannot run.
 */
@Composable
internal fun CapabilityMatrixScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var report by remember { mutableStateOf<MediaCapabilityReport?>(null) }

    LaunchedEffect(context) {
        report = withContext(Dispatchers.Default) {
            runCatching { AndroidMediaCapabilityProbe.probe(context) }.getOrNull()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OsDimens.screenPadding,
            end = OsDimens.screenPadding,
            top = 8.dp,
            bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Os6PageHeader(
                eyebrow = OsIdentity.EYEBROW_STUDIO,
                title = "قابلیت‌های OS 4.0",
                subtitle = "وضعیت واقعی هر قابلیت و توان رمزگشای همین دستگاه",
                onBack = onBack
            )
        }
        item {
            StudioCard {
                Text(
                    "این فهرست از همان کاتالوگ کدی ساخته می‌شود که قابلیت‌ها را اجرا می‌کند. " +
                        "هیچ موردی «فعال» نشان داده نمی‌شود مگر آنکه مسیر کد و آزمون آن وجود داشته باشد.",
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OsStatusPill("${OsFeatureCatalog.count(OsFeatureStatus.IMPLEMENTED)} پیاده‌شده")
                    OsStatusPill(
                        "${OsFeatureCatalog.count(OsFeatureStatus.PARTIAL)} وابسته به دستگاه",
                        positive = false
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OsStatusPill(
                        "${OsFeatureCatalog.count(OsFeatureStatus.EXPERIMENTAL)} آزمایشی",
                        positive = false
                    )
                    OsStatusPill(
                        "${OsFeatureCatalog.count(OsFeatureStatus.UNAVAILABLE) + OsFeatureCatalog.count(OsFeatureStatus.PLANNED)} در دسترس نیست",
                        positive = false
                    )
                }
            }
        }

        item { OsSectionHeader("دستگاه", eyebrow = "دستگاه") }
        item {
            StudioCard {
                val lines = report?.summaryLines() ?: listOf("در حال خواندن قابلیت‌های دستگاه…")
                lines.forEach { line ->
                    Text(
                        OsBidiText.isolateLtr(line),
                        color = OsPalette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        OsFeaturePillar.entries.forEach { pillar ->
            item { OsSectionHeader(pillar.label, eyebrow = pillar.name) }
            val features = OsFeatureCatalog.byPillar(pillar)
            features.forEach { feature ->
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(OsPalette.card, RoundedCornerShape(14.dp))
                            .padding(OsSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(OsSpacing.xs)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                feature.title,
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            OsStatusPill(
                                feature.status.label,
                                positive = feature.status == OsFeatureStatus.IMPLEMENTED
                            )
                        }
                        Text(
                            feature.summary,
                            color = OsPalette.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            OsBidiText.isolateLtr("دلیل: ${feature.evidence}"),
                            color = OsPalette.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                        feature.blocker?.let { blocker ->
                            Text(
                                "مانع: $blocker",
                                color = OsPalette.warning,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}
