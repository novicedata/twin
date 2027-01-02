package com.novicedata.twin

import android.content.Context
import org.json.JSONObject

/** Identifies the installed debug or fast build in a crash report. */
internal object DevBuild {
    fun isDevApp(context: Context) = context.packageName.endsWith(".dev")

    fun label(context: Context): String? = if (!isDevApp(context)) null else runCatching {
        context.assets.open("dev-build.json").bufferedReader().use { parseLabel(it.readText()) }
    }.getOrNull()

    fun parseLabel(json: String): String {
        val info = JSONObject(json)
        val build = info.optInt("build").takeIf { it > 0 }?.let { "Build $it" } // english-only
        val sha = info.getString("sha") + if (info.optBoolean("dirty")) "+" else ""
        return listOfNotNull(build, info.getString("branch"), sha).joinToString(" · ")
    }
}
