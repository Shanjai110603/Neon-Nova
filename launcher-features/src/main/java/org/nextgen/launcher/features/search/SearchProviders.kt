package org.nextgen.launcher.features.search

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.features.R
import org.nextgen.launcher.features.settings.SettingsCategory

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
                onClick = { ctx -> if (answer != null) copy(ctx, answer) }
            )
        )
    }
}

private fun copy(context: Context, text: String) =
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Result", text))

/** "10 km to miles". Tapping copies the answer. */
class UnitSearchProvider : SearchProvider {
    override val providerId: String = "units"

    override suspend fun search(query: String): List<SearchResult> {
        val answer = UnitConverter.convert(query) ?: return emptyList()
        return listOf(
            SearchResult(
                id = "unit:$query", title = "= $answer", subtitle = "Tap to copy",
                type = SearchResultType.CALCULATION, score = 105f, onClick = { ctx -> copy(ctx, answer) }
            )
        )
    }
}

/** Sections of this launcher's own settings. */
class LauncherSettingsSearchProvider(private val onOpen: (Context, SettingsCategory) -> Unit) : SearchProvider {
    override val providerId: String = "launcher_settings"

    override suspend fun search(query: String): List<SearchResult> = SettingsCategory.entries.mapNotNull { section ->
        val score = FuzzyMatcher.score(section.title, query)
        if (score <= 30f) return@mapNotNull null
        SearchResult(
            id = "launcher:${section.name}", title = section.title, subtitle = "Launcher settings",
            type = SearchResultType.SETTING, score = score, icon = section.icon, onClick = { ctx -> onOpen(ctx, section) }
        )
    }
}

data class AppShortcut(val id: String, val label: String, val app: AppInfo)

/** Actions inside apps, such as "New tab". The list is kept for a while, because reading it is slow. */
class ShortcutSearchProvider(
    private val load: () -> List<AppShortcut>,
    private val isVisible: (AppInfo) -> Boolean,
    private val onLaunch: (AppShortcut) -> Unit,
    private val now: () -> Long = System::currentTimeMillis
) : SearchProvider {
    override val providerId: String = "shortcuts"

    @Volatile private var cached: List<AppShortcut> = emptyList()
    @Volatile private var loadedAt: Long? = null

    override suspend fun search(query: String): List<SearchResult> {
        if (query.trim().length < 2) return emptyList()
        if (loadedAt.let { it == null || now() - it > KEEP_MS }) {
            cached = load()
            loadedAt = now()
        }
        return cached.mapNotNull { shortcut ->
            // Checked every time: an app may have been hidden since the list was read.
            if (!isVisible(shortcut.app)) return@mapNotNull null
            val score = FuzzyMatcher.score(shortcut.label, query)
            if (score <= 40f) return@mapNotNull null
            SearchResult(
                id = "shortcut:${shortcut.app.id}/${shortcut.id}", title = shortcut.label, subtitle = shortcut.app.displayLabel,
                app = shortcut.app, type = SearchResultType.SHORTCUT,
                score = score - 10f, // the app itself comes first
                onClick = { onLaunch(shortcut) }
            )
        }.sortedByDescending { it.score }.take(5)
    }

    private companion object {
        const val KEEP_MS = 60_000L
    }
}

/** Always last. The text leaves the phone only when one of these is tapped. */
class WebSearchProvider : SearchProvider {
    override val providerId: String = "web"

    override suspend fun search(query: String): List<SearchResult> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        return listOf(
            SearchResult(
                id = "web", title = "Search the web", subtitle = q, type = SearchResultType.WEB,
                score = -1f, icon = R.drawable.glyph_globe,
                onClick = { ctx ->
                    if (!open(ctx, Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q))) {
                        open(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))))
                    }
                }
            ),
            SearchResult(
                id = "store", title = "Find in the app store", subtitle = q, type = SearchResultType.WEB,
                score = -2f, icon = R.drawable.glyph_store,
                onClick = { ctx -> open(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("market://search?c=apps&q=" + Uri.encode(q)))) }
            )
        )
    }

    private fun open(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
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
        SettingTarget("System Date & Time", Settings.ACTION_DATE_SETTINGS),
        SettingTarget("Location", Settings.ACTION_LOCATION_SOURCE_SETTINGS),
        SettingTarget("Storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        SettingTarget("Language", Settings.ACTION_LOCALE_SETTINGS),
        SettingTarget("Keyboard", Settings.ACTION_INPUT_METHOD_SETTINGS),
        SettingTarget("Accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS),
        SettingTarget("Airplane Mode", Settings.ACTION_AIRPLANE_MODE_SETTINGS),
        SettingTarget("NFC", Settings.ACTION_NFC_SETTINGS),
        SettingTarget("VPN", Settings.ACTION_VPN_SETTINGS),
        SettingTarget("Accounts & Sync", Settings.ACTION_SYNC_SETTINGS),
        SettingTarget("Developer Options", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
        SettingTarget("About Phone", Settings.ACTION_DEVICE_INFO_SETTINGS)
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
