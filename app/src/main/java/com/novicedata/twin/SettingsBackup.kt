package com.novicedata.twin

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The full-settings half of a backup: every setting and value the layout half does not carry, so one file moves
 * the whole launcher to a new install (a renamed package, another phone) and it comes back as it was.
 *
 * A backup file is the layout backup JSON with one extra top-level object, `settings`, beside it. Older backups
 * have no `settings` and restore exactly as they always did; a Twin too old to know `settings` ignores it and
 * restores the layout alone.
 *
 * What is carried, by store:
 * - `launcher` prefs beside the state (wallpaper blur, the suggestions-clear time, `initialized`), and
 *   the saved state JSON itself as `launcherState` — that one object holds nearly every setting: icon look and
 *   zoom, badges, search, Focus modes, tweaks and their options, folder colours and
 *   sizes, page styles, and every numeric value among them.
 * - `appearance` (dark appearance mode, accent, place), `glass_lab` (every Glass Lab value),
 *   `side_key`, `setup_experience`, `first_use_hints`,
 *   and from `twin` the fold timings, motion, and detents.
 * - The Focus dismissal time and custom icon pictures in `filesDir/app-icons`.
 *
 * What is left out on purpose, because it belongs to this install, this device or an account rather than to the
 * person's settings: the layout-backup identity scope and any pending backup transaction,
 * recent-apps and launch history, the hinge capability this phone taught Twin, Focus
 * Do-Not-Disturb rule ids (Android owns them per package; they are recreated), the app catalogue and new-app
 * timestamps (caches Android rebuilds), crash/diagnostic/update/dev-build state,
 * pending widget transactions, and the wallpaper and font copies (the wallpaper is the
 * system's, the fonts are downloaded again). Inside the state JSON, the layout keys the layout half already
 * restores (slots, dock, folders, widget placements and restores, widget stacks, Today widget ids, hidden
 * pages) and the badge counts seen are not overlaid, so restored widgets keep their needs-binding places.
 */
internal const val SETTINGS_BACKUP_FORMAT = 1

// A full backup includes even empty stores. Skip retired files before validating the remaining names.
internal val retiredTweakIds = setOf("notificationAppRow", "tintMedia")
private val retiredStores = setOf("screenshot_swap", "system_bridge", "simple_mode", "twin_motion", "folio_motion")

// Older installations can still have these in the raw JSON before the next launcher save.
private fun JSONObject.discardRetiredSettings() = apply {
    for (key in keys().asSequence().toList()) {
        if (key.startsWith("cc") || key.startsWith("buttonBar") || key.startsWith("shadePull") ||
            key in retiredStateKeys || key in retiredTweakIds) remove(key)
    }
    for (id in retiredTweakIds) {
        optJSONObject("featureScopes")?.remove(id)
        optJSONObject("tweakOptions")?.remove(id)
    }
    optJSONArray("installedTweaks")?.let { ids ->
        for (i in ids.length() - 1 downTo 0) if (ids.optString(i) in retiredTweakIds) ids.remove(i)
    }
}

private val retiredStateKeys = setOf(
    "layoutHistory", "folioPanels", "twinPanels", "simple", "swipeDownHome", "swipeDownSearch",
    "reduceMotion", "reduceTransparency", "panelBlur", "shadeOverApps", "pullTarget",
)

/** Preference files whose settings travel in a full backup. Install-specific stores are filtered by key below. */
internal val SETTINGS_BACKUP_PREFS = listOf(
    "launcher", "appearance", "glass_lab", "focus_rules", "side_key",
    "setup_experience", "first_use_hints", "twin",
)

/**
 * Backups written before the rename (27.b.8.14.0) name the old app: its preference stores were `folio` and
 * `folio`, its own app entry was `com.mccal.folio(.dev)/com.mccal.folio.FolioSettingsApp`,
 * and the teal accent value was `FOLIO_TEAL`. A restore translates those names to
 * Twin's as it reads, so a Folio backup lands whole; a backup written now only ever carries the new names.
 */
internal val LEGACY_BACKUP_PREFS = mapOf("folio" to "twin")

/** The store a backup entry belongs in now: a pre-rename store name becomes its Twin name. */
internal fun legacyBackupStore(file: String): String = LEGACY_BACKUP_PREFS[file] ?: file

/** One pre-rename name inside a backup value, written as Twin's. Anything else is left exactly as it was. */
internal fun translateLegacyBackupText(value: String): String = value
    .replace("com.mccal.folio.FolioSettingsApp", "com.novicedata.twin.TwinSettingsApp") // english-only: the old app entry's class name
    .replace("com.mccal.folio.dev", "com.novicedata.twin.dev")
    .replace("com.mccal.folio", "com.novicedata.twin")
    .replace("FOLIO_TEAL", "TWIN_TEAL")

/** A backup JSON tree with every pre-rename name translated: keys, string values, nested objects and arrays. */
internal fun translateLegacyBackupJson(value: Any?): Any? = when (value) {
    is JSONObject -> JSONObject().also { out ->
        for (key in value.keys()) {
            val renamed = translateLegacyBackupText(key)
            out.put(renamed, translateLegacyBackupJson(value.get(key)))
        }
    }
    is JSONArray -> JSONArray().also { out ->
        for (index in 0 until value.length()) out.put(translateLegacyBackupJson(value.get(index)))
    }
    is String -> translateLegacyBackupText(value)
    else -> value
}

/** Whether [key] of preference file [file] is a setting that travels, rather than install/device/account state. */
internal fun settingsBackupKeyTravels(file: String, key: String): Boolean = when (file) {
    // State travels separately. Older installs can also hold credentials, retired switches and caches.
    "launcher" -> key == "initialized" || key == "blurWallpaperCopy" || key == SettingKeys.SUGGESTIONS_CLEARED_AT
    "focus_rules" -> key == "dismissed_until"
    "twin" -> key == "fold_open_ms" || key == "fold_close_ms" || key.startsWith("fold_motion_") ||
        key == HingeDetentOptions.KEY_ON || key == HingeDetentOptions.KEY_STRENGTH
    else -> true
}

/**
 * State-JSON keys the settings overlay must not write over a just-restored layout: the layout itself (restored
 * by the layout half, with widgets left needing binding), ids Android issued to this install, and caches.
 */
internal val SETTINGS_OVERLAY_SKIPPED_STATE_KEYS = setOf(
    "layoutHistory", // A retired setting in older backups.
    "schema", "pinned", "homeSlots", "leadingSlots", "dock", "folders", "widgets", "restores",
    "widgetStacks", "todayWidgets", "hiddenPages", "fullWidthRestore", "badgesSeen",
)

/** One preference value with its type kept, so a Float never comes back as a Double-shaped Int. */
internal fun encodeSettingsValue(value: Any): JSONObject = when (value) {
    is String -> JSONObject().put("t", "s").put("v", value)
    is Int -> JSONObject().put("t", "i").put("v", value)
    is Long -> JSONObject().put("t", "l").put("v", value)
    is Float -> JSONObject().put("t", "f").put("v", value.toDouble())
    is Boolean -> JSONObject().put("t", "b").put("v", value)
    is Set<*> -> JSONObject().put("t", "ss").put("v", JSONArray(value.filterIsInstance<String>().sorted()))
    else -> error("A setting of type ${value::class.java.simpleName} cannot be backed up")
}

internal fun decodeSettingsValue(item: JSONObject): Any = when (val type = item.getString("t")) {
    "s" -> item.getString("v")
    "i" -> item.getInt("v")
    "l" -> item.getLong("v")
    "f" -> item.getDouble("v").toFloat()
    "b" -> item.getBoolean("v")
    "ss" -> item.getJSONArray("v").let { array -> (0 until array.length()).mapTo(mutableSetOf()) { array.getString(it) } }
    else -> error("Unknown setting type $type in this backup")
}

/** The `settings` object for a backup being written now, read from this install's stores. */
internal fun encodeFullSettings(context: Context): JSONObject {
    val prefs = JSONObject()
    for (file in SETTINGS_BACKUP_PREFS) {
        val all = context.getSharedPreferences(file, Context.MODE_PRIVATE).all
        val entries = JSONObject()
        for ((key, value) in all) {
            if (value == null || !settingsBackupKeyTravels(file, key)) continue
            entries.put(key, encodeSettingsValue(value))
        }
        // Even when empty, so a restore clears a store the old phone had emptied instead of keeping this one's.
        prefs.put(file, entries)
    }
    val settings = JSONObject().put("format", SETTINGS_BACKUP_FORMAT).put("prefs", prefs)
    // An older state may still contain settings that the current serializer no longer writes.
    context.getSharedPreferences(SettingKeys.PREFS, Context.MODE_PRIVATE)
        .getString(SettingKeys.STATE, null)?.let { settings.put("launcherState", JSONObject(it).discardRetiredSettings()) }
    // Custom icon pictures: 192px PNGs named by a hash of the app id, so the same names land in the new install.
    val pictures = JSONObject()
    File(context.filesDir, "app-icons").listFiles { file -> file.isFile && file.name.endsWith(".png") }
        ?.forEach { file -> pictures.put(file.name, Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)) }
    if (pictures.length() > 0) settings.put("iconPictures", pictures)
    return settings
}

