package io.github.ducanhdz208.knock

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import io.github.ducanhdz208.knock.data.House
import io.github.ducanhdz208.knock.data.InstalledApps
import io.github.ducanhdz208.knock.data.Secret
import io.github.ducanhdz208.knock.data.UsageReader
import io.github.ducanhdz208.knock.keeper.Cloud
import io.github.ducanhdz208.knock.service.DoorCheck
import io.github.ducanhdz208.knock.service.DoorService
import io.github.ducanhdz208.knock.service.FocusAlarm
import io.github.ducanhdz208.knock.service.Notices
import io.github.ducanhdz208.knock.update.UpdateJob
import io.github.ducanhdz208.knock.update.Updates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Holds the few things that every screen and the door service share. */
class KnockApp : Application() {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val house by lazy { House(filesDir, scope) }
    val usage by lazy { UsageReader(this) }
    val apps by lazy { InstalledApps(this) }

    val updates by lazy { Updates(this, scope) }

    private val secrets = Cloud.entries.associateWith { cloud ->
        // Claude came first, and its file keeps its old name.
        lazy { Secret(this, if (cloud == Cloud.CLAUDE) "api_key" else cloud.name.lowercase() + "_key") }
    }

    fun secret(cloud: Cloud): Secret = secrets.getValue(cloud).value

    /** Android shows the names of the notification channels, so they follow the language too. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Notices.createChannels(this)
    }

    override fun onCreate() {
        super.onCreate()
        Notices.createChannels(this)
        // The focus timer follows the session wherever it is started, ended or restored.
        scope.launch {
            house.doorway.state.map { it.focus }.distinctUntilChanged().collect { FocusAlarm.follow(this@KnockApp, it) }
        }
        scope.launch {
            house.settings.state.map { it.doors.isNotEmpty() }.distinctUntilChanged().collect { hasDoors ->
                DoorCheck.follow(this@KnockApp, hasDoors)
                DoorService.start(this@KnockApp)
            }
        }
        scope.launch {
            house.settings.state.map { it.autoUpdate }.distinctUntilChanged().collect { UpdateJob.follow(this@KnockApp, it) }
        }
    }
}

val Context.knock: KnockApp get() = applicationContext as KnockApp
