package io.github.ducanhdz208.knock.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.SessionParams
import android.content.pm.PackageManager
import android.util.Log
import io.github.ducanhdz208.knock.BuildConfig
import io.github.ducanhdz208.knock.data.JsonStore
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.service.DoorService
import io.github.ducanhdz208.knock.service.Notices
import io.github.ducanhdz208.knock.ui.gate.GateActivity
import io.github.ducanhdz208.knock.ui.gate.GateWindow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException

/** Where the app stands with new versions. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Current : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val share: Float) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val at: Step) : UpdateState

    enum class Step { LOOKING, LOADING, INSTALLING }
}

/** What has to be remembered between two looks. */
@Serializable
data class UpdateMemory(
    val checkedAt: Long = 0,
    val toldAbout: String = "", // the version that a notification was shown for
    val wanted: String = "", // the version that the person asked to install
)

/**
 * Keeps Knock up to date from its public releases. Android installs a new version only if it is
 * signed with the same key as this one, so nobody else can slip one in.
 */
class Updates(private val context: Context, private val scope: CoroutineScope) {

    val memory = JsonStore(File(context.filesDir, "updates.json"), UpdateMemory.serializer(), UpdateMemory(), scope)
    private val current = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = current.asStateFlow()
    private val asked = MutableStateFlow<Intent?>(null)
    private val busy = Mutex()

    /** The installation that Android is busy with. */
    @Volatile
    private var session = NONE

    /** Android's own "Update this app?" window. It waits here until a screen has opened it. */
    val question: StateFlow<Intent?> = asked.asStateFlow()

    fun questionShown() {
        asked.value = null
        Notices.hideUpdate(context)
    }

    /** Android asks once per app whether it may install others, even new versions of itself. */
    fun mayInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    /**
     * Looks for a new version and lets [state] tell what it finds. The work belongs to the app, not
     * to a screen: it goes on when the phone is turned or the page is closed.
     */
    fun look() {
        scope.launch { check() }
    }

    /** Looks at most twice a day, when the person opens the app. */
    fun lookIfDue() {
        if (System.currentTimeMillis() - memory.value.checkedAt > 12 * 60 * 60_000L) look()
    }

    /** Installs what the person asked for. */
    fun installNow(release: Release) {
        scope.launch { install(release, wanted = true) }
    }

    /** Looks for a new version. Null means that there is none, or that it can't be told now. */
    private suspend fun check(): Release? {
        if (!busy.tryLock()) return null
        val before = current.value
        try {
            current.value = UpdateState.Checking
            val release = Releases.latest()
            memory.update { it.copy(checkedAt = System.currentTimeMillis()) }
            val fresh = release?.takeIf { isNewer(it.version, BuildConfig.VERSION_NAME) }
            current.value = fresh?.let(UpdateState::Available) ?: UpdateState.Current
            return fresh
        } catch (e: CancellationException) {
            current.value = before // or it would say "Checking" for ever
            throw e
        } catch (e: IOException) {
            Log.w("Knock", "Could not look for a new version", e)
            current.value = UpdateState.Failed(UpdateState.Step.LOOKING)
            return null
        } finally {
            busy.unlock()
        }
    }

    /** Fetches [release] and hands it to Android, which closes the app and puts the new one in its place. */
    private suspend fun install(release: Release, wanted: Boolean) {
        if (!busy.tryLock()) return
        try {
            if (wanted) memory.update { it.copy(wanted = release.version) }
            current.value = UpdateState.Downloading(release, 0f)
            val apk = File(context.cacheDir, "update.apk")
            Releases.download(release, apk) { current.value = UpdateState.Downloading(release, it) }
            current.value = UpdateState.Installing(release)
            withContext(Dispatchers.IO) { handOver(apk, release.version) }
        } catch (e: CancellationException) {
            current.value = UpdateState.Available(release)
            throw e
        } catch (e: Exception) { // Android has many ways to refuse, and none of them may stop the app
            Log.w("Knock", "Could not install the new version", e)
            val loading = current.value is UpdateState.Downloading
            current.value = UpdateState.Failed(if (loading) UpdateState.Step.LOADING else UpdateState.Step.INSTALLING)
        } finally {
            busy.unlock()
        }
    }

    /** The nightly turn: nobody is looking, so it either works without a question or leaves a note. */
    suspend fun updateQuietly() {
        if (GateActivity.isShowing || GateWindow.isShowing || context.knock.house.doorway.value.focus != null) return
        val release = check() ?: return
        if (mayInstall()) {
            install(release, wanted = false)
        } else if (memory.value.toldAbout != release.version) {
            memory.update { it.copy(toldAbout = release.version) }
            Notices.updateReady(context, release.version, install = null)
        }
    }

    private fun handOver(apk: File, version: String) {
        val info = context.packageManager.getPackageArchiveInfo(apk.path, PackageManager.PackageInfoFlags.of(0))
        if (info?.packageName != context.packageName) throw IOException("Not Knock")
        val installer = context.packageManager.packageInstaller
        // A question that nobody answered is out of date now.
        for (old in installer.mySessions) installer.abandonSession(old.sessionId)
        val params = SessionParams(SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            setRequireUserAction(SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        session = id
        installer.openSession(id).use { open ->
            open.openWrite("knock.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                open.fsync(out)
            }
            val report = PendingIntent.getBroadcast(
                context, 0, Intent(context, InstallReceiver::class.java).putExtra(VERSION, version),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE, // Android adds the result
            )
            open.commit(report.intentSender)
        }
        apk.delete()
    }

    /** Android's report on an installation. */
    internal fun report(news: Intent) {
        val about = news.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, NONE)
        if (session != NONE && session != about) return // an older one, which was given up
        when (val status = news.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Unit // the new version is about to start
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val window = news.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) ?: return
                val inView = asked.subscriptionCount.value > 0
                asked.value = window
                if (!inView) Notices.updateReady(context, news.getStringExtra(VERSION).orEmpty(), window)
            }
            else -> {
                Log.w("Knock", "Not installed: $status ${news.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                questionShown()
                // The page may have moved on, for example when it was opened again and looked anew.
                val release = (current.value as? UpdateState.Installing)?.release ?: return
                val byPerson = status == PackageInstaller.STATUS_FAILURE_ABORTED
                current.value =
                    if (byPerson) UpdateState.Available(release) else UpdateState.Failed(UpdateState.Step.INSTALLING)
            }
        }
    }

    private companion object {
        const val NONE = -1
        const val VERSION = "version"
    }
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = context.knock.updates.report(intent)
}

/** Runs in the new version, right after it took the place of the old one. */
class ReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val memory = context.knock.updates.memory
        // The app closed under the finger of somebody who asked for this. Tell them that it is done.
        if (memory.value.wanted == BuildConfig.VERSION_NAME) Notices.updated(context, BuildConfig.VERSION_NAME)
        memory.update { it.copy(wanted = "", toldAbout = "") }
        // Up to 1.3.2 the doors were watched by an accessibility service, which needed other permissions.
        val hasDoors = context.knock.house.settings.value.doors.isNotEmpty()
        if (hasDoors && !DoorService.mayStandInFront(context)) Notices.needsPermission(context)
        DoorService.start(context)
    }
}
