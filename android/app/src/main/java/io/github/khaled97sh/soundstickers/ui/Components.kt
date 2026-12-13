package io.github.khaled97sh.soundstickers.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.khaled97sh.soundstickers.R
import io.github.khaled97sh.soundstickers.audio.OggOpus

/** The app logo (same drawing as the launcher icon). */
@Composable
fun BrandMark(size: androidx.compose.ui.unit.Dp = 36.dp, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Image(painterResource(R.drawable.ic_brand_mark), null, modifier.size(size))
}

/** White card with a hairline outline: the one surface used for list rows and editor steps. */
@Composable
fun BrandCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    if (onClick != null) Surface(
        onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large, color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) { Column(content = content) }
    else Surface(modifier, shape = MaterialTheme.shapes.large, color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(content = content)
    }
}

/** A numbered step of an editor. The number turns into a check mark once the step is done. */
@Composable
fun StepCard(step: Int, title: String, done: Boolean = false, enabled: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    BrandCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                Box(
                    Modifier.size(28.dp).background(if (done) MaterialTheme.brand.success else if (enabled) c.primary else c.outlineVariant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = MaterialTheme.brand.successContainer)
                    else Text("$step", style = MaterialTheme.typography.labelMedium, color = if (enabled) c.onPrimary else c.onSurfaceVariant)
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (enabled) c.onSurface else c.onSurfaceVariant)
            }
            content()
        }
    }
}

enum class Tone { Info, Success, Warning, Error }

/** One-line status or error message with an icon, so state is never told by color alone. */
@Composable
fun StatusBanner(tone: Tone, text: String, modifier: Modifier = Modifier) {
    val b = MaterialTheme.brand; val c = MaterialTheme.colorScheme
    val (bg, fg, icon) = when (tone) {
        Tone.Info -> Triple(c.primaryContainer, c.onPrimaryContainer, Icons.Filled.Info)
        Tone.Success -> Triple(b.successContainer, b.success, Icons.Filled.CheckCircle)
        Tone.Warning -> Triple(b.warningContainer, b.warning, Icons.Filled.Warning)
        Tone.Error -> Triple(b.errorContainer, c.error, Icons.Filled.Error)
    }
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(bg).padding(Space.md),
        horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, null, Modifier.size(22.dp).padding(top = 2.dp), tint = fg)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = fg)
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, busy: Boolean = false) {
    val b = MaterialTheme.brand; val c = MaterialTheme.colorScheme
    val fg = if (enabled) b.onCta else c.onSurfaceVariant
    Row(
        modifier.fillMaxWidth().heightIn(min = Space.button).clip(MaterialTheme.shapes.large)
            .then(if (enabled) Modifier.background(b.cta) else Modifier.background(c.outlineVariant))
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = Space.xl),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.5.dp, color = fg)
        else if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = fg)
        Text(text, Modifier.padding(start = Space.sm), style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
fun TonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    FilledTonalButton(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = Space.touch + 4.dp),
        shape = MaterialTheme.shapes.large,
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp))
        Text(text, Modifier.padding(start = if (icon != null) Space.sm else 0.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun OutlineAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = Space.touch + 4.dp),
        shape = MaterialTheme.shapes.large, border = BorderStroke(1.5.dp, if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp))
        Text(text, Modifier.padding(start = if (icon != null) Space.sm else 0.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Coral disc with a speaker: marks a sticker (or a pack) that has sound. */
@Composable
fun SoundBadge(modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 24.dp) {
    val label = stringResource(R.string.sound_badge)
    Box(
        modifier.size(size).background(MaterialTheme.brand.badge, CircleShape).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(size * 0.62f), tint = MaterialTheme.brand.onBadge) }
}

/** Soft backdrop for a sticker; [dashed] draws the "add" slot. */
@Composable
fun Tile(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.brand.tile), contentAlignment = Alignment.Center) { content() }
}

/** Checkerboard that shows transparency behind a picture. */
@Composable
fun CheckerBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val a = MaterialTheme.brand.checkerA; val b = MaterialTheme.brand.checkerB
    val outline = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier.clip(MaterialTheme.shapes.large).border(1.dp, outline, MaterialTheme.shapes.large),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val cell = 14.dp.toPx()
            val cols = (size.width / cell).toInt() + 1; val rows = (size.height / cell).toInt() + 1
            for (r in 0 until rows) for (c in 0 until cols) {
                drawRect(if ((r + c) % 2 == 0) a else b, Offset(c * cell, r * cell), Size(cell, cell))
            }
        }
        content()
    }
}

/** A large dashed drop area used as the first action of an editor step. */
@Composable
fun DashedAction(text: String, icon: ImageVector, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Surface(
        onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 96.dp),
        shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    ) {
        Box(
            Modifier.fillMaxWidth().padding(Space.lg).dashedBorder(color, 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs), modifier = Modifier.padding(Space.md)) {
                Icon(icon, null, Modifier.size(32.dp), tint = color)
                Text(text, style = MaterialTheme.typography.titleSmall, color = color, textAlign = TextAlign.Center)
            }
        }
    }
}

fun Modifier.dashedBorder(color: Color, radius: androidx.compose.ui.unit.Dp): Modifier = this.then(
    Modifier.drawBehindDashed(color, radius)
)

private fun Modifier.drawBehindDashed(color: Color, radius: androidx.compose.ui.unit.Dp): Modifier =
    this.then(drawBehind {
        drawRoundRect(
            color, cornerRadius = CornerRadius(radius.toPx()),
            style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
        )
    })

/** "0.0 s" pill. */
@Composable
fun TimeChip(text: String, modifier: Modifier = Modifier, emphasized: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Box(
        modifier.clip(RoundedCornerShape(50)).background(if (emphasized) c.primary else c.surfaceVariant).padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (emphasized) c.onPrimary else c.onSurfaceVariant)
    }
}

