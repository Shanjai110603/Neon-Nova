# NextGen Android OS Launcher - Developer APIs & Extension Specification

> **Status:** This is a design proposal. The launcher cannot load plugins yet, and the interfaces below may differ from the code.

## 1. Overview

NextGen Launcher provides an extensible plugin and developer API layer enabling third-party developers, enterprise integrators, and system architects to extend the launcher's search engine, command registry, theme tokens, and contextual profiles.

---

## 2. Plugin Architecture & Manifest Specification

Plugins are packaged as standard Android applications or standalone content bundles exposing the `org.nextgen.launcher.PLUGIN` intent filter and declaring a metadata manifest file named `launcher-plugin.json` in their assets directory.

### 2.1. `launcher-plugin.json` Schema

```json
{
  "id": "com.example.weather_search_plugin",
  "name": "Live Weather Search Extension",
  "version": "1.0.0",
  "description": "Provides instant weather forecast cards in Universal Search and Command Palette",
  "author": "Example Systems Inc.",
  "requestedPermissions": [
    "QUERY_SEARCH",
    "EXECUTE_COMMANDS"
  ],
  "entryPoints": {
    "searchProvider": "com.example.weather.WeatherSearchService",
    "commandProvider": "com.example.weather.WeatherCommandReceiver"
  }
}
```

### 2.2. Plugin Sandbox Capabilities

The launcher enforces strict permission gating on all external extensions:

| Permission Flag | Scope | Risk |
| :--- | :--- | :--- |
| `READ_WORKSPACE` | Allows inspection of workspace layout and page items. | Low |
| `QUERY_SEARCH` | Allows contributing real-time result cards to Universal Search. | Low |
| `EXECUTE_COMMANDS` | Allows registering custom NLP commands in the Command Palette. | Medium |
| `MODIFY_THEME` | Allows injecting dynamic theme tokens and color palettes. | Medium |
| `INSPECT_APPDRAWER`| Allows reading the list of installed application categories. | High (User Prompt) |

---

## 3. Search Provider Extension API

External search providers implement the `ISearchProvider` contract to contribute asynchronous results into the Universal Search Engine.

### 3.1. Kotlin Search Provider Interface

```kotlin
interface ISearchProvider {
    val id: String
    val displayName: String
    val priority: Int

    /**
     * Executes asynchronous search query and returns ranked results.
     */
    suspend fun search(query: String): List<SearchResult>
}
```

### 3.2. Result Payload Model

```kotlin
data class SearchResult(
    val id: String,
    val title: String,
    val subtitle: String?,
    val category: SearchCategory, // APPS, SHORTCUTS, SETTINGS, CALCULATOR, WEB, CUSTOM
    val score: Float,             // 0.0f - 100.0f
    val icon: Drawable? = null,
    val action: () -> Unit
)
```

---

## 4. Command Registry Extension API

Developers can register custom action triggers into the Universal Command Palette.

### 4.1. Registering a Custom Command

```kotlin
val stockQuoteCommand = LauncherCommand(
    id = "cmd_stock_quote",
    name = "Get Stock Quote",
    description = "Displays live market prices for a given ticker symbol",
    keywords = listOf("stock", "quote", "ticker", "market price"),
    riskLevel = RiskLevel.SAFE,
    execute = { context, parameters ->
        val ticker = parameters["target"] ?: "GOOGL"
        // Execute lookup logic
        CommandExecutionResult.Success("Fetched latest quote for $ticker")
    }
)

// Register with CommandRegistry
commandRegistry.register(stockQuoteCommand)
```

---

## 5. Custom Theme Token Specification

Custom theme packs can be distributed as JSON files or exported/imported directly through settings.

### 5.1. Theme Tokens Schema

```json
{
  "id": "emerald_twilight",
  "name": "Emerald Twilight",
  "mode": "DARK",
  "background": "#FF0A110E",
  "surface": "#FF111C18",
  "surfaceVariant": "#FF192923",
  "primary": "#FF00E676",
  "accent": "#FF1DE9B6",
  "isAmoled": false
}
```

Importing theme configurations:
```kotlin
val json = JSONObject(themeJsonString)
val tokens = ThemeTokens.fromJson(json)
themeEngine.applyPreset(tokens)
```
