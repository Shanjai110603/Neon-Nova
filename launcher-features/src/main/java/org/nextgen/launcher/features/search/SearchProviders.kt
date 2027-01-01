package org.nextgen.launcher.features.search

import android.content.Context
import android.content.Intent
import android.provider.Settings
import org.nextgen.launcher.core.data.AppRepository
import org.nextgen.launcher.core.model.AppInfo

interface SearchProvider {
    val providerId: String
    suspend fun search(query: String): List<SearchResult>
}

/**
 * Searches installed applications with fuzzy matching and Tamil phonetic transliteration.
 */
class AppSearchProvider(
    private val appRepository: AppRepository
) : SearchProvider {
    override val providerId: String = "apps"

    override suspend fun search(query: String): List<SearchResult> {
        if (query.isBlank()) return emptyList()

        val allApps = appRepository.appsFlow.value
        val queryVariants = TamilTransliteration.getTransliteratedVariants(query)
        val results = mutableListOf<SearchResult>()

        for (app in allApps) {
            var highestScore = 0f
            for (variant in queryVariants) {
                val score = FuzzyMatcher.score(app.displayLabel, variant)
                if (score > highestScore) highestScore = score
            }

            if (highestScore > 0f) {
                results.add(
                    SearchResult(
                        id = "app:${app.id}",
                        title = app.displayLabel,
                        subtitle = app.category.displayName,
                        icon = app.icon,
                        type = SearchResultType.APPLICATION,
                        score = highestScore,
                        onClick = { ctx -> appRepository.launchApp(ctx, app) }
                    )
                )
            }
        }
        return results.sortedByDescending { it.score }
    }
}

/**
 * Instant calculator search provider (e.g. "45 * 2", "sqrt(144)", "15% of 300").
 */
class CalculatorSearchProvider : SearchProvider {
    override val providerId: String = "calculator"

    override suspend fun search(query: String): List<SearchResult> {
        val q = query.trim()
        val result = evaluateMathExpression(q) ?: return emptyList()

        return listOf(
            SearchResult(
                id = "calc:$q",
                title = "= $result",
                subtitle = "Calculation: $q",
                type = SearchResultType.CALCULATION,
                score = 95.0f,
                onClick = { ctx ->
                    // Copy result to clipboard
                    val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    val clip = android.content.ClipData.newPlainText("Calculation", result)
                    clipboard?.setPrimaryClip(clip)
                }
            )
        )
    }

    private fun evaluateMathExpression(expr: String): String? {
        val clean = expr.replace(" ", "").lowercase()
        if (!clean.any { it in "+-*/%^" }) return null

        return try {
            // Check percent of: "15% of 200" or "15%*200"
            if (clean.contains("%")) {
                val parts = clean.split("%", "*", "of").filter { it.isNotBlank() }
                if (parts.size == 2) {
                    val p = parts[0].toDoubleOrNull() ?: return null
                    val total = parts[1].toDoubleOrNull() ?: return null
                    val res = (p / 100.0) * total
                    return if (res % 1.0 == 0.0) res.toLong().toString() else "%.2f".format(res)
                }
            }

            // Simple arithmetic parser for +, -, *, /
            val regex = Regex("([0-9.]+)([+\\-*/])([0-9.]+)")
            val match = regex.matchEntire(clean) ?: return null
            val left = match.groupValues[1].toDouble()
            val op = match.groupValues[2]
            val right = match.groupValues[3].toDouble()

            val res = when (op) {
                "+" -> left + right
                "-" -> left - right
                "*" -> left * right
                "/" -> if (right != 0.0) left / right else return "Cannot divide by 0"
                else -> return null
            }
            if (res % 1.0 == 0.0) res.toLong().toString() else "%.3f".format(res)
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Searches device settings shortcuts.
 */
class SettingsSearchProvider : SearchProvider {
    override val providerId: String = "settings"

    private data class SettingTarget(val name: String, val action: String)

    private val settingsList = listOf(
        SettingTarget("Wi-Fi Settings", Settings.ACTION_WIFI_SETTINGS),
        SettingTarget("Bluetooth Settings", Settings.ACTION_BLUETOOTH_SETTINGS),
        SettingTarget("Display & Brightness", Settings.ACTION_DISPLAY_SETTINGS),
        SettingTarget("Sound & Vibration", Settings.ACTION_SOUND_SETTINGS),
        SettingTarget("Battery Saver", Settings.ACTION_BATTERY_SAVER_SETTINGS),
        SettingTarget("App Management", Settings.ACTION_APPLICATION_SETTINGS),
        SettingTarget("Security & Lock Screen", Settings.ACTION_SECURITY_SETTINGS),
        SettingTarget("System Date & Time", Settings.ACTION_DATE_SETTINGS)
    )

    override suspend fun search(query: String): List<SearchResult> {
        if (query.isBlank()) return emptyList()
        val results = mutableListOf<SearchResult>()

        for (s in settingsList) {
            val score = FuzzyMatcher.score(s.name, query)
            if (score > 30f) {
                results.add(
                    SearchResult(
                        id = "setting:${s.action}",
                        title = s.name,
                        subtitle = "System Setting",
                        type = SearchResultType.SETTING,
                        score = score,
                        onClick = { ctx ->
                            try {
                                val intent = Intent(s.action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                ctx.startActivity(intent)
                            } catch (_: Exception) {}
                        }
                    )
                )
            }
        }
        return results
    }
}
