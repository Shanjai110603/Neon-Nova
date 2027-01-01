package org.nextgen.launcher.features.icons

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import androidx.core.content.res.ResourcesCompat
import org.xmlpull.v1.XmlPullParser

/**
 * Universal icon pack loader supporting Nova / Apex / ADW standard appfilter.xml format.
 */
class IconPackLoader(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    data class IconPackInfo(
        val packageName: String,
        val label: String,
        val icon: Drawable?
    )

    /**
     * Discovers all installed icon packs supporting standard launcher theme intents.
     */
    fun getInstalledIconPacks(): List<IconPackInfo> {
        val iconPacks = mutableListOf<IconPackInfo>()
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme"
        )

        val foundPackages = mutableSetOf<String>()
        for (action in actions) {
            val intent = android.content.Intent(action)
            val resolveInfos = packageManager.queryIntentActivities(intent, 0)
            for (ri in resolveInfos) {
                val pkg = ri.activityInfo.packageName
                if (foundPackages.add(pkg)) {
                    val label = ri.loadLabel(packageManager)?.toString() ?: pkg
                    val icon = ri.loadIcon(packageManager)
                    iconPacks.add(IconPackInfo(pkg, label, icon))
                }
            }
        }
        return iconPacks
    }

    /**
     * Parses the icon pack's appfilter.xml and builds a ComponentName -> drawable resource name mapping.
     */
    fun loadIconPackMapping(packPackage: String): Map<String, String> {
        val mapping = mutableMapOf<String, String>()
        try {
            val packRes = packageManager.getResourcesForApplication(packPackage)
            val appFilterResId = packRes.getIdentifier("appfilter", "xml", packPackage)
            if (appFilterResId == 0) return mapping

            val parser = packRes.getXml(appFilterResId)
            var eventType = parser.eventType

            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                    val component = parser.getAttributeValue(null, "component")
                    val drawable = parser.getAttributeValue(null, "drawable")
                    if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                        // component format: "ComponentInfo{com.example/com.example.MainActivity}"
                        val cleanComponent = extractComponentKey(component)
                        if (cleanComponent.isNotBlank()) {
                            mapping[cleanComponent] = drawable
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Exception) {
            // Graceful fallback if icon pack structure is malformed
        }
        return mapping
    }

    /**
     * Loads a specific drawable from an icon pack.
     */
    fun loadDrawableFromPack(packPackage: String, drawableName: String): Drawable? {
        return try {
            val packRes = packageManager.getResourcesForApplication(packPackage)
            val resId = packRes.getIdentifier(drawableName, "drawable", packPackage)
            if (resId != 0) {
                ResourcesCompat.getDrawable(packRes, resId, null)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractComponentKey(rawComponent: String): String {
        return try {
            val start = rawComponent.indexOf('{')
            val end = rawComponent.indexOf('}')
            if (start != -1 && end != -1) {
                rawComponent.substring(start + 1, end).trim()
            } else {
                rawComponent.trim()
            }
        } catch (_: Exception) {
            rawComponent
        }
    }
}
