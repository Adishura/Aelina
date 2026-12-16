package com.adishura.evie

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adishura.design.AelinaTheme
import com.adishura.design.Palette

/** Evie: this phone is Aelina's wireless mic and remote. */
class MainActivity : ComponentActivity() {
    private val ask = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted[Manifest.permission.RECORD_AUDIO] == true) PhoneMicService.start(this)
    }

    private val settings by lazy { EvieSettings(this) }

    private fun start() {
        val wanted = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = wanted.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (Manifest.permission.RECORD_AUDIO !in missing) PhoneMicService.start(this)
        if (missing.isNotEmpty()) ask.launch(missing.toTypedArray())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Palette.light = settings.light
        setContent {
            val s by PhoneMicService.state.collectAsStateWithLifecycle()
            var voice by remember { mutableStateOf(VoicePrefs(settings.you, settings.quiet, settings.earOnly)) }
            // Dark status bar icons on paper, light ones on the dark HUD.
            LaunchedEffect(Palette.light) {
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = Palette.light
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = Palette.light
            }
            AelinaTheme {
                PhoneMicScreen(
                    s,
                    onStart = ::start,
                    onCommand = { PhoneMicService.command(it) },
                    onTheme = {
                        Palette.light = !Palette.light
                        settings.light = Palette.light
                    },
                    prefs = voice,
                    onPrefs = {
                        voice = it
                        settings.you = it.you
                        settings.quiet = it.quiet
                        settings.earOnly = it.earOnly
                    },
                    onPower = {
                        PhoneMicService.stop(this)
                        finishAndRemoveTask()
                    },
                )
            }
        }
        if (savedInstanceState == null && !PhoneMicService.state.value.running) start()
    }
}
