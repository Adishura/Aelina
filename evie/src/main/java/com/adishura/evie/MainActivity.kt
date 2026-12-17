package com.adishura.evie

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.adishura.design.CoreBoot
import androidx.compose.ui.Modifier
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adishura.design.Palette

/** Evie waits this long for the panel on the loading screen before showing her own screen. */
private const val CONNECT_WAIT_MS = 4_000L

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
            // The Core logo loading screen, once per start of the app.
            var booting by rememberSaveable { mutableStateOf(true) }
            var waited by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(CONNECT_WAIT_MS); waited = true }
            EvieTheme {
              Box(Modifier.fillMaxSize()) {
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
                        PhoneMicService.stop(this@MainActivity)
                        finishAndRemoveTask()
                    },
                )
                if (booting) {
                    val steps = listOf(
                        "LOADING VOICE" to (s.voiceReady || (!s.running && waited)),
                        "READING POWER LEVEL" to (s.battery >= 0 || (!s.running && waited)),
                        "ESTABLISHING CONNECTION" to (s.panel != null),
                    )
                    CoreBoot(
                        title = "EVIE", steps = steps, tint = evieBootTint(),
                        // Not linked within a few seconds: carry on, Evie keeps searching on her screen.
                        finished = steps.take(2).all { it.second } && (steps[2].second || waited),
                        onFinished = { booting = false },
                    )
                }
              }
            }
        }
        if (savedInstanceState == null && !PhoneMicService.state.value.running) start()
    }
}