/**
 * Two-handle cut control. Time runs left to right in every language (like a video timeline),
 * so the control is forced to LTR even in Arabic and always matches the waveform drawn above it.
 * Rules: at most [maxMs], at least [minMs].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CutRange(
    start: Float, end: Float, total: Float, maxMs: Float, minMs: Float,
    onChange: (Float, Float) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, onFinished: () -> Unit = {},
) {
    val c = MaterialTheme.colorScheme
    val startSrc = remember { MutableInteractionSource() }
    val endSrc = remember { MutableInteractionSource() }
    val thumb = DpSize(14.dp, 40.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        RangeSlider(
            value = start..end, valueRange = 0f..total, enabled = enabled, modifier = modifier,
            onValueChange = { r ->
                var a = r.start; var b = r.endInclusive
                val movedStart = a != start
                if (b - a > maxMs) { if (movedStart) b = a + maxMs else a = b - maxMs }
                if (b - a < minMs) { if (movedStart) a = (b - minMs).coerceAtLeast(0f) else b = (a + minMs).coerceAtMost(total) }
                onChange(a, b)
            },
            onValueChangeFinished = onFinished,
            startInteractionSource = startSrc, endInteractionSource = endSrc,
            startThumb = { SliderDefaults.Thumb(startSrc, thumbSize = thumb, enabled = enabled) },
            endThumb = { SliderDefaults.Thumb(endSrc, thumbSize = thumb, enabled = enabled) },
            track = { st ->
                SliderDefaults.Track(
                    st, enabled = enabled, modifier = Modifier.height(12.dp),
                    colors = SliderDefaults.colors(activeTrackColor = c.primary, inactiveTrackColor = c.outlineVariant),
                    thumbTrackGapSize = 0.dp, trackInsideCornerSize = 6.dp,
                )
            },
            colors = SliderDefaults.colors(thumbColor = c.primary, activeTrackColor = c.primary, inactiveTrackColor = c.outlineVariant),
        )
    }
}

/** Percent bar shown while a sticker is being made. [fraction] null = unknown length. */
@Composable
fun ProgressPanel(text: String, fraction: Float?, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.primaryContainer).padding(Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            if (fraction != null) Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        if (fraction != null) androidx.compose.material3.LinearProgressIndicator(
            progress = { fraction }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surface, drawStopIndicator = {},
        ) else androidx.compose.material3.LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surface,
        )
    }
}

/** Friendly empty-state picture made of vector shapes: a sticker bubble with sound waves and sparkles. */
@Composable
fun EmptyIllustration(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme; val b = MaterialTheme.brand
    Canvas(modifier.size(200.dp)) {
        val s = size.minDimension / 200f
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        // soft blob
        drawCircle(c.primaryContainer, radius = 92f * s, center = p(100f, 100f))
        // back sticker (tilted, coral)
        val back = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(p(112f, 52f).x, p(112f, 52f).y, p(168f, 108f).x, p(168f, 108f).y, CornerRadius(14f * s)))
        }
        rotate(14f, p(140f, 80f)) { drawPath(back, b.badge) }
        // main bubble
        val bubble = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(p(36f, 62f).x, p(36f, 62f).y, p(150f, 140f).x, p(150f, 140f).y, CornerRadius(28f * s)))
            moveTo(p(62f, 136f).x, p(62f, 136f).y); lineTo(p(54f, 166f).x, p(54f, 166f).y); lineTo(p(88f, 138f).x, p(88f, 138f).y); close()
        }
        drawPath(bubble, c.surface)
        drawPath(bubble, c.primary, style = Stroke(3.5f * s))
        // sound bars inside
        val heights = floatArrayOf(14f, 30f, 44f, 26f, 12f)
        heights.forEachIndexed { i, h ->
            val x = 62f + i * 15f
            drawLine(if (i == 2) b.badge else c.primary, p(x, 101f - h / 2), p(x, 101f + h / 2), strokeWidth = 8f * s, cap = StrokeCap.Round)
        }
        // sparkles
        drawCircle(c.tertiary, 5f * s, p(36f, 44f))
        drawCircle(c.secondary, 4f * s, p(170f, 150f))
        drawCircle(c.primary, 3.5f * s, p(24f, 120f))
    }
}

/** Emoji choice (1 to 3). Every cell is a 48 dp target. */
@Composable
fun EmojiPicker(chosen: List<String>, onChange: (List<String>) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text(
            if (chosen.isEmpty()) stringResource(R.string.err_emoji) else stringResource(R.string.emoji_count, chosen.size),
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
        )
        EMOJIS.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                row.forEach { e ->
                    val on = e in chosen
                    Box(
                        Modifier.weight(1f).heightIn(min = Space.touch + 8.dp).clip(MaterialTheme.shapes.medium)
                            .background(if (on) c.primaryContainer else c.surface)
                            .border(if (on) 2.dp else 1.dp, if (on) c.primary else c.outlineVariant, MaterialTheme.shapes.medium)
                            .clickable { onChange(if (on) chosen - e else if (chosen.size < 3) chosen + e else chosen) },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, style = MaterialTheme.typography.headlineSmall) }
                }
            }
        }
    }
}


/** Midnight gradient top bar used on every screen: white title and icons, so status bar icons can always be light. */
@Composable
fun BrandTopBar(title: String, onBack: () -> Unit, actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.brand.header).statusBarsPadding().heightIn(min = 64.dp).padding(horizontal = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White)
        }
        Text(title, Modifier.weight(1f).padding(horizontal = Space.xs), style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        actions()
    }
}