/** The `settings` object of a backup file, or null for a layout-only backup from before full backups. */
internal fun fullSettingsOf(raw: String): JSONObject? =
    runCatching { JSONObject(raw).optJSONObject("settings") }.getOrNull()?.also {
        require(it.optInt("format", -1) == SETTINGS_BACKUP_FORMAT) { BACKUP_NEWER_VERSION }
    }

/**
 * Writes a backup's settings over this install's stores. Call after the layout half has been applied and
 * persisted: the state overlay reads the just-restored state and lays every setting key over it, leaving the
 * restored layout and its needs-binding widgets alone. Every write is committed before returning, and any
 * failure throws — a half-restored settings set must be reported, never silently left. The caller restarts the
 * process afterwards so every store is re-read from disk.
 */
internal fun restoreFullSettings(context: Context, settings: JSONObject) {
    require(settings.optInt("format", -1) == SETTINGS_BACKUP_FORMAT) { BACKUP_NEWER_VERSION }
    val prefs = settings.optJSONObject("prefs") ?: JSONObject()
    for (named in prefs.keys()) {
        // A backup from before the rename names the old stores; they land in Twin's stores of the same job.
        val file = legacyBackupStore(named)
        // Older full backups include these stores even if the settings were never used.
        if (file in retiredStores) continue
        // Only stores this Twin knows travel; an unknown file in a hand-edited backup is refused, not written.
        require(file in SETTINGS_BACKUP_PREFS) { "This backup carries settings for an unknown store: $named" }
        val entries = prefs.getJSONObject(named)
        val editor = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit()
        // Replace, not merge, for whole-setting stores, so a value deleted on the old phone stays deleted.
        // `launcher`, `twin` and `focus_rules` hold install state beside the settings (the state itself,
        // Android's rule ids), so only their travelling keys move and nothing is cleared.
        if (file != "launcher" && file != "twin" && file != "focus_rules") editor.clear()
        for (key in entries.keys()) {
            if (!settingsBackupKeyTravels(file, key)) continue
            when (val value = decodeSettingsValue(entries.getJSONObject(key))) {
                is String -> editor.putString(key, translateLegacyBackupText(value))
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().map(::translateLegacyBackupText).toSet())
                else -> error("A setting of type ${value::class.java.simpleName} cannot be restored")
            }
        }
        check(editor.commit()) { "Settings for $file could not be written" }
    }
    settings.optJSONObject("launcherState")?.let { written ->
        val saved = (translateLegacyBackupJson(written) as JSONObject).discardRetiredSettings()
        val launcherPrefs = context.getSharedPreferences(SettingKeys.PREFS, Context.MODE_PRIVATE)
        val current = JSONObject(launcherPrefs.getString(SettingKeys.STATE, "{}") ?: "{}").discardRetiredSettings()
        for (key in saved.keys()) {
            if (key !in SETTINGS_OVERLAY_SKIPPED_STATE_KEYS) current.put(key, saved.get(key))
        }
        check(launcherPrefs.edit().putString(SettingKeys.STATE, current.toString()).commit()) { "Launcher settings could not be written" }
    }
    settings.optJSONObject("iconPictures")?.let { pictures ->
        val dir = File(context.filesDir, "app-icons").apply { mkdirs() }
        for (name in pictures.keys()) {
            // Names are a SHA-1 hash plus .png; anything else is not one of ours and is refused.
            require(name.matches(Regex("[0-9a-f]{40}\\.png"))) { "This backup carries an unknown icon picture: $name" }
            File(dir, name).writeBytes(Base64.decode(pictures.getString(name), Base64.NO_WRAP))
        }
    }
}
