package com.novicedata.twin

import android.content.Context

/**
 * Recent-app dots under dock icons. Android doesn't tell launchers which apps are
 * running, so this uses Usage Access: apps opened in the last [WINDOW_MS].
 */
internal object RecentUse {
    const val WINDOW_MS = 60L * 60 * 1000

    fun packages(context: Context, now: Long = System.currentTimeMillis()): Set<String> = runCatching {
        if (!Suggestions.hasUsageAccess(context)) return emptySet()
        val usage = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
        usage.queryUsageStats(android.app.usage.UsageStatsManager.INTERVAL_BEST, now - WINDOW_MS, now)
            .filter { it.lastTimeUsed >= now - WINDOW_MS && it.totalTimeInForeground > 0 && it.packageName != context.packageName }
            .map { it.packageName }.toSet()
    }.getOrDefault(emptySet())
}

/** Packages to mark with a dot in the dock. */
internal val LocalRecentPackages = androidx.compose.runtime.staticCompositionLocalOf { emptySet<String>() }
