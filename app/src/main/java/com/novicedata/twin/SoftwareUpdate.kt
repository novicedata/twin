package com.novicedata.twin

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Manual update checks use Twin's public GitHub tags and release assets. Only Update Tonight schedules work. */
internal object SoftwareUpdate {
    private const val RELEASES_FEED = "https://github.com/novicedata/twin/releases.atom"
    private const val RELEASES = "https://github.com/novicedata/twin/releases"
    private const val REFS = "https://github.com/novicedata/twin.git/info/refs?service=git-upload-pack"

    private const val PREFS = "software_update"
    private const val LAST_CHECK = "lastCheck"
    private const val CHANNEL = "software_update"
    private const val NOTIFICATION_ID = 4101
    private const val APK = "twin-beta.apk" // File name published by this fork's CI for every numeric release.

    data class Release(val version: String, val notes: String = "", val size: Long = 0L) {
        val apkUrl get() = "$RELEASES/download/v$version/$APK"
        val sumsUrl get() = "$RELEASES/download/v$version/SHA256SUMS.txt"
        val notesUrl get() = "$RELEASES/tag/v$version"
    }

    sealed interface Status {
        data object Idle : Status
        data object Checking : Status
        data object UpToDate : Status
        data class Available(val release: Release) : Status
        data class Downloading(val release: Release, val fraction: Float? = null) : Status
        /** Downloaded and verified; scheduled only if the user chose Update Tonight. */
        data class Ready(val release: Release, val tonight: Boolean) : Status
        data object Installing : Status
        data class Failed(val message: String) : Status
    }

    val status = MutableStateFlow<Status>(Status.Idle)

    /** Update work outlives the Settings page and the activity, and only one check or install runs at a time. */
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    private val busy = java.util.concurrent.atomic.AtomicBoolean(false)

    fun startCheck(context: Context) = launchExclusive { check(context.applicationContext) }
    fun startInstall(context: Context, release: Release, tonight: Boolean = false) = launchExclusive {
        val app = context.applicationContext
        if (!releaseTag.matches("v${release.version}") || !isNewer(release.version, installedVersion(app))) {
            status.value = Status.Idle
            return@launchExclusive
        }
        val apk = download(app, release) ?: return@launchExclusive
        if (tonight) {
            status.value = Status.Ready(release, tonight = SoftwareUpdateJob.scheduleInstall(app, release.version))
        } else {
            SoftwareUpdateJob.cancelInstall(app)
            installReady(app, apk)
        }
    }

    private fun launchExclusive(block: () -> Unit) {
        if (!busy.compareAndSet(false, true)) return
        scope.launch { try { block() } finally { busy.set(false) } }
    }

    // CI installs as Twin Dev alongside the release build.
    fun supported(context: Context) = context.packageName == TWIN_CLASSES || context.packageName == "$TWIN_CLASSES.dev"
    fun lastChecked(context: Context): Long = context.getSharedPreferences(PREFS, 0).getLong(LAST_CHECK, 0L)

