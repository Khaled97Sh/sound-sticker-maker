package io.github.khaled97sh.soundstickers.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.github.khaled97sh.soundstickers.R
import io.github.khaled97sh.soundstickers.audio.AudioCodec
import io.github.khaled97sh.soundstickers.audio.Clip
import io.github.khaled97sh.soundstickers.audio.Mic
import io.github.khaled97sh.soundstickers.audio.OggOpus
import io.github.khaled97sh.soundstickers.audio.Pcm
import io.github.khaled97sh.soundstickers.audio.Speaker
import io.github.khaled97sh.soundstickers.data.PackStore
import io.github.khaled97sh.soundstickers.image.StickerImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val EMOJIS = listOf("😂", "🤣", "😍", "❤️", "😮", "😢", "😡", "👍", "👏", "🎉", "🔥", "🙏", "😎", "🤔", "😴", "😅")
private val TEXT_COLORS = listOf(Color.White, Color(0xFFFFD600), Color(0xFFFF3B30), Color(0xFF34C759), Color(0xFF0A84FF), Color.Black)
private const val MIN_SOUND_MS = 200f

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(store: PackStore, packId: String, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var image by remember { mutableStateOf<Bitmap?>(null) }
    var textDialog by remember { mutableStateOf(false) }

    var clip by remember { mutableStateOf<Clip?>(null) }
    var start by remember { mutableFloatStateOf(0f) }
    var end by remember { mutableFloatStateOf(0f) }
    var cutLong by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var recMs by remember { mutableLongStateOf(0L) }
    var level by remember { mutableFloatStateOf(0f) }

    var emojis by remember { mutableStateOf(listOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    BackHandler { recording = false; Speaker.stop(); onDone() }
    DisposableEffect(Unit) { onDispose { recording = false; Speaker.stop() } }

    fun setClip(c: Clip) {
        clip = c
        start = 0f
        end = minOf(c.durationMs, OggOpus.MAX_MS).toFloat()
        cutLong = c.durationMs >= AudioCodec.MAX_INPUT_MS - 500
    }

    val errAudio = stringResource(R.string.err_audio)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            busy = true
            runCatching { withContext(Dispatchers.IO) { StickerImage.fit(StickerImage.load(ctx, uri)) } }
                .onSuccess { image = it; error = null }.onFailure { error = it.message }
            busy = false
        }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            busy = true
            runCatching { withContext(Dispatchers.IO) { AudioCodec.decode(ctx, uri) } }
                .onSuccess { if (it.samples.isEmpty()) error = errAudio.format("0 s") else { setClip(it); error = null } }
                .onFailure { error = errAudio.format(it.message ?: it.javaClass.simpleName) }
            busy = false
        }
    }

    fun startRecording() {
        Speaker.stop()
        recording = true; recMs = 0; level = 0f
        scope.launch {
            val c = Mic.record({ recording }) { ms, l -> recMs = ms; level = l }
            recording = false
            if (c.samples.isNotEmpty()) setClip(c)
        }
    }

    val micDenied = stringResource(R.string.mic_denied)
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else error = micDenied
    }

    val errImage = stringResource(R.string.err_image)
    val errEmoji = stringResource(R.string.err_emoji)
    val errNoOpus = stringResource(R.string.err_no_opus)
    val errSave = stringResource(R.string.err_save)
    fun save() {
        val img = image ?: run { error = errImage; return }
        if (emojis.isEmpty()) { error = errEmoji; return }
        val c = clip; val a = start.toLong(); val b = end.toLong()
        busy = true; error = null
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val webp = StickerImage.webp(img)
                    val opus = c?.let {
                        if (!AudioCodec.hasOpusEncoder()) error(errNoOpus)
                        val bytes = AudioCodec.encodeOpus(Pcm.prepare(it, a, b))
                        val check = OggOpus.check(bytes)
                        if (!check.ok) error(check.problem ?: "bad sound")
                        bytes
                    }
                    store.addSticker(packId, webp, opus, emojis, StickerImage::tray)
                }
            }
            busy = false
            result.onSuccess { onDone() }.onFailure { error = errSave.format(it.message ?: it.javaClass.simpleName) }
        }
    }

    val seconds = stringResource(R.string.seconds_short)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BrandTopBar(stringResource(R.string.editor_title), { recording = false; Speaker.stop(); onDone() })
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    error?.let { StatusBanner(Tone.Error, it) }
                    if (busy) ProgressPanel(stringResource(R.string.saving), null)
                    PrimaryButton(
                        stringResource(if (busy) R.string.saving else R.string.save), { save() },
                        enabled = !busy && !recording, busy = busy, icon = if (busy) null else Icons.Filled.Check,
                    )
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            // 1. Picture
            StepCard(1, stringResource(R.string.title_image), done = image != null) {
                CheckerBox(Modifier.size(200.dp).align(Alignment.CenterHorizontally)) {
                    image?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(Space.sm)) }
                        ?: Icon(Icons.Filled.Image, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlineAction(stringResource(R.string.choose_photo), { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f), icon = Icons.Filled.Image)
                    OutlineAction(stringResource(R.string.text_sticker), { textDialog = true }, Modifier.weight(1f), icon = Icons.Filled.TextFields)
                }
            }

            // 2. Sound (optional)
            StepCard(2, stringResource(R.string.title_sound), done = clip != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    if (recording) {
                        PrimaryButton(stringResource(R.string.stop), { recording = false }, Modifier.weight(1f), icon = Icons.Filled.Stop)
                    } else {
                        OutlineAction(stringResource(R.string.record), {
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecording()
                            else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }, Modifier.weight(1f), enabled = !busy, icon = Icons.Filled.Mic)
                    }
                    OutlineAction(stringResource(R.string.choose_audio), { audioPicker.launch(arrayOf("audio/*", "video/*")) }, Modifier.weight(1f), enabled = !recording && !busy, icon = Icons.Filled.AudioFile)
                }
                if (recording) {
                    ProgressPanel(stringResource(R.string.recording, recMs / 1000f), (recMs / OggOpus.MAX_MS.toFloat()).coerceIn(0f, 1f))
                    LinearProgressIndicator(
                        progress = { level }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.outlineVariant, drawStopIndicator = {},
                    )
                }
                val c = clip
                if (c != null && !recording) {
                    val total = c.durationMs.toFloat()
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Waveform(c, start / total, end / total) }
                    CutRange(
                        start, end, total, OggOpus.MAX_MS.toFloat(), MIN_SOUND_MS,
                        onChange = { a, b -> start = a; end = b },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text(stringResource(R.string.selection, start / 1000, end / 1000, (end - start) / 1000), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TimeChip(seconds.format((end - start) / 1000), emphasized = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        TonalButton(stringResource(R.string.play), {
                            val a = start.toLong(); val b = end.toLong()
                            scope.launch { Speaker.play(withContext(Dispatchers.Default) { Pcm.prepare(c, a, b) }) }
                        }, Modifier.weight(1f), icon = Icons.Filled.PlayArrow)
                        OutlineAction(stringResource(R.string.remove_sound), { Speaker.stop(); clip = null }, Modifier.weight(1f), icon = Icons.AutoMirrored.Filled.VolumeOff)
                    }
                    Text(stringResource(R.string.drag_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (cutLong) Text(stringResource(R.string.long_file), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // 3. Emoji
            StepCard(3, stringResource(R.string.title_emoji), done = emojis.isNotEmpty()) {
                EmojiPicker(emojis) { emojis = it }
            }
        }
    }

    if (textDialog) TextStickerDialog(onDismiss = { textDialog = false }) { text, color ->
        textDialog = false
        image = StickerImage.text(text, color.toArgb())
        error = null
    }
}

@Composable
private fun Waveform(c: Clip, from: Float, to: Float) {
    val peaks = remember(c) { Pcm.peaks(c, 96) }
    val on = MaterialTheme.colorScheme.primary
    val off = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(64.dp)) {
        val step = size.width / peaks.size
        val mid = size.height / 2
        peaks.forEachIndexed { i, p ->
            val x = i * step + step / 2
            val h = maxOf(2f, p * size.height * 0.95f) / 2
            val frac = (i + 0.5f) / peaks.size
            drawLine(if (frac in from..to) on else off, Offset(x, mid - h), Offset(x, mid + h), strokeWidth = step * 0.6f, cap = StrokeCap.Round)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextStickerDialog(onDismiss: () -> Unit, onOk: (String, Color) -> Unit) {
    var text by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(TEXT_COLORS.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.text_sticker)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(text, { text = it.take(60) }, label = { Text(stringResource(R.string.text_hint)) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TEXT_COLORS.forEach { c ->
                        Box(
                            Modifier.size(Space.touch).clip(CircleShape).background(c)
                                .border(if (c == color) 3.dp else 1.dp, if (c == color) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { color = c },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onOk(text.trim(), color) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
