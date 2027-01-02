package org.nextgen.launcher.features.icons

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.Xml
import androidx.core.content.res.ResourcesCompat
import java.io.IOException
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

/** Finds installed icon packs that use the common `appfilter.xml` format. */
class IconPackLoader(private val context: Context) {

    data class IconPackInfo(val packageName: String, val label: String)

    fun installedPacks(): List<IconPackInfo> = THEME_ACTIONS
        .flatMap { context.packageManager.queryIntentActivities(Intent(it), 0) }
        .distinctBy { it.activityInfo.packageName }
        .map { IconPackInfo(it.activityInfo.packageName, it.activityInfo.applicationInfo.loadLabel(context.packageManager).toString()) }
        .sortedBy { it.label.lowercase() }

    /** Returns null when the pack is not installed any more. */
    fun open(packageName: String): IconPack? = try {
        IconPack(packageName, context.packageManager.getResourcesForApplication(packageName))
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private companion object {
        val THEME_ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme")
    }
}

/** One installed pack. Its index is read on first use, which can be slow, so use it off the main thread. */
class IconPack(val packageName: String, private val resources: android.content.res.Resources) {

    private val drawables: Map<String, String> by lazy(::readIndex)

    /** Every picture listed in the index, for choosing one by hand. */
    fun allNames(): List<String> = drawables.values.distinct().sorted()

    fun iconFor(packageName: String, activityName: String): Drawable? = drawables["$packageName/$activityName"]?.let(::named)

    fun named(name: String): Drawable? {
        return try {
            @Suppress("DiscouragedApi") // packs are only addressable by name
            val id = resources.getIdentifier(name, "drawable", this.packageName)
            if (id == 0) null else ResourcesCompat.getDrawable(resources, id, null)
        } catch (_: RuntimeException) {
            null // broken drawable in a third-party app
        }
    }

    private fun readIndex(): Map<String, String> = try {
        @Suppress("DiscouragedApi")
        val id = resources.getIdentifier("appfilter", "xml", packageName)
        if (id != 0) {
            resources.getXml(id).use(::parseIndex)
        } else {
            resources.assets.open("appfilter.xml").use { stream ->
                parseIndex(Xml.newPullParser().apply { setInput(stream, null) })
            }
        }
    } catch (e: XmlPullParserException) {
        unreadable(e)
    } catch (e: IOException) {
        unreadable(e)
    }

    private fun unreadable(e: Exception): Map<String, String> {
        Log.w("IconPack", "Could not read the index of $packageName", e)
        return emptyMap()
    }

    companion object {
        /** Maps "package/activity" to a drawable name. */
        fun parseIndex(parser: XmlPullParser): Map<String, String> {
            val map = mutableMapOf<String, String>()
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "item") {
                    val component = parser.getAttributeValue(null, "component")
                        ?.substringAfter('{', "")?.substringBefore('}')?.trim().orEmpty()
                    val drawable = parser.getAttributeValue(null, "drawable").orEmpty()
                    if ('/' in component && drawable.isNotEmpty()) map.putIfAbsent(fullName(component), drawable)
                }
                parser.next()
            }
            return map
        }

        /** Packs may shorten "com.a/com.a.Main" to "com.a/.Main". */
        private fun fullName(component: String): String {
            val (pkg, activity) = component.split('/', limit = 2)
            return if (activity.startsWith(".")) "$pkg/$pkg$activity" else component
        }
    }
}
