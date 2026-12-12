package io.github.khaled97sh.soundstickers.ui

import android.graphics.BitmapFactory
import android.os.Build
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import io.github.khaled97sh.soundstickers.data.PackStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val Violet = Color(0xFF6C4CF1)

@Composable
fun App(store: PackStore) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme(primary = Violet)
        else -> lightColorScheme(primary = Violet)
    }
    MaterialTheme(colorScheme = colors) {
        // Routes: "home", "pack:<id>", "edit:<id>".
        var route by rememberSaveable { mutableStateOf("home") }
        when {
            route.startsWith("pack:") -> {
                val id = route.removePrefix("pack:")
                PackScreen(store, id, onBack = { route = "home" }, onAddSticker = { route = "edit:$id" })
            }
            route.startsWith("edit:") -> {
                val id = route.removePrefix("edit:")
                if (store.get(id)?.animated == true) VideoEditorScreen(store, id, onDone = { route = "pack:$id" })
                else EditorScreen(store, id, onDone = { route = "pack:$id" })
            }
            else -> HomeScreen(store, onOpen = { route = "pack:$it" })
        }
    }
}

/** Shows an image file; [key] changes when the file may have changed. */
@Composable
fun FileImage(file: File, key: Any, modifier: Modifier = Modifier) {
    val bmp by produceState<ImageBitmap?>(null, file, key) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }
    }
    val b = bmp
    if (b != null) Image(b, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    else Box(modifier)
}

/** Plays an animated WebP (loops forever); a still file just shows its picture. */
@Composable
fun AnimatedFileImage(file: File, key: Any, restart: Int = 0, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { c -> ImageView(c).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
        update = { v ->
            val state = key to restart
            if (v.tag != state) {
                v.tag = state
                runCatching {
                    val d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(file))
                    v.setImageDrawable(d)
                    if (d is AnimatedImageDrawable) { d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE; d.start() }
                }
            }
        },
    )
}