    fun canPostNotifications(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** "Tap to finish updating": used when the install needs a confirmation and Twin isn't on screen. False if it can't be posted. */
    fun postConfirm(context: Context, confirm: Intent): Boolean {
        if (!canPostNotifications(context)) return false
        val manager = context.getSystemService(android.app.NotificationManager::class.java) ?: return false
        manager.createNotificationChannel(android.app.NotificationChannel(CHANNEL, context.getString(R.string.software_updates_channel),
            android.app.NotificationManager.IMPORTANCE_DEFAULT))
        val tap = PendingIntent.getActivity(context, 1, confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return runCatching { manager.notify(NOTIFICATION_ID, android.app.Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(context.getString(R.string.finish_updating_twin)).setContentText(context.getString(R.string.tap_to_install_the_update)).setContentIntent(tap).setAutoCancel(true).build()) }.isSuccess
    }

    /** On replacement, retire jobs and preferences from old installs without a recurring startup hook. */
    internal fun replaced(context: Context, pending: BroadcastReceiver.PendingResult) {
        scope.launch {
            try {
                context.getSystemService(android.app.job.JobScheduler::class.java)?.apply {
                    cancel(4102)
                    cancel(4103)
                }
                context.getSystemService(android.app.NotificationManager::class.java)?.apply {
                    cancel(NOTIFICATION_ID)
                    deleteNotificationChannel("supporter_reminder")
                }
                val prefs = context.getSharedPreferences(PREFS, 0)
                if (prefs.all.keys.any { it != LAST_CHECK }) {
                    prefs.edit().clear().putLong(LAST_CHECK, lastChecked(context)).apply()
                }
                val shared = context.getSharedPreferences("twin", 0)
                shared.edit().apply {
                    shared.all.keys.filter { it.startsWith("supporter_") || it.startsWith("dev_") || it == "fold_hinge_capability_root" }
                        .forEach { remove(it) }
                }.apply()
                for (name in listOf("supporters.json", "roadmap.json", "roadmap.failed")) File(context.filesDir, name).delete()
                updatesDir(context).deleteRecursively()
                SoftwareUpdateJob.cancelInstall(context)
            } catch (_: Exception) {
                // Cleanup is best effort. The job ID check also rejects work left behind by older builds.
            } finally { pending.finish() }
        }
    }

    fun installedVersion(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "0"

    /**
     * Semantic versions: numbers part by part, and a pre-release comes before its release
     * (0.7.0-beta.1 < 0.7.0-beta.2 < 0.7.0).
     */
    fun isNewer(candidate: String, installed: String): Boolean {
        // Three eras, oldest first: the inherited 0.x line, this fork's 27.b... builds, and Twin's own
        // semver from 1.0.0. A later era is newer whatever its numbers say, so 1.0.0 beats 27.b.8.14.2 and
        // no 27.b build is ever offered to a phone already on 1.0.0.
        fun era(v: String): Int {
            val core = v.removePrefix("v").substringBefore('-').split('.')
            return when {
                core.size == 5 && core[1] == "b" -> 1
                (core.firstOrNull()?.toIntOrNull() ?: 0) >= 1 -> 2
                else -> 0
            }
        }
        if (era(candidate) != era(installed)) return era(candidate) > era(installed)
        fun split(v: String) = v.removePrefix("v").split('-', limit = 2).let { it[0].split('.').map { n -> n.toIntOrNull() ?: 0 } to it.getOrNull(1) }
        val (coreA, preA) = split(candidate); val (coreB, preB) = split(installed)
        for (i in 0 until maxOf(coreA.size, coreB.size)) {
            val x = coreA.getOrElse(i) { 0 }; val y = coreB.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        if (preA == null || preB == null) return preA == null && preB != null
        val a = preA.split('.'); val b = preB.split('.')
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrNull(i) ?: return false; val y = b.getOrNull(i) ?: return true
            val nx = x.toIntOrNull(); val ny = y.toIntOrNull()
            val order = if (nx != null && ny != null) nx.compareTo(ny) else x.compareTo(y)
            if (order != 0) return order > 0
        }
        return false
    }

    private val releaseTag = Regex("""v\d+\.\d+\.\d+(?:\.\d+)?""")

    /** Only numeric Twin release tags can name an installable asset. */
    internal fun newestOf(tags: List<String>): Release? =
        tags.filter(releaseTag::matches).reduceOrNull { a, b -> if (isNewer(b, a)) b else a }
            ?.let { Release(it.removePrefix("v")) }

    private fun publicRelease(): Release? {
        // The feed can lag behind the repository after a rename, so read the public refs too.
        val feed = runCatching { fetch(RELEASES_FEED) }.getOrNull()
        val feedTags = feed?.let {
            Regex("<id>tag:github\\.com,2008:Repository/\\d+/(v[^<]+)</id>").findAll(it)
                .map { match -> match.groupValues[1] }.toList()
        }
        val refTags = runCatching {
            Regex("refs/tags/(v[^\\s\\u0000]+)").findAll(fetch(REFS))
                .map { match -> match.groupValues[1].removeSuffix("^{}") }.toList()
        }.getOrNull()
        if (feed == null && refTags == null) error("no release list")
        val newest = newestOf(refTags.orEmpty() + feedTags.orEmpty()) ?: return null
        // GitHub's Atom content is escaped HTML. The card still links to the release if the feed lacks this tag.
        val entry = feed?.substringAfter("/v${newest.version}</id>", "")?.substringBefore("</entry>")
        val content = entry?.substringAfter("<content", "")?.substringAfter('>', "")?.substringBefore("</content>", "")
        if (content.isNullOrBlank()) return newest
        fun plain(html: String) = android.text.Html.fromHtml(html, android.text.Html.FROM_HTML_MODE_COMPACT).toString()
        val notes = runCatching { plain(plain(content.take(20_000))).trim() }.getOrDefault("")
        return newest.copy(notes = notes)
    }

    private fun check(context: Context) {
        if (!supported(context)) return
        status.value = Status.Checking
        status.value = runCatching {
            val newest = publicRelease() ?: return@runCatching Status.Failed(context.getString(R.string.no_release_has_an_apk))
            context.getSharedPreferences(PREFS, 0).edit().putLong(LAST_CHECK, System.currentTimeMillis()).apply()
            if (!isNewer(newest.version, installedVersion(context))) Status.UpToDate
            else readyApk(context)?.takeIf { it.first.version == newest.version }?.let {
                Status.Ready(it.first, tonight = SoftwareUpdateJob.scheduled(context, newest.version))
            } ?: Status.Available(newest)
        }.getOrElse { Status.Failed(context.getString(R.string.couldn_t_check_for_updates_check_your_co)) }
    }

    /** Retry if a user-initiated operation still owns the download directory. */
    internal fun installTonight(context: Context, version: String): Boolean {
        if (!busy.compareAndSet(false, true)) return true
        try {
            val ready = readyApk(context) ?: return false
            if (ready.first.version == version) installReady(context, ready.second)
            return false
        } finally { busy.set(false) }
    }

    private fun updatesDir(context: Context) = File(context.filesDir, "updates")

    /** Update Now and Update Tonight share this path, including retries after an installer cancellation. */
    private fun download(context: Context, release: Release): File? {
        readyApk(context)?.takeIf { it.first.version == release.version }?.let { return it.second }
        status.value = Status.Downloading(release)
        return runCatching {
            SoftwareUpdateJob.cancelInstall(context) // A new download replaces the file for any earlier request.
            val dir = updatesDir(context).apply { deleteRecursively(); mkdirs() }
            val apk = File(dir, "Twin-${release.version}.apk.part")
            download(release.apkUrl, apk, release.size) {
                status.value = Status.Downloading(release, it)
            }
            val expected = fetch(release.sumsUrl).lineSequence().firstOrNull { it.trim().endsWith(" $APK") }
                ?.substringBefore(' ')?.trim()
            require(expected != null && expected.equals(sha256(apk), ignoreCase = true)) { context.getString(R.string.the_download_didn_t_match_its_checksum) }
            require(sameSigner(context, apk)) { context.getString(R.string.the_update_isn_t_signed_with_twin_s_key) }
            val verified = File(dir, "Twin-${release.version}.apk")
            check(apk.renameTo(verified)) { context.getString(R.string.the_update_couldn_t_be_downloaded) }
            File(dir, "release.json").writeText(JSONObject().put("version", release.version).put("notes", release.notes.take(4000)).toString())
            verified
        }.getOrElse {
            updatesDir(context).deleteRecursively()
            status.value = Status.Failed(it.message ?: context.getString(R.string.the_update_couldn_t_be_downloaded))
            null
        }
    }

    /** A verified download that's newer than what's installed, with its release info. */
    private fun readyApk(context: Context): Pair<Release, File>? = runCatching {
        val dir = updatesDir(context)
        val info = JSONObject(File(dir, "release.json").readText())
        val version = info.getString("version")
        if (!releaseTag.matches("v$version") || !isNewer(version, installedVersion(context))) { dir.deleteRecursively(); return null }
        val apk = File(dir, "Twin-$version.apk").takeIf { it.exists() } ?: return null
        Release(version, info.optString("notes"), apk.length()) to apk
    }.getOrNull()

    private fun installReady(context: Context, apk: File) {
        status.value = Status.Installing
        runCatching {
            require(sameSigner(context, apk)) { context.getString(R.string.the_update_isn_t_signed_with_twin_s_key) }
            install(context, apk)
        }.onFailure { status.value = Status.Failed(it.message ?: context.getString(R.string.the_update_couldn_t_be_installed)) }
    }

    /** The verified file survives both a cancelled prompt and process death. */
    internal fun cancelled(context: Context) {
        status.value = readyApk(context)?.let { Status.Ready(it.first, tonight = false) } ?: Status.Idle
    }

    private fun open(url: String, timeout: Int) = (URL(url).openConnection() as HttpURLConnection).apply {
        setRequestProperty("User-Agent", "Twin") // english-only
        connectTimeout = 10_000
        readTimeout = timeout
        instanceFollowRedirects = true
    }

    /** A small file, such as the checksums, read whole. */
    private fun fetch(url: String): String {
        val c = open(url, 15_000)
        try { return c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    private fun download(url: String, target: File, expectedSize: Long, onProgress: (Float?) -> Unit) {
        val c = open(url, 60_000)
        try {
            val total = c.contentLengthLong.takeIf { it > 0 } ?: expectedSize
            var done = 0L; var reported = -1
            c.inputStream.use { input -> target.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer); if (n < 0) break
                    out.write(buffer, 0, n); done += n
                    val percent = if (total > 0) (done * 100 / total).toInt() else -1
                    if (percent != reported) { reported = percent; onProgress(if (total > 0) done.toFloat() / total else null) }
                }
            } }
        } finally { c.disconnect() }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> val buf = ByteArray(64 * 1024); while (true) { val n = input.read(buf); if (n < 0) break; digest.update(buf, 0, n) } }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun sameSigner(context: Context, apk: File): Boolean {
        val pm = context.packageManager
        val archive = pm.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNING_CERTIFICATES) ?: return false
        if (archive.packageName != context.packageName) return false
        val installed = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val a = archive.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        val b = installed.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        return a.isNotEmpty() && a == b
    }

    private fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            // Once Twin installed itself, Android 12+ can update it without asking again.
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                apk.inputStream().use { input -> session.openWrite("twin.apk", 0, apk.length()).use { out -> input.copyTo(out); session.fsync(out) } }
                val intent = Intent(context, SoftwareUpdateReceiver::class.java)
                // Mutable so the installer can add its status extras; the intent is explicit to Twin's own receiver.
                val pending = PendingIntent.getBroadcast(context, sessionId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                session.commit(pending.intentSender)
            }
        } catch (error: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            throw error
        }
    }
}

