package io.github.khaled97sh.soundstickers.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.khaled97sh.soundstickers.Lang
import io.github.khaled97sh.soundstickers.R
import io.github.khaled97sh.soundstickers.data.PackStore
import io.github.khaled97sh.soundstickers.data.StickerPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(store: PackStore, onOpen: (String) -> Unit) {
    var packs by remember { mutableStateOf<List<StickerPack>?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    var firstRun by remember { mutableStateOf(Lang.saved(ctx) == null) }
    LaunchedEffect(Unit) { packs = withContext(Dispatchers.IO) { store.list() } }
    val list = packs

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(MaterialTheme.brand.header)
                    .statusBarsPadding().padding(start = Space.lg, end = Space.sm, top = Space.md, bottom = Space.xl),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(44.dp)
                Spacer(Modifier.width(Space.md))
                Text(stringResource(R.string.packs_title), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                IconButton(onClick = { settings = true }) { Icon(Icons.Filled.Settings, stringResource(R.string.settings), tint = Color.White) }
            }
        },
        floatingActionButton = {
            if (!list.isNullOrEmpty()) ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text(stringResource(R.string.new_pack), style = MaterialTheme.typography.labelLarge) },
                containerColor = MaterialTheme.brand.ctaStart, contentColor = MaterialTheme.brand.onCta,
                shape = MaterialTheme.shapes.large,
            )
        },
    ) { pad ->
        if (list != null && list.isEmpty()) {
            EmptyHome(Modifier.fillMaxSize().padding(pad), onCreate = { creating = true })
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(start = Space.lg, end = Space.lg, top = Space.lg, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                items(list.orEmpty(), key = { it.id }) { p -> PackCard(store, p) { onOpen(p.id) } }
            }
        }
    }

    // Shown once, before anything else: the language cannot be skipped.
    if (firstRun) LanguageDialog(first = true, onDismiss = {}) { lang ->
        Lang.set(ctx, lang); firstRun = false
        if (lang != Lang.AR) Lang.activity(ctx)?.recreate()
    }
    if (settings) LanguageDialog(first = false, onDismiss = { settings = false }) { lang ->
        settings = false
        if (lang != Lang.current(ctx)) { Lang.set(ctx, lang); Lang.activity(ctx)?.recreate() }
    }

    if (creating) NewPackDialog(
        onDismiss = { creating = false },
        onCreate = { name, publisher, animated ->
            creating = false
            onOpen(store.create(name, publisher, animated).id)
        },
    )
}

@Composable
private fun EmptyHome(modifier: Modifier, onCreate: () -> Unit) {
    Column(
        modifier.padding(horizontal = Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        EmptyIllustration()
        Spacer(Modifier.size(Space.lg))
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.size(Space.sm))
        Text(
            stringResource(R.string.empty_home), style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(Space.xl))
        PrimaryButton(stringResource(R.string.new_pack), onCreate, icon = Icons.Filled.Add)
    }
}

@Composable
private fun PackCard(store: PackStore, p: StickerPack, onClick: () -> Unit) {
    BrandCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically) {
            Tile(Modifier.size(68.dp)) { FileImage(store.file(p.id, p.tray), p.version, Modifier.size(56.dp)) }
            Spacer(Modifier.width(Space.lg))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(p.publisher, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(stringResource(R.string.stickers_count, p.stickers.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    if (p.stickers.any { it.sound != null }) SoundBadge(size = 20.dp)
                }
            }
            // Auto-mirrored: points right in English, left in Arabic.
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun KindOption(selected: Boolean, icon: ImageVector, text: String, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.clip(MaterialTheme.shapes.medium)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.primary else c.outlineVariant, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .heightIn(min = 88.dp).padding(Space.md),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(28.dp), tint = if (selected) c.primary else c.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, color = if (selected) c.primary else c.onSurface)
    }
}

@Composable
private fun NewPackDialog(onDismiss: () -> Unit, onCreate: (String, String, Boolean) -> Unit) {
    var animated by rememberSaveable { mutableStateOf(true) }
    var name by rememberSaveable { mutableStateOf("") }
    var publisher by rememberSaveable { mutableStateOf("") }
    val ok = name.isNotBlank() && publisher.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_pack), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                OutlinedTextField(name, { name = it.take(128) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.pack_name)) }, singleLine = true, shape = MaterialTheme.shapes.medium)
                OutlinedTextField(publisher, { publisher = it.take(128) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.publisher)) }, singleLine = true, shape = MaterialTheme.shapes.medium)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    KindOption(animated, Icons.Filled.Videocam, stringResource(R.string.kind_video), Modifier.weight(1f)) { animated = true }
                    KindOption(!animated, Icons.Filled.Image, stringResource(R.string.kind_still), Modifier.weight(1f)) { animated = false }
                }
                Text(stringResource(R.string.kind_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name, publisher, animated) }, modifier = Modifier.heightIn(min = Space.touch), enabled = ok) { Text(stringResource(R.string.create), style = MaterialTheme.typography.labelLarge) } },
        dismissButton = { TextButton(onClick = onDismiss, Modifier.heightIn(min = Space.touch)) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge) } },
    )
}

/** Language choice. On first launch it is bilingual and cannot be dismissed. */
@Composable
private fun LanguageDialog(first: Boolean, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    var chosen by rememberSaveable { mutableStateOf(Lang.current(ctx)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (first) "اختر اللغة · Choose language" else stringResource(R.string.language), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                listOf(Lang.AR to "العربية", Lang.EN to "English").forEach { (code, label) ->
                    val on = chosen == code
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium)
                            .border(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                            .clickable { chosen = code }.padding(horizontal = Space.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(on, { chosen = code })
                        Text(label, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(chosen) }, Modifier.heightIn(min = Space.touch)) { Text(if (first) "OK · موافق" else stringResource(R.string.ok), style = MaterialTheme.typography.labelLarge) } },
        dismissButton = if (first) null else ({ TextButton(onClick = onDismiss, Modifier.heightIn(min = Space.touch)) { Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge) } }),
    )
}
