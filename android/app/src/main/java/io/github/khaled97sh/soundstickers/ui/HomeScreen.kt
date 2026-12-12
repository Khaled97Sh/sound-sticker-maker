package io.github.khaled97sh.soundstickers.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.ui.platform.LocalContext
import io.github.khaled97sh.soundstickers.Lang
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.packs_title)) },
                actions = { IconButton(onClick = { settings = true }) { Icon(Icons.Filled.Settings, stringResource(R.string.settings)) } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, stringResource(R.string.new_pack)) }
        },
    ) { pad ->
        val list = packs
        if (list != null && list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.empty_home), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
private fun PackCard(store: PackStore, p: StickerPack, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            FileImage(store.file(p.id, p.tray), p.version, Modifier.size(56.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium)
                Text(p.publisher, style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.stickers_count, p.stickers.size), style = MaterialTheme.typography.bodySmall)
            }
            if (p.stickers.any { it.sound != null }) Icon(Icons.AutoMirrored.Filled.VolumeUp, stringResource(R.string.sound_badge))
        }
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
        title = { Text(stringResource(R.string.new_pack)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(128) }, label = { Text(stringResource(R.string.pack_name)) }, singleLine = true)
                OutlinedTextField(publisher, { publisher = it.take(128) }, label = { Text(stringResource(R.string.publisher)) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(animated, { animated = true }, label = { Text(stringResource(R.string.kind_video)) })
                    FilterChip(!animated, { animated = false }, label = { Text(stringResource(R.string.kind_still)) })
                }
                Text(stringResource(R.string.kind_note), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name, publisher, animated) }, enabled = ok) { Text(stringResource(R.string.create)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Language choice. On first launch it is bilingual and cannot be dismissed. */
@Composable
private fun LanguageDialog(first: Boolean, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    var chosen by rememberSaveable { mutableStateOf(Lang.current(ctx)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (first) "اختر اللغة · Choose language" else stringResource(R.string.language)) },
        text = {
            Column {
                listOf(Lang.AR to "العربية", Lang.EN to "English").forEach { (code, label) ->
                    Row(Modifier.fillMaxWidth().clickable { chosen = code }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(chosen == code, { chosen = code })
                        Text(label, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(chosen) }) { Text(if (first) "OK · موافق" else stringResource(R.string.ok)) } },
        dismissButton = if (first) null else ({ TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }),
    )
}
