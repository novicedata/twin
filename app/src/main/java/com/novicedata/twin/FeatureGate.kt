package com.novicedata.twin

import android.content.Context

/** Release gates for features shared with Twin Dev. Dev builds also expose unfinished features. */
internal enum class FeatureGate(
    val key: String,
    val closedSince: String,
    val opensIn: String,
    private val openToEveryone: () -> Boolean,
) {
    BADGES_WHEN_OPENED("badgesWhenOpened", closedSince = "2026-09-23", opensIn = "0.6.8", { OPEN_IN_0_6_8 }),
    STANDBY_CHARGING("standbyCharging", closedSince = "2026-09-23", opensIn = "0.6.8", { OPEN_IN_0_6_8 }),
    PAGE_EFFECTS("pageEffects", closedSince = "2026-09-24", opensIn = "0.6.8", { OPEN_IN_0_6_8 }),
    FOCUS_TRIGGERS("focusTriggers", closedSince = "2026-10-04", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    HOME_STRIP_NOTHING("homeStripNothing", closedSince = "2026-10-05", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    FOLDER_EDITING("folderEditing", closedSince = "2026-10-06", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    WIDGETS_FILL_ROWS("widgetsFillRows", closedSince = "2026-10-06", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    ICON_ACTIONS("iconActions", closedSince = "2026-10-08", opensIn = "0.7.0", { OPEN_IN_0_7_0 }),
    MOTION_V2("motionV2", closedSince = "2026-10-08", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    SIMPLE_MODE("simpleMode", closedSince = "2026-10-12", opensIn = "0.7.2", { OPEN_IN_0_7_2 }),
    DUO_SPACING("duoSpacing", closedSince = "2026-10-24", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    HINGE_DETENTS("hingeDetents", closedSince = "2026-10-27", opensIn = "0.7.0", { OPEN_IN_0_7_0 }),
    CC_PAGES_DEDUPE("ccPagesDedupe", closedSince = "2026-10-27", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    CC_EDITOR("ccEditor", closedSince = "2026-11-11", opensIn = "0.7.0", { OPEN_IN_0_7_0 }),
    CC_TWO_PANE("ccTwoPane", closedSince = "2026-11-22", opensIn = "0.7.0", { OPEN_IN_0_7_0 }),
    CC_REORDER("ccReorder", closedSince = "2026-10-29", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    PANEL_SWITCH("panelSwitch", closedSince = "2026-10-29", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    CRACKGATE("crackgate", closedSince = "2026-10-30", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    CC_SETTINGS_V2("ccSettingsV2", closedSince = "2026-10-27", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    WALLPAPER_PREVIEW("wallpaperPreview", closedSince = "2026-10-30", opensIn = "0.6.9", { OPEN_IN_0_6_9 }),
    NC_PREVIEW_PANE("ncPreviewPane", closedSince = "2026-11-02", opensIn = "0.7.0", { OPEN_IN_0_7_0 }),
    DUO_PANE_GAP("duoPaneGap", closedSince = "2026-11-02", opensIn = "0.7.0", { OPEN_IN_0_7_0 });

    val open: Boolean get() = openToEveryone()

    fun isOpen(context: Context): Boolean = open || DevBuild.isDevApp(context)

    companion object {
        // These are upstream release numbers. The 1.x Twin train retains the same public feature set.
        private const val OPEN_IN_0_6_8 = true
        private const val OPEN_IN_0_6_9 = true
        private const val OPEN_IN_0_7_0 = false
        private const val OPEN_IN_0_7_2 = false

        fun closed(): List<FeatureGate> = entries.filterNot { it.open }
    }
}

@androidx.compose.runtime.Composable
internal fun rememberGateOpen(gate: FeatureGate): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember(context, gate) { gate.isOpen(context) }
}
