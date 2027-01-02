package com.novicedata.twin

/** JSON keys in the saved launcher state that the everywhere overlay (another component) also reads. */
internal object SettingKeys {
    const val PREFS = "launcher"
    const val STATE = "state"
    /** Clear Suggestions History: uses at or before this time are ignored, a plain long beside the state so no schema changes. */
    const val SUGGESTIONS_CLEARED_AT = "suggestionsClearedAt"
    const val DOCK = "dock"
    const val LEFT_HANDED = "leftHanded"
}
