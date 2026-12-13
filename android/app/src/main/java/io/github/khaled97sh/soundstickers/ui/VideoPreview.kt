package io.github.khaled97sh.soundstickers.ui

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

/**
 * Plays the chosen part of a video in a loop, centre-cropped to a square (the same crop the sticker gets).
 * Moving the start handle jumps to the new start; moving the end handle shows the last second of the part.
 * Sound follows [sound]. Purely a preview: nothing here touches the frame extraction or encoding.
 */
@Composable
fun LoopPreview(uri: Uri, startMs: Float, endMs: Float, sound: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val player = remember(uri) { MediaPlayer() }
    var ready by remember(uri) { mutableStateOf(false) }
    var released by remember(uri) { mutableStateOf(false) }
    val start by rememberUpdatedState(startMs.toInt())
    val end by rememberUpdatedState(endMs.toInt())
    val last = remember(uri) { intArrayOf(-1, -1) }

    fun safe(block: () -> Unit) { if (!released) runCatching(block) }

    DisposableEffect(uri) { onDispose { released = true; runCatching { player.release() } } }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, ready) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_PAUSE) safe { if (player.isPlaying) player.pause() }
            if (e == Lifecycle.Event.ON_RESUME && ready) safe { player.start() }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    // Seek on every handle move (live preview).
    LaunchedEffect(ready, startMs, endMs) {
        if (!ready) return@LaunchedEffect
        val movedEnd = last[1] != -1 && end != last[1] && start == last[0]
        last[0] = start; last[1] = end
        val target = if (movedEnd) maxOf(start, end - 1000) else start
        safe { player.seekTo(target.toLong(), MediaPlayer.SEEK_CLOSEST); if (!player.isPlaying) player.start() }
    }
    LaunchedEffect(ready, sound) {
        if (ready) safe { val v = if (sound) 1f else 0f; player.setVolume(v, v) }
    }
    // Loop between the handles.
    LaunchedEffect(ready) {
        while (ready) {
            delay(40)
            safe { if (player.isPlaying && player.currentPosition >= end) player.seekTo(start.toLong(), MediaPlayer.SEEK_CLOSEST) }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { c ->
            TextureView(c).apply {
                var vw = 0; var vh = 0
                fun crop() {
                    if (vw <= 0 || vh <= 0 || width == 0 || height == 0) return
                    val a = vw.toFloat() / vh
                    val m = Matrix()
                    if (a >= 1f) m.setScale(a, 1f, width / 2f, height / 2f) else m.setScale(1f, 1f / a, width / 2f, height / 2f)
                    setTransform(m)
                }
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        android.util.Log.i("LoopPreview", "surface $w x $h")
                        runCatching {
                            player.setOnErrorListener { _, what, extra -> android.util.Log.e("LoopPreview", "error $what $extra"); true }
                            player.setSurface(Surface(st))
                            player.setDataSource(ctx, uri)
                            player.setOnVideoSizeChangedListener { _, x, y -> vw = x; vh = y; crop() }
                            player.setOnPreparedListener { mp ->
                                vw = mp.videoWidth; vh = mp.videoHeight; crop()
                                mp.setVolume(if (sound) 1f else 0f, if (sound) 1f else 0f)
                                ready = true
                            }
                            player.setOnCompletionListener { mp -> runCatching { mp.seekTo(start.toLong(), MediaPlayer.SEEK_CLOSEST); mp.start() } }
                            player.prepareAsync()
                        }.onFailure { android.util.Log.e("LoopPreview", "setup failed", it) }
                    }
                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) { crop() }
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                }
            }
        },
    )
}
