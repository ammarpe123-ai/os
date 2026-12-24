package com.path.player.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.path.player.AudioStudioPanel
import com.path.player.AudioStudioSettings
import com.path.player.designsystem.OsBidiText
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.osPlayerChrome
import com.path.player.designsystem.OsRadius
import com.path.player.designsystem.OsSpatialSurface
import com.path.player.feature.player.AudioEffectSupport
import com.path.player.feature.player.AudioFocusState
import com.path.player.feature.player.AudioSurfaceInput
import com.path.player.feature.player.AudioSurfaceModel
import com.path.player.feature.player.AudioSurfacePlan
import com.path.player.ui.components.Os6PillTone
import com.path.player.ui.components.Os6StatusPill
import com.path.player.ui.components.OsPrismMark
import com.path.player.ui.components.OsSecondaryButton

/** Resolves the audio surface plan from live player state. Kept in one place for both surfaces. */
internal fun audioSurfacePlan(ui: PlayerUiState): AudioSurfacePlan = AudioSurfaceModel.plan(
    AudioSurfaceInput(
        hasMedia = ui.hasMedia,
        isAudioOnly = ui.isAudioOnly,
        isPlaying = ui.playback.isPlaying,
        suppressionReason = ui.playback.suppressionReason,
        routes = ui.audioRoute,
        volume = ui.playback.volume,
        effects = AudioEffectSupport(
            equalizer = ui.equalizerAvailable,
            bassBoost = ui.bassBoostAvailable,
            loudness = ui.loudnessAvailable
        ),
        hasTranscript = ui.dialogueCues.isNotEmpty(),
        queueSize = ui.queueSize
    )
)

/**
 * The dedicated audio-only playback stage. It renders over the Media3 surface so the existing
 * gesture host (tap-to-reveal, swipe seek, brightness/volume) keeps receiving touches unchanged;
 * this layer is purely visual and owns no pointer input.
 */
@Composable
internal fun AudioStage(ui: PlayerUiState, modifier: Modifier = Modifier) {
    val plan = audioSurfacePlan(ui)
    val chrome = osPlayerChrome()
    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(
                Brush.verticalGradient(
                    listOf(chrome.stageTop, chrome.stageMiddle, chrome.stageBottom)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            chrome.stageGlowPrimary,
                            chrome.stageGlowSecondary,
                            Color.Transparent
                        ),
                        radius = 900f
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(chrome.stageHairline),
                contentAlignment = Alignment.Center
            ) {
                OsPrismMark(size = 62.dp)
            }
            Text(
                "پخش صدا",
                color = OsPalette.auroraIce,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                ui.displayName,
                color = chrome.content,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (ui.sourceDescription.isNotBlank()) {
                Text(
                    ui.sourceDescription,
                    color = chrome.contentMuted,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val pills = buildList {
                addAll(plan.statusPills.filter { it != "صدا" })
                if (plan.focus == AudioFocusState.TRANSIENT_LOSS ||
                    plan.focus == AudioFocusState.OUTPUT_UNSUITABLE
                ) {
                    add(plan.focusLabel)
                }
            }
            if (pills.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    pills.forEach { pill ->
                        Os6StatusPill(text = pill, tone = Os6PillTone.OVERLAY)
                    }
                }
            }
            Text(
                OsBidiText.clockPair(ui.playback.positionMs, ui.playback.durationMs),
                color = chrome.content,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

/**
 * Audio surface panel used by the player's audio sheet: truthful route/focus status, the real
 * app volume, and only the effects this device actually granted.
 */
@Composable
internal fun AudioSurfacePanel(
    ui: PlayerUiState,
    onVolume: (Float) -> Unit,
    onAudioStudio: (AudioStudioSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val plan = audioSurfacePlan(ui)
    val context = LocalContext.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OsSpatialSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(OsRadius.sm),
            depth = OsDepth.RAISED,
            color = OsPalette.surface
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    "مسیر خروجی",
                    color = OsPalette.auroraIce,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = null,
                        tint = OsPalette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        plan.routeLabel,
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Text(
                    plan.routeDetail,
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    plan.routeHint,
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                OsSecondaryButton(
                    text = "تنظیمات صدای دستگاه",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_SOUND_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        OsSpatialSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(OsRadius.sm),
            depth = OsDepth.BASE,
            color = OsPalette.surface
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (plan.focus == AudioFocusState.ACTIVE) {
                        Icons.AutoMirrored.Outlined.VolumeUp
                    } else {
                        Icons.AutoMirrored.Outlined.VolumeOff
                    },
                    contentDescription = null,
                    tint = when (plan.focus) {
                        AudioFocusState.TRANSIENT_LOSS, AudioFocusState.OUTPUT_UNSUITABLE -> OsPalette.warning
                        AudioFocusState.ACTIVE -> OsPalette.success
                        else -> OsPalette.textMuted
                    },
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        plan.focusLabel,
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        plan.focusHint,
                        color = OsPalette.textMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        OsSpatialSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(OsRadius.sm),
            depth = OsDepth.BASE,
            color = OsPalette.surface
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "بلندی صدای برنامه",
                        color = OsPalette.textPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        plan.volumeLabel,
                        color = OsPalette.accent,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Slider(
                    value = plan.volume,
                    onValueChange = { onVolume(it) },
                    valueRange = 0f..1f,
                    enabled = plan.volumeEnabled,
                    modifier = Modifier.semantics {
                        contentDescription = "بلندی صدای برنامه"
                    }
                )
                Text(
                    "این بلندی فقط روی پخش OS اثر دارد و صدای سیستم را تغییر نمی‌دهد.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        OsSpatialSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(OsRadius.sm),
            depth = OsDepth.BASE,
            color = OsPalette.surface
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    "افکت‌های صوتی این دستگاه",
                    color = OsPalette.auroraIce,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    plan.effectsSummary,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
                plan.effectRows.forEach { row ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (row.available) Icons.Outlined.Check else Icons.Outlined.Close,
                            contentDescription = null,
                            tint = if (row.available) OsPalette.success else OsPalette.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Column {
                            Text(
                                row.label,
                                color = OsPalette.textPrimary,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                row.hint,
                                color = OsPalette.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
        AudioStudioPanel(
            settings = ui.audioStudioSettings,
            bands = ui.audioStudioBands,
            equalizerAvailable = ui.equalizerAvailable,
            bassBoostAvailable = ui.bassBoostAvailable,
            loudnessAvailable = ui.loudnessAvailable,
            onSettingsChange = onAudioStudio
        )
    }
}
