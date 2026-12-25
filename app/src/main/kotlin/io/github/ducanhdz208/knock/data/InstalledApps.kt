package io.github.ducanhdz208.knock.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import java.text.Collator

/** [timeSink]: one of the apps that most people want a door for. */
data class InstalledApp(val packageName: String, val name: String, val timeSink: Boolean)

/** Names and icons of the apps on this phone. */
class InstalledApps(private val context: Context) {

    private val packages: PackageManager = context.packageManager
    private val icons = LruCache<String, ImageBitmap>(80)

    /** Every app with an icon in the launcher, the usual time sinks first, then by name. */
    fun all(): List<InstalledApp> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val byName = Collator.getInstance()
        return packages.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != context.packageName }
            .map { InstalledApp(it, name(it), it in TIME_SINKS) }
            .sortedWith(compareByDescending<InstalledApp> { it.timeSink }.thenBy(byName) { it.name })
    }

    fun name(packageName: String): String = try {
        val info = packages.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        packages.getApplicationLabel(info).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }

    fun isInstalled(packageName: String): Boolean = try {
        packages.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** The icon as a full square that can be cut to any shape, or null if there is none. */
    fun icon(packageName: String): ImageBitmap? {
        icons[packageName]?.let { return it }
        val drawable = try {
            packages.getApplicationIcon(packageName)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        return draw(drawable).asImageBitmap().also { icons.put(packageName, it) }
    }

    private fun draw(icon: Drawable): Bitmap {
        val bitmap = createBitmap(ICON_SIZE, ICON_SIZE)
        val canvas = Canvas(bitmap)
        if (icon is AdaptiveIconDrawable) {
            // The outer sixth of each layer is spare room for the launcher's own effects.
            val spare = ICON_SIZE / 4
            for (layer in listOfNotNull(icon.background, icon.foreground)) {
                layer.setBounds(-spare, -spare, ICON_SIZE + spare, ICON_SIZE + spare)
                layer.draw(canvas)
            }
        } else {
            canvas.drawColor(Color.WHITE)
            val edge = ICON_SIZE / 7
            icon.setBounds(edge, edge, ICON_SIZE - edge, ICON_SIZE - edge)
            icon.draw(canvas)
        }
        return bitmap
    }

    private companion object {
        const val ICON_SIZE = 192

        val TIME_SINKS = setOf(
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", // TikTok, and TikTok in Asia
            "com.instagram.android", "com.instagram.barcelona",
            "com.google.android.youtube",
            "com.facebook.katana", "com.facebook.lite", "com.facebook.orca",
            "com.twitter.android", "com.snapchat.android", "com.reddit.frontpage",
            "com.pinterest", "com.discord", "com.zing.zalo", "com.netflix.mediaclient",
            "tv.twitch.android.app", "com.shopee.vn", "com.garena.game.kgvn",
        )
    }
}
