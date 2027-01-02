package com.novicedata.twin

import android.content.Context
import android.content.Intent
import android.os.Build
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Local crash reports, no analytics: the last few crashes are written to Twin's private storage and nothing
 * leaves the phone unless you share a report yourself (Settings › General › Advanced › Crash Reports).
 */
internal object CrashLog {
    private const val DIR = "crashes"
    private const val KEEP = 5

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Diagnostics.onStart(app)
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(app, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    internal fun dir(context: Context) = File(context.filesDir, DIR).apply { mkdirs() }

    /** Twin version, phone and screen: the lines every report starts with. */
    internal fun environment(context: Context): String {
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        val version = info?.versionName
        // The version code and whether this is a release build name the exact build: a crash's obfuscated stack can only be read
        // against that build's mapping, and the Twin Dev chip (build number, branch, commit) names a test build.
        val kind = if (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) "debuggable" else "release"
        // Every line here is read while Twin is crashing, so none may be the reason a report is lost: a failed read leaves its part out.
        val dev = DevBuild.label(context)?.let { " · $it" }.orEmpty()
        return "Twin: $version (code ${info?.longVersionCode ?: "?"}, $kind$dev)\n" +
            "Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})\n" +
            "Build: ${Diagnostics.buildDisplay()}\n" +
            "Screen: ${Diagnostics.screenSummary(context)}"
    }

    /** Writes one report file of [kind] and keeps only the newest few. */
    internal fun save(context: Context, kind: String, text: String) {
        val folder = dir(context)
        File(folder, "$kind-${System.currentTimeMillis()}.txt").writeText(text)
        reports(context).drop(KEEP).forEach { it.delete() }
    }

    internal fun report(context: Context, threadName: String, error: Throwable, now: LocalDateTime = LocalDateTime.now()): String =
        buildString {
            appendLine("Twin crash report")
            appendLine("Time: ${now.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)}")
            appendLine(environment(context))
            appendLine("Thread: $threadName")
            runCatching { Diagnostics.processReport() }.getOrNull()?.let { appendLine(it) }
            runCatching { Diagnostics.widgetReport() }.getOrNull()?.let { appendLine(it) }
            appendLine()
            appendLine(error.stackTraceToString())
            Diagnostics.trailText().takeIf { it.isNotBlank() }?.let { appendLine("Before it:"); append(it) }
        }

    private fun write(context: Context, thread: Thread, error: Throwable) = save(context, "crash", report(context, thread.name, error))

    /** Newest first; only report files (not the saved trail). */
    fun reports(context: Context): List<File> = dir(context).listFiles()
        ?.filter { it.name.endsWith(".txt") && it.name.substringBefore('-') in KINDS }
        ?.sortedByDescending { it.name.substringAfter('-') }.orEmpty()

    private val KINDS = setOf("crash", "exit", "restart")

    fun clear(context: Context) { reports(context).forEach { it.delete() } }

    /** Share sheet with the report text, so you choose where it goes. */
    fun shareIntent(file: File): Intent = Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Twin crash report")
            .putExtra(Intent.EXTRA_TEXT, file.readText().take(60_000)), "Share crash report")
}
