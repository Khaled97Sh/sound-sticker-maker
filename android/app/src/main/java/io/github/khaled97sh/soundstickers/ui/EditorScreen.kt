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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.editor_title)) },
                navigationIcon = { IconButton(onClick = { recording = false; Speaker.stop(); onDone() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp)) }
                Button(onClick = { save() }, enabled = !busy && !recording, modifier = Modifier.fillMaxWidth()) {
                    if (busy) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Text("  " + stringResource(R.string.saving)) }
                    else Text(stringResource(R.string.save))
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Picture
            Section(stringResource(R.string.step_image)) {
                Box(
                    Modifier.size(180.dp).align(Alignment.CenterHorizontally).clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFB0B0B8)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    image?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                        ?: Icon(Icons.Filled.Image, null, Modifier.size(48.dp), tint = Color.White)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f)) {
                        Icon(Icons.Filled.Image, null); Text(" " + stringResource(R.string.choose_photo))
                    }
                    OutlinedButton(onClick = { textDialog = true }, Modifier.weight(1f)) {
                        Icon(Icons.Filled.TextFields, null); Text(" " + stringResource(R.string.text_sticker))
                    }
                }
            }

            // 2. Sound
            Section(stringResource(R.string.step_sound)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (recording) {
                        Button(onClick = { recording = false }, Modifier.weight(1f)) { Icon(Icons.Filled.Stop, null); Text(" " + stringResource(R.string.stop)) }
                    } else {
                        OutlinedButton(onClick = {
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecording()
                            else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }, Modifier.weight(1f), enabled = !busy) { Icon(Icons.Filled.Mic, null); Text(" " + stringResource(R.string.record)) }
                    }
                    OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*", "video/*")) }, Modifier.weight(1f), enabled = !recording && !busy) {
                        Icon(Icons.Filled.AudioFile, null); Text(" " + stringResource(R.string.choose_audio))
                    }
                }
                if (recording) {
                    Text(stringResource(R.string.recording, recMs / 1000f))
                    LinearProgressIndicator(progress = { recMs / OggOpus.MAX_MS.toFloat() }, Modifier.fillMaxWidth())
                    LinearProgressIndicator(progress = { level }, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiary)
                }
                val c = clip
                if (c != null && !recording) {
                    val total = c.durationMs.toFloat()
                    Waveform(c, start / total, end / total)
                    RangeSlider(
                        value = start..end,
                        valueRange = 0f..total,
                        onValueChange = { r ->
                            var a = r.start; var b = r.endInclusive
                            val movedStart = a != start
                            if (b - a > OggOpus.MAX_MS) { if (movedStart) b = a + OggOpus.MAX_MS else a = b - OggOpus.MAX_MS }
                            if (b - a < MIN_SOUND_MS) { if (movedStart) a = (b - MIN_SOUND_MS).coerceAtLeast(0f) else b = (a + MIN_SOUND_MS).coerceAtMost(total) }
                            start = a; end = b
                        },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.selection, start / 1000, end / 1000, (end - start) / 1000), Modifier.weight(1f))
                        IconButton(onClick = {
                            val a = start.toLong(); val b = end.toLong()
                            scope.launch { Speaker.play(withContext(Dispatchers.Default) { Pcm.prepare(c, a, b) }) }
                        }) { Icon(Icons.Filled.PlayArrow, stringResource(R.string.play)) }
                        IconButton(onClick = { Speaker.stop(); clip = null }) { Icon(Icons.AutoMirrored.Filled.VolumeOff, stringResource(R.string.remove_sound)) }
                    }
                    Text(stringResource(R.string.drag_hint), style = MaterialTheme.typography.bodySmall)
                    if (cutLong) Text(stringResource(R.string.long_file), style = MaterialTheme.typography.bodySmall)
                }
            }

            // 3. Emoji
            Section(stringResource(R.string.step_emoji)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EMOJIS.forEach { e ->
                        val on = e in emojis
                        FilterChip(
                            selected = on,
                            onClick = { emojis = if (on) emojis - e else if (emojis.size < 3) emojis + e else emojis },
                            label = { Text(e, fontSize = 20.sp) },
                        )
                    }
                }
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
internal fun Section(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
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
                            Modifier.size(36.dp).clip(CircleShape).background(c)
                                .border(if (c == color) 3.dp else 1.dp, MaterialTheme.colorScheme.primary, CircleShape)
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
