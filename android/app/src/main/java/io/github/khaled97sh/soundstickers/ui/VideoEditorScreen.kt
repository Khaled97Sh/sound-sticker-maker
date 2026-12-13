package io.github.khaled97sh.soundstickers.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import io.github.khaled97sh.soundstickers.R
import io.github.khaled97sh.soundstickers.audio.AudioCodec
import io.github.khaled97sh.soundstickers.audio.Clip
import io.github.khaled97sh.soundstickers.audio.OggOpus
import io.github.khaled97sh.soundstickers.audio.Pcm
import io.github.khaled97sh.soundstickers.audio.Speaker
import io.github.khaled97sh.soundstickers.data.PackStore
import io.github.khaled97sh.soundstickers.image.StickerImage
import io.github.khaled97sh.soundstickers.video.AnimatedWebp
import io.github.khaled97sh.soundstickers.video.StickerVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Make one animated sticker: cut a video (up to 10 s) and keep its sound. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoEditorScreen(store: PackStore, packId: String, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var uri by remember { mutableStateOf<Uri?>(null) }
    var duration by remember { mutableFloatStateOf(0f) }       // cuttable length in ms
    var tooLong by remember { mutableStateOf(false) }
    var start by remember { mutableFloatStateOf(0f) }
    var end by remember { mutableFloatStateOf(0f) }
    var hasAudio by remember { mutableStateOf(false) }
    var keepSound by remember { mutableStateOf(true) }
    var audio by remember { mutableStateOf<Clip?>(null) }
    var startPic by remember { mutableStateOf<Bitmap?>(null) }
    var endPic by remember { mutableStateOf<Bitmap?>(null) }

    var emojis by remember { mutableStateOf(listOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    BackHandler { Speaker.stop(); onDone() }
    DisposableEffect(Unit) { onDispose { Speaker.stop() } }

    val errVideo = stringResource(R.string.err_video)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked: Uri? ->
        if (picked != null) scope.launch {
            busy = true; error = null; status = null
            runCatching {
                withContext(Dispatchers.IO) {
                    val m = StickerVideo.meta(ctx, picked)
                    if (m.durationMs <= 0) error("empty video")
                    val sound = if (m.hasAudio) runCatching { AudioCodec.decode(ctx, picked) }.getOrNull() else null
                    Triple(m, sound, StickerVideo.frameAt(ctx, picked, 0))
                }
            }.onSuccess { (m, sound, first) ->
                uri = picked
                tooLong = m.durationMs > AudioCodec.MAX_INPUT_MS
                duration = minOf(m.durationMs, AudioCodec.MAX_INPUT_MS).toFloat()
                start = 0f; end = minOf(duration, AnimatedWebp.MAX_MS.toFloat())
                hasAudio = sound != null; audio = sound; keepSound = sound != null
                startPic = first; endPic = null
                scope.launch { endPic = withContext(Dispatchers.IO) { StickerVideo.frameAt(ctx, picked, end.toLong() - 1) } }
            }.onFailure { error = errVideo.format(it.message ?: it.javaClass.simpleName) }
            busy = false
        }
    }

    fun refreshPictures() {
        val u = uri ?: return
        val a = start.toLong(); val b = end.toLong()
        scope.launch {
            startPic = withContext(Dispatchers.IO) { StickerVideo.frameAt(ctx, u, a) } ?: startPic
            endPic = withContext(Dispatchers.IO) { StickerVideo.frameAt(ctx, u, maxOf(a, b - 1)) } ?: endPic
        }
    }

    val errEmoji = stringResource(R.string.err_emoji)
    val errNoOpus = stringResource(R.string.err_no_opus)
    val errSave = stringResource(R.string.err_save)
    val tooBig = stringResource(R.string.err_too_big)
    val checkFailed = stringResource(R.string.err_sticker_check)
    val packing = stringResource(R.string.packing)
    val reading = stringResource(R.string.extracting)
    fun save() {
        val u = uri ?: return
        if (emojis.isEmpty()) { error = errEmoji; return }
        val a = start.toLong(); val b = end.toLong()
        val sound = if (keepSound) audio else null
        busy = true; error = null; progress = 0
        val count = StickerVideo.frameCount(b - a)
        total = count; status = reading.format(0, count)
        scope.launch {
            val dir = File(ctx.cacheDir, "frames_" + System.currentTimeMillis())
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val opus = sound?.let {
                        if (!AudioCodec.hasOpusEncoder()) error(errNoOpus)
                        val bytes = AudioCodec.encodeOpus(Pcm.prepare(it, a, minOf(b, a + count * StickerVideo.FRAME_MS.toLong())))
                        val check = OggOpus.check(bytes)
                        if (!check.ok) error(check.problem ?: "bad sound")
                        bytes
                    }
                    val files = StickerVideo.extract(ctx, u, a, count, dir) { n -> progress = n; status = reading.format(n, count) }
                    status = packing
                    val webp = StickerVideo.encode(files, tooBig = { IllegalStateException(tooBig) })
                    AnimatedWebp.problem(webp)?.let { error(checkFailed.format(it)) }
                    store.addSticker(packId, webp, opus, emojis, StickerImage::tray)
                }
            }
            dir.deleteRecursively()
            busy = false; status = null
            result.onSuccess { onDone() }.onFailure { error = it.message ?: errSave.format(it.javaClass.simpleName) }
        }
    }

    val seconds = stringResource(R.string.seconds_short)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BrandTopBar(stringResource(R.string.video_title), { Speaker.stop(); onDone() })
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    error?.let { StatusBanner(Tone.Error, it) }
                    val st = status
                    if (busy && st != null) ProgressPanel(st, if (total > 0 && st != packing) progress / total.toFloat() else null)
                    PrimaryButton(
                        stringResource(if (busy) R.string.saving else R.string.save), { save() },
                        enabled = !busy && uri != null, busy = busy,
                        icon = if (busy) null else Icons.Filled.Check,
                    )
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) {
            // Step 1: choose the video.
            StepCard(1, stringResource(R.string.title_video), done = uri != null) {
                val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
                if (uri == null) {
                    DashedAction(stringResource(R.string.choose_video), Icons.Filled.VideoLibrary, pick, enabled = !busy)
                    Text(stringResource(R.string.video_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    OutlineAction(stringResource(R.string.replace_video), pick, Modifier.fillMaxWidth(), enabled = !busy, icon = Icons.Filled.VideoLibrary)
                }
            }

            // Step 2: cut it and decide about the sound.
            StepCard(2, stringResource(R.string.title_cut), done = false, enabled = uri != null) {
                if (uri != null) {
                    // Live looping preview of exactly the selected part, square-cropped like the sticker.
                    val u = uri!!
                    Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1f)) {
                        CheckerBox(Modifier.fillMaxSize()) {
                            LoopPreview(u, start, end, keepSound && hasAudio, Modifier.fillMaxSize())
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TimeChip(stringResource(R.string.start_frame) + " " + seconds.format(start / 1000))
                            TimeChip(stringResource(R.string.end_frame) + " " + seconds.format(end / 1000))
                        }
                    }
                    CutRange(
                        start, end, duration, AnimatedWebp.MAX_MS.toFloat(), StickerVideo.MIN_MS.toFloat(),
                        onChange = { a, b -> start = a; end = b }, enabled = !busy, onFinished = { refreshPictures() },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text(stringResource(R.string.selection, start / 1000, end / 1000, (end - start) / 1000), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TimeChip(seconds.format((end - start) / 1000), emphasized = true)
                    }
                    Text(stringResource(R.string.video_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (tooLong) Text(stringResource(R.string.video_long), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    if (hasAudio) {
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.brand.tile).padding(start = Space.md, end = Space.sm, top = Space.xs, bottom = Space.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(if (keepSound) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, null, tint = if (keepSound) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                            Column(Modifier.weight(1f).padding(horizontal = Space.md)) {
                                Text(stringResource(R.string.sound_from_video), style = MaterialTheme.typography.titleSmall)
                                Text(stringResource(if (keepSound) R.string.on_label else R.string.off_label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(keepSound, { keepSound = it; if (!it) Speaker.stop() })
                        }
                    } else StatusBanner(Tone.Info, stringResource(R.string.video_no_audio))
                }
            }

            // Step 3: emoji.
            StepCard(3, stringResource(R.string.title_emoji), done = emojis.isNotEmpty()) {
                EmojiPicker(emojis) { emojis = it }
            }
        }
    }
}
