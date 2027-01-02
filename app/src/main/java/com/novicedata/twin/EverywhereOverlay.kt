package com.novicedata.twin

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Set by MainActivity: while Twin's Home is showing, the everywhere overlays step aside. */
internal object TwinForeground {
    val visible = MutableStateFlow(false)
}

/** Lifecycle for ComposeViews that live in windows with no activity behind them: accessibility overlays and the StandBy glow on another display. */
internal class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    fun start() { saved.performRestore(null); registry.currentState = Lifecycle.State.RESUMED }
    fun stop() { registry.currentState = Lifecycle.State.DESTROYED }
}
internal class EverywhereOverlay(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val prefs = service.getSharedPreferences(SettingKeys.PREFS, 0)
    private val owner = OverlayOwner()
    private var crackgate: ComposeView? = null

    private data class Settings(val verticalStatus: Boolean = true, val crackgate: Boolean = false)
    private val settings = MutableStateFlow(readSettings())
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != SettingKeys.STATE) return@OnSharedPreferenceChangeListener
        val next = readSettings()
        if (next == settings.value) return@OnSharedPreferenceChangeListener // layout saves don't touch overlays
        settings.value = next
        sync()
    }
    private val scopeJob = kotlinx.coroutines.SupervisorJob()
    private val scope by lazy { kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate + scopeJob) }
    fun start() {
        owner.start()
        TriggerSignals.acquire(service)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        scope.launch { TwinForeground.visible.collect { sync() } }
        // The Crackgate joke: CrackgateOwner decides when it is up, this only draws it (and a window that is already up stays across a restart of the overlay).
        scope.launch { CrackgateOwner.shown.collect { showCrackgate(it) } }
        sync()
    }

    fun stop() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        scopeJob.cancel()
        pullStrip.remove()
        CrackgateOwner.stop(); removeCrackgate()
        TriggerSignals.release()
        owner.stop()
    }

    // The Crackgate window is left alone here on purpose: it is MATCH_PARENT, so it follows the display, and recreating it would fade it in again and replay its changes.
    fun onConfigurationChanged() { pullStrip.remove(); sync() }

    /**
     * Draws the Crackgate joke over whatever is on screen, or takes it down for null. The window is click-through (not touchable, not focusable),
     * so every touch goes to the app underneath, and hidden from TalkBack, as it is only a picture.
     */
    private fun showCrackgate(shown: CrackgateShown?) {
        if (shown == null) { removeCrackgate(); return }
        if (crackgate != null) return
        val view = ComposeView(service).apply {
            setViewTreeLifecycleOwner(owner); setViewTreeSavedStateRegistryOwner(owner)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            setContent { CrackgateFault(shown) }
        }
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT).apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }
        view.visibility = if (crackgateVisible(TwinForeground.visible.value)) View.VISIBLE else View.INVISIBLE
        if (runCatching { wm.addView(view, params) }.isSuccess) crackgate = view else CrackgateOwner.stop()
    }

    private fun removeCrackgate() { crackgate?.let { runCatching { wm.removeView(it) } }; crackgate = null }

    private val pullStrip = PullStrip(service, wm) { SystemShadeAccessibilityService.open(service, it) }

    private fun readSettings(): Settings = runCatching {
        val j = JSONObject(prefs.getString(SettingKeys.STATE, "{}") ?: "{}")
        Settings(j.optBoolean("verticalStatus", true), j.optJSONObject("duet")?.optBoolean("crackgate", false) == true)
    }.getOrDefault(Settings())

    private fun sync() {
        val home = TwinForeground.visible.value
        crackgate?.visibility = if (crackgateVisible(home)) View.VISIBLE else View.INVISIBLE
        if (CrackgateOwner.shown.value != null && (!settings.value.crackgate || !FeatureGate.CRACKGATE.isOpen(service))) {
            CrackgateOwner.stop()
        }
        if (homeStripWanted(home, settings.value.verticalStatus)) pullStrip.add() else pullStrip.remove()
    }
}

internal fun gestureNavigation(context: android.content.Context): Boolean =
    runCatching { android.provider.Settings.Secure.getInt(context.contentResolver, "navigation_mode") == 2 }.getOrDefault(true)
