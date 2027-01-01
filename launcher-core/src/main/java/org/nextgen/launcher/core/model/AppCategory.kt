package org.nextgen.launcher.core.model

import android.content.pm.ApplicationInfo
import android.os.Build

/**
 * Standard categorized app classification.
 */
enum class AppCategory(val displayName: String) {
    ALL("All"),
    COMMUNICATION("Communication"),
    SOCIAL("Social"),
    PRODUCTIVITY("Productivity"),
    TOOLS("Utilities & Tools"),
    ENTERTAINMENT("Entertainment"),
    MEDIA("Media & Audio"),
    GAMES("Games"),
    NEWS("News & Reading"),
    FINANCE("Finance"),
    DEVELOPMENT("Developer"),
    HIDDEN("Hidden"),
    UNCATEGORIZED("General");

    companion object {
        fun fromApplicationInfo(info: ApplicationInfo): AppCategory {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                return when (info.category) {
                    ApplicationInfo.CATEGORY_GAME -> GAMES
                    ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> MEDIA
                    ApplicationInfo.CATEGORY_SOCIAL -> SOCIAL
                    ApplicationInfo.CATEGORY_NEWS -> NEWS
                    ApplicationInfo.CATEGORY_MAPS -> TOOLS
                    ApplicationInfo.CATEGORY_PRODUCTIVITY -> PRODUCTIVITY
                    else -> inferFromPackage(info.packageName)
                }
            }
            return inferFromPackage(info.packageName)
        }

        private fun inferFromPackage(pkg: String): AppCategory {
            val lower = pkg.lowercase()
            return when {
                lower.contains("game") -> GAMES
                lower.contains("message") || lower.contains("dialer") || lower.contains("chat") || lower.contains("phone") -> COMMUNICATION
                lower.contains("social") || lower.contains("twitter") || lower.contains("instagram") || lower.contains("reddit") -> SOCIAL
                lower.contains("calc") || lower.contains("clock") || lower.contains("util") || lower.contains("setting") -> TOOLS
                lower.contains("music") || lower.contains("video") || lower.contains("player") || lower.contains("camera") -> MEDIA
                lower.contains("doc") || lower.contains("office") || lower.contains("mail") || lower.contains("note") -> PRODUCTIVITY
                lower.contains("bank") || lower.contains("pay") || lower.contains("wallet") -> FINANCE
                lower.contains("term") || lower.contains("git") || lower.contains("code") || lower.contains("ide") -> DEVELOPMENT
                else -> UNCATEGORIZED
            }
        }
    }
}
