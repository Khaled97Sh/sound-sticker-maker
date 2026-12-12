package io.github.khaled97sh.soundstickers

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.khaled97sh.soundstickers.provider.StickerProvider
import io.github.khaled97sh.soundstickers.ui.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = StickerProvider.storeFor(filesDir)
        setContent { App(store) }
    }
}