/** Android's installer reports back here; when it needs the user's OK, its confirmation screen is shown. */
class SoftwareUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            SoftwareUpdate.replaced(context.applicationContext, goAsync() ?: return)
            return
        }
        when (installOutcome(intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE))) {
            InstallOutcome.NEEDS_CONFIRM -> {
                @Suppress("DEPRECATION") val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                // Android may block starting a screen while Twin isn't in front, so then ask with a notification.
                if (TwinForeground.visible.value) runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                else if (!SoftwareUpdate.postConfirm(context, confirm))
                    SoftwareUpdate.status.value = SoftwareUpdate.Status.Failed(context.getString(R.string.the_update_is_downloaded_open_software_u))
            }
            InstallOutcome.SUCCESS -> Unit
            // Cancel on Android's prompt: the download is still good, so offer it again rather than showing a failure.
            InstallOutcome.CANCELLED -> SoftwareUpdate.cancelled(context)
            InstallOutcome.FAILED -> SoftwareUpdate.status.value = SoftwareUpdate.Status.Failed(
                intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)?.let { context.getString(R.string.the_update_wasn_t_installed_1_s, it) } ?: context.getString(R.string.the_update_wasn_t_installed))
        }
    }
}

/** The sole scheduled job is a one-shot install the user requested for tonight. */
class SoftwareUpdateJob : android.app.job.JobService() {
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: android.app.job.JobParameters): Boolean {
        // Jobs left by an older build must never be interpreted as a request to install.
        if (params.jobId != INSTALL) return false
        val version = params.extras.getString(VERSION) ?: return false
        scope.launch {
            val retry = SoftwareUpdate.installTonight(applicationContext, version)
            jobFinished(params, retry)
        }
        return true
    }

    override fun onStopJob(params: android.app.job.JobParameters): Boolean {
        scope.coroutineContext.cancelChildren()
        return params.jobId == INSTALL
    }

    companion object {
        private const val INSTALL = 4104
        private const val VERSION = "version"

        private fun scheduler(context: Context) = context.getSystemService(android.app.job.JobScheduler::class.java)

        fun scheduleInstall(context: Context, version: String): Boolean = runCatching {
            val service = android.content.ComponentName(context, SoftwareUpdateJob::class.java)
            val request = android.app.job.JobInfo.Builder(INSTALL, service)
                .setRequiresDeviceIdle(true).setRequiresCharging(true)
                .setExtras(android.os.PersistableBundle().apply { putString(VERSION, version) }).build()
            scheduler(context)?.schedule(request) == android.app.job.JobScheduler.RESULT_SUCCESS
        }.getOrDefault(false)

        fun scheduled(context: Context, version: String) =
            scheduler(context)?.getPendingJob(INSTALL)?.extras?.getString(VERSION) == version

        fun cancelInstall(context: Context) { scheduler(context)?.cancel(INSTALL) }
    }
}
