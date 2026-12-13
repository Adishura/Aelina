package com.adishura.caelus

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val caelus: Assistant by viewModels()
    private var tab by mutableStateOf(Tab.Core)
    private var pendingTeach: ((String) -> Unit)? = null
    private var pendingConverse = false

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) return@registerForActivityResult
        val teach = pendingTeach
        pendingTeach = null
        when {
            teach != null -> caelus.teach(teach)
            pendingConverse -> caelus.toggleConversation()
            else -> caelus.listen()
        }
        pendingConverse = false
    }

    // The knowledge-core model is picked with the system file picker and copied into the app.
    private val pickModel = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) caelus.installBrain(uri)
    }

    // With the phone mic, the panel's own microphone isn't used, so it needs no permission.
    private fun hasMic() = caelus.state.value.phoneMic ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** This device is a phone mic: no voice, models or greeting, just the phone mic screen. */
    private var phoneMode = false

    private val askPhoneMic = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted[Manifest.permission.RECORD_AUDIO] == true) PhoneMicService.start(this)
    }

    private fun startPhoneMic() {
        val wanted = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = wanted.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (Manifest.permission.RECORD_AUDIO !in missing) PhoneMicService.start(this)
        if (missing.isNotEmpty()) askPhoneMic.launch(missing.toTypedArray())
    }

    /** Switches between panel and phone mic mode by starting Aelina afresh in the other mode. */
    private fun switchMode(phone: Boolean) {
        val store = ProtocolStore(this)
        store.phoneMode = phone
        if (!phone) PhoneMicService.stop(this)
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    /** Listen, asking for the microphone the first time. */
    private fun listen() {
        if (hasMic()) caelus.listen() else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }

    /** Hold the core: conversation mode on or off, asking for the microphone the first time. */
    private fun converse() {
        if (hasMic()) caelus.toggleConversation() else { pendingConverse = true; askMic.launch(Manifest.permission.RECORD_AUDIO) }
    }

    private fun teach(onHeard: (String) -> Unit) {
        if (hasMic()) caelus.teach(onHeard) else { pendingTeach = onHeard; askMic.launch(Manifest.permission.RECORD_AUDIO) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Assistant.installCrashLog(applicationContext)
        // A classroom panel shouldn't dim while Aelina is up.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (ProtocolStore(this).phoneMode) {
            phoneMode = true
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            setContent {
                val p by PhoneMicService.state.collectAsStateWithLifecycle()
                CaelusTheme {
                    PhoneMicScreen(p, onStart = ::startPhoneMic, onCommand = { PhoneMicService.command(it) }, onExit = { switchMode(false) })
                }
            }
            if (!PhoneMicService.state.value.running) startPhoneMic()
            return
        }
        lifecycleScope.launch { Gauntlet.commands.collect { if (it == Gauntlet.Cmd.Stop) caelus.stopAll() } }
        // Buttons on the phone mic.
        lifecycleScope.launch {
            caelus.remote.collect {
                when (it) {
                    Link.Cmd.Listen -> { tab = Tab.Core; if (caelus.state.value.mode != Mode.Listening) listen() }
                    Link.Cmd.Converse -> { tab = Tab.Core; converse() }
                    Link.Cmd.Stop -> caelus.stopAll()
                }
            }
        }
        if (savedInstanceState == null) handleGauntlet(intent)
        setContent {
            val s by caelus.state.collectAsStateWithLifecycle()
            CaelusTheme {
                BackHandler(enabled = tab != Tab.Core) { tab = Tab.Core }
                Shell(s, tab, onTab = { tab = it }) { wide ->
                    when (tab) {
                        Tab.Core -> HudScreen(s, wide, onListen = ::listen, onRun = caelus::run, onConverse = ::converse)
                        Tab.Speak -> SpeakScreen(s, wide, onSpeak = caelus::speak, onStop = caelus::stopAll, onForget = caelus::forgetSpoken)
                        Tab.Ask -> AskScreen(
                            s, wide,
                            onAsk = caelus::ask, onStop = caelus::stopAll,
                            onPick = { pickModel.launch(arrayOf("*/*")) },
                            onToggle = caelus::setBrainOn, onRemove = caelus::removeBrain,
                            onDeepThink = caelus::setDeepThink,
                        )
                        Tab.Protocols -> ProtocolsScreen(
                            state = s, wide = wide,
                            onSave = caelus::saveProtocol,
                            onRemove = caelus::removeProtocol,
                            onClearAll = caelus::clearProtocols,
                            onForgetNote = caelus::forgetNote,
                            onRestoreNotes = caelus::restoreNotes,
                            onRun = caelus::run,
                            onPreview = caelus::preview,
                            onTeach = ::teach,
                            onCancelTeach = caelus::cancelTeach,
                            onAddress = caelus::setAddress,
                            onGauntlet = { Gauntlet.openSettings(this) },
                            onGate = caelus::setGate,
                            onPhoneMic = caelus::setPhoneMic,
                            onPhoneMode = { switchMode(true) },
                        )
                    }
                }
            }
        }
    }

    /**
     * On the Core screen, Space, Enter or a headset / media button starts listening. A Bluetooth
     * remote or an ESP32 acting as a Bluetooth keyboard can trigger Aelina this way, with no changes here.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (phoneMode) return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0 && keyCode in TRIGGER_KEYS && tab == Tab.Core) {
            listen()
            return true
        }
        // Gauntlet keys while Aelina is on screen (used when the accessibility service is off).
        when (Gauntlet.commandFor(keyCode)) {
            Gauntlet.Cmd.Launch -> { if (event.repeatCount == 0) tab = Tab.Core; return true }
            Gauntlet.Cmd.Listen -> { if (event.repeatCount == 0) { tab = Tab.Core; listen() }; return true }
            Gauntlet.Cmd.Stop -> { if (event.repeatCount == 0) caelus.stopAll(); return true }
            Gauntlet.Cmd.Converse -> { if (event.repeatCount == 0) { tab = Tab.Core; converse() }; return true }
            null -> {}
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!phoneMode) handleGauntlet(intent)
    }

    override fun onResume() {
        super.onResume()
        if (phoneMode) return
        caelus.setGauntlet(Gauntlet.enabled(this))
    }

    /** Aelina was opened by the gauntlet: show the core, and listen or converse if that key was pressed. */
    private fun handleGauntlet(intent: Intent?) {
        val cmd = intent?.getStringExtra(Gauntlet.EXTRA) ?: return
        intent.removeExtra(Gauntlet.EXTRA)
        tab = Tab.Core
        if (cmd == Gauntlet.Cmd.Listen.name) {
            // Right after launch the voice is still loading: wait for it, then listen.
            lifecycleScope.launch {
                caelus.state.first { it.mode != Mode.Starting }
                if (caelus.state.value.mode != Mode.Listening) listen()
            }
        }
        if (cmd == Gauntlet.Cmd.Converse.name) {
            lifecycleScope.launch {
                caelus.state.first { it.mode != Mode.Starting }
                converse()
            }
        }
    }

    private companion object {
        val TRIGGER_KEYS = setOf(
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_F1,
        )
    }
}
