package org.nextgen.launcher.features.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import org.nextgen.launcher.core.model.AppInfo

interface SearchProvider {
    val providerId: String
    suspend fun search(query: String): List<SearchResult>
}

/**
 * Searches visible apps with fuzzy matching. Tamil and Latin spellings match each other in both directions.
 */
class AppSearchProvider(
    private val visibleApps: () -> List<AppInfo>,
    private val onLaunch: (Context, AppInfo) -> Unit
) : SearchProvider {
    override val providerId: String = "apps"

    override suspend fun search(query: String): List<SearchResult> {
        if (query.isBlank()) return emptyList()
        val queryVariants = TamilTransliteration.getTransliteratedVariants(query)

        return visibleApps().mapNotNull { app ->
            val labels = if (TamilTransliteration.containsTamil(app.displayLabel)) {
                TamilTransliteration.getTransliteratedVariants(app.displayLabel)
            } else {
                listOf(app.displayLabel)
            }
            val score = labels.maxOf { label -> queryVariants.maxOf { FuzzyMatcher.score(label, it) } }
            if (score <= 0f) return@mapNotNull null
            SearchResult(
                id = "app:${app.id}",
                title = app.displayLabel,
                subtitle = app.category.displayName,
                app = app,
                type = SearchResultType.APPLICATION,
                // Frequently used apps win ties without outranking a better text match.
                score = score + minOf(app.launchCount, 50) / 50f,
                onClick = { ctx -> onLaunch(ctx, app) }
            )
        }
    }
}

/**
 * Instant calculator results (e.g. "45 * 2", "sqrt(144)", "15% of 300"). Tapping copies the answer.
 */
class CalculatorSearchProvider : SearchProvider {
    override val providerId: String = "calculator"

    override suspend fun search(query: String): List<SearchResult> {
        val q = query.trim()
        val (title, answer) = when (val result = Calculator.evaluate(q)) {
            null -> return emptyList()
            is Calculator.Result.Value -> "= ${result.text}" to result.text
            Calculator.Result.DivisionByZero -> "Cannot divide by zero" to null
        }
        return listOf(
            SearchResult(
                id = "calc:$q",
                title = title,
                subtitle = if (answer != null) "Tap to copy" else q,
                type = SearchResultType.CALCULATION,
                score = 105f,
                onClick = { ctx ->
                    if (answer != null) {
                        ctx.getSystemService(ClipboardManager::class.java)
                            .setPrimaryClip(ClipData.newPlainText("Calculation", answer))
                    }
                }
            )
        )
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
