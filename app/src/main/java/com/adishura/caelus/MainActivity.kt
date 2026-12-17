package com.adishura.caelus

import com.adishura.design.*
import com.adishura.link.Link
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The loading screen never stays longer than this, even if a step hangs. */
private const val BOOT_GIVE_UP_MS = 30_000L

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
    // Data settings → Export: the system's "save as" screen, then the backup is written there.
    private val exportFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@registerForActivityResult
        val text = caelus.backup()
        lifecycleScope.launch {
            val ok = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess
            }
            caelus.exported(ok)
        }
    }

    // Data settings → Import: pick a backup file; its protocols are added to the list.
    private val importFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val text = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull()
            }
            caelus.restore(text ?: "")
        }
    }

    private val pickModel = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) caelus.installBrain(uri)
    }

    // While Aelina listens through Evie, the panel's own microphone isn't used, so it needs no permission.
    private fun hasMic() = (caelus.state.value.evieAuto && caelus.state.value.phoneConnected) ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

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

    /** Held power button: stop everything and close Aelina, releasing the models and the microphone. */
    private fun powerOff() {
        caelus.stopAll()
        finishAndRemoveTask()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Assistant.installCrashLog(applicationContext)
        // A classroom panel shouldn't dim while Aelina is up.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
        val store = ProtocolStore(this)
        Palette.light = store.lightMode
        setContent {
            // Status and navigation bar icons follow the theme: dark icons on the light paper.
            LaunchedEffect(Palette.light) {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = Palette.light
                    isAppearanceLightNavigationBars = Palette.light
                }
            }
            val s by caelus.state.collectAsStateWithLifecycle()
            // The Core logo loading screen, once per start of the app.
            var booting by rememberSaveable { mutableStateOf(true) }
            var gaveUp by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(BOOT_GIVE_UP_MS); gaveUp = true }
            AelinaTheme {
              Box(Modifier.fillMaxSize()) {
                BackHandler(enabled = tab != Tab.Core) { tab = Tab.Core }
                Shell(
                    s, tab, onTab = { tab = it },
                    onTheme = { Palette.light = !Palette.light; store.lightMode = Palette.light },
                    onPower = ::powerOff,
                ) { wide ->
                    when (tab) {
                        Tab.Core -> HudScreen(s, wide, onListen = ::listen, onConverse = ::converse)
                        Tab.Speak -> SpeakScreen(s, wide, onSpeak = caelus::speak, onStop = caelus::stopAll, onForget = caelus::forgetSpoken)
                        Tab.Ask -> AskScreen(
                            s, wide,
                            onAsk = caelus::ask, onStop = caelus::stopAll,
                            onPick = { slot -> caelus.pickSlot(slot); pickModel.launch(arrayOf("*/*")) },
                            onRemove = caelus::removeBrain,
                            onDeepThink = caelus::setDeepThink,
                            onThinkBudget = caelus::setThinkBudget,
                            onSlot = caelus::setSlot,
                            onGpu = caelus::setGpu,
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
                            onGauntlet = { Gauntlet.openSettings(this@MainActivity) },
                            onGate = caelus::setGate,
                            onEvieAuto = caelus::setEvieAuto,
                            onDeepThink = caelus::setDeepThink,
                            onBrainOn = caelus::setBrainOn,
                            onCloudRepo = caelus::setCloudRepo,
                            onSync = { caelus.syncCloud(byVoice = false) },
                            data = DataActions(
                                refresh = { caelus.refreshStorage(); caelus.clearDataNote() },
                                deleteMemory = caelus::deleteMemory, clearMemories = caelus::clearMemories,
                                deleteExchange = caelus::deleteExchange, clearConversations = caelus::clearConversations,
                                clearVoice = caelus::clearVoiceCache, removeModel = caelus::removeBrain,
                                exportAll = { exportFile.launch("Aelina protocols ${java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())}.json") },
                                importAll = { importFile.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                            ),
                        )
                    }
                }
                if (booting) {
                    val steps = bootSteps(s)
                    CoreBoot(
                        title = "AELINA", steps = steps, tint = aelinaBootTint(),
                        finished = steps.all { it.second } || s.mode == Mode.Broken || gaveUp,
                        onFinished = { booting = false },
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
        handleGauntlet(intent)
    }

    override fun onResume() {
        super.onResume()
        caelus.setGauntlet(Gauntlet.enabled(this))
        // Back on Aelina (say, after a simulation): pick up protocols added on GitHub meanwhile.
        caelus.syncIfStale()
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
