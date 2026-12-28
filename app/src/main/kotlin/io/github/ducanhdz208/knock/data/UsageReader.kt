package io.github.ducanhdz208.knock.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process

/** Reads how long each app was on screen, from Android's own usage log. */
class UsageReader(private val context: Context) {

    private val manager = context.getSystemService(UsageStatsManager::class.java)

    fun isAllowed(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName,
        )
        // "Default" means that the plain permission decides, for example after `adb install -g`.
        return mode == AppOpsManager.MODE_ALLOWED || mode == AppOpsManager.MODE_DEFAULT &&
            context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
    }

    /** Milliseconds on screen between two moments, for each app that was used. */
    fun between(from: Long, until: Long): Map<String, Long> {
        val tally = ScreenTally(from)
        val events = manager?.queryEvents(from, until) ?: return emptyMap()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val screen = event.className ?: ""
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> tally.shown(event.packageName, screen, event.timeStamp)
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED,
                -> tally.hidden(event.packageName, screen, event.timeStamp)
                UsageEvents.Event.DEVICE_SHUTDOWN -> tally.allHidden(event.timeStamp)
            }
        }
        return tally.finish(until)
    }

    /** The app whose screen came up last, or null if that is not known. */
    fun inFront(now: Long = System.currentTimeMillis()): String? {
        val events = manager?.queryEvents(now - 60 * 60_000L, now) ?: return null
        val event = UsageEvents.Event()
        var last: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) last = event.packageName
        }
        return last
    }

    /** The app that came to the front since the last time this was asked, or null if none did. */
    fun newInFront(arrivals: Arrivals, now: Long = System.currentTimeMillis()): String? {
        val events = manager?.queryEvents(arrivals.readFrom(now), now) ?: return null
        val event = UsageEvents.Event()
        var last: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED && arrivals.isNew(event.timeStamp)) {
                last = event.packageName
            }
        }
        return last
    }
}

/** Remembers how far the usage log has been read, for somebody who reads it over and over. */
class Arrivals(since: Long) {
    private var seen = since

    /** Where to begin reading. It goes back a little, because Android may write an arrival down late. */
    fun readFrom(now: Long): Long {
        if (now < seen) seen = now // the clock was set back
        return maxOf(seen, now - REACH)
    }

    fun isNew(at: Long): Boolean {
        if (at <= seen) return false
        seen = at
        return true
    }

    private companion object {
        const val REACH = 10_000L
    }
}

/**
 * Adds up time on screen from "shown" and "hidden" reports.
 * An app can show several screens at once, so its time runs while at least one is up.
 */
class ScreenTally(private val start: Long) {
    private val showing = HashMap<String, MutableSet<String>>()
    private val since = HashMap<String, Long>()
    private val total = HashMap<String, Long>()
    private val seen = HashSet<String>()

    fun shown(app: String, screen: String, at: Long) {
        seen += app
        val screens = showing.getOrPut(app) { HashSet() }
        if (screens.isEmpty()) since[app] = at
        screens += screen
    }

    fun hidden(app: String, screen: String, at: Long) {
        val screens = showing[app]
        if (screens.isNullOrEmpty()) {
            // Hidden without having been shown: it was already open when the period began.
            if (seen.add(app)) total.merge(app, at - start, Long::plus)
            return
        }
        if (screens.remove(screen) && screens.isEmpty()) stop(app, at)
    }

    fun allHidden(at: Long) = since.keys.toList().forEach {
        showing[it]?.clear()
        stop(it, at)
    }

    fun finish(at: Long): Map<String, Long> {
        allHidden(at)
        return total
    }

    private fun stop(app: String, at: Long) {
        val from = since.remove(app) ?: return
        total.merge(app, (at - from).coerceAtLeast(0), Long::plus)
    }
}
