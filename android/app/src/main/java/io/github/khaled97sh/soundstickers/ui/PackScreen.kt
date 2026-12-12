package io.github.khaled97sh.soundstickers.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.khaled97sh.soundstickers.R
import io.github.khaled97sh.soundstickers.data.PackStore
import io.github.khaled97sh.soundstickers.data.Sticker
import io.github.khaled97sh.soundstickers.data.StickerPack
import io.github.khaled97sh.soundstickers.image.StickerImage
import io.github.khaled97sh.soundstickers.provider.WhatsApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PackScreen(store: PackStore, id: String, onBack: () -> Unit, onAddSticker: () -> Unit) {
    val ctx = LocalContext.current
    var pack by remember { mutableStateOf(store.get(id)) }
    var added by remember { mutableStateOf(false) }
    var checks by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var askDeletePack by remember { mutableStateOf(false) }
    var askDeleteSticker by remember { mutableStateOf<Sticker?>(null) }
    val player = remember { mutableStateOf<MediaPlayer?>(null) }
    // Bumped on every tap so the picture starts again together with the sound.
    val restarts = remember { mutableStateOf(mapOf<String, Int>()) }

    BackHandler(onBack = onBack)
    DisposableEffect(Unit) { onDispose { player.value?.release(); player.value = null } }

    val p = pack ?: run { LaunchedEffect(Unit) { onBack() }; return }

    LaunchedEffect(p.version, checks) {
        added = withContext(Dispatchers.IO) { WhatsApp.installed(ctx).isNotEmpty() && WhatsApp.missingIn(ctx, p.id).isEmpty() }
    }

    val refused = stringResource(R.string.whatsapp_refused)
    val notAdded = stringResource(R.string.not_added)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_CANCELED) {
            val err = r.data?.getStringExtra("validation_error")
            message = if (err != null) refused.format(err) else notAdded
        } else message = null
        checks++
    }

    fun play(f: File) {
        player.value?.release(); player.value = null
        runCatching {
            player.value = MediaPlayer().apply {
                setDataSource(f.path)
                setOnCompletionListener { mp -> if (player.value === mp) { mp.release(); player.value = null } }
                prepare(); start()
            }
        }
    }

    val noWhatsApp = stringResource(R.string.no_whatsapp)
    val cannotOpen = stringResource(R.string.cannot_open_whatsapp)
    val chooserTitle = stringResource(R.string.add_to_whatsapp)
    fun addToWhatsApp() {
        val installed = WhatsApp.installed(ctx)
        if (installed.isEmpty()) { message = noWhatsApp; return }
        val missing = WhatsApp.missingIn(ctx, p.id)
        // Already in WhatsApp: send it again anyway, which makes WhatsApp read the new stickers.
        val target = missing.ifEmpty { installed }
        try {
            val intent = if (target.size > 1) Intent.createChooser(WhatsApp.addIntent(p.id, p.name, null), chooserTitle)
            else WhatsApp.addIntent(p.id, p.name, target.first())
            launcher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            message = cannotOpen
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(p.name) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = { IconButton(onClick = { askDeletePack = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) } },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val count = p.stickers.size
                    val hasSound = p.stickers.any { it.sound != null }
                    when {
                        message != null -> Text(message!!, color = MaterialTheme.colorScheme.error)
                        count < StickerPack.MIN_STICKERS -> Text(stringResource(R.string.need_more, StickerPack.MIN_STICKERS - count))
                        added -> Text(stringResource(R.string.added_to_whatsapp), color = MaterialTheme.colorScheme.primary)
                        hasSound && WhatsApp.installed(ctx).isNotEmpty() && !WhatsApp.supportsSound(ctx) -> Text(stringResource(R.string.old_whatsapp))
                    }
                    OutlinedButton(onClick = onAddSticker, enabled = count < StickerPack.MAX_STICKERS, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, null); Text(stringResource(if (count < StickerPack.MAX_STICKERS) R.string.add_sticker else R.string.pack_full))
                    }
                    Button(onClick = { message = null; addToWhatsApp() }, enabled = count >= StickerPack.MIN_STICKERS, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (added) R.string.update_in_whatsapp else R.string.add_to_whatsapp))
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Text(
                stringResource(R.string.stickers_count, p.stickers.size) + " · " + stringResource(R.string.tap_hint),
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(p.stickers, key = { it.image }) { s ->
                    Box(
                        Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .combinedClickable(
                                onClick = {
                                    restarts.value = restarts.value + (s.image to (restarts.value[s.image] ?: 0) + 1)
                                    s.sound?.let { play(store.file(p.id, it)) }
                                },
                                onLongClick = { askDeleteSticker = s },
                            ),
                    ) {
                        if (p.animated) AnimatedFileImage(store.file(p.id, s.image), s.image, restarts.value[s.image] ?: 0, Modifier.fillMaxSize().padding(6.dp))
                        else FileImage(store.file(p.id, s.image), s.image, Modifier.fillMaxSize().padding(6.dp))
                        if (s.sound != null) Icon(
                            Icons.AutoMirrored.Filled.VolumeUp, stringResource(R.string.sound_badge),
                            Modifier.align(Alignment.BottomEnd).padding(4.dp).size(22.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape).padding(3.dp),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }

    if (askDeletePack) ConfirmDialog(stringResource(R.string.delete_pack_q), onDismiss = { askDeletePack = false }) {
        askDeletePack = false
        store.delete(p.id)
        onBack()
    }
    askDeleteSticker?.let { s ->
        ConfirmDialog(stringResource(R.string.delete_sticker_q), onDismiss = { askDeleteSticker = null }) {
            askDeleteSticker = null
            pack = store.removeSticker(p.id, s.image, StickerImage::tray)
        }
    }
}

@Composable
fun ConfirmDialog(text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
