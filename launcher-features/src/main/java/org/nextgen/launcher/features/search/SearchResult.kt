package org.nextgen.launcher.features.search

import android.content.Context
import org.nextgen.launcher.core.model.AppInfo

enum class SearchResultType(val label: String) {
    APPLICATION("Apps"),
    CALCULATION("Calculator"),
    SETTING("Settings")
}

data class SearchResult(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val app: AppInfo? = null,
    val type: SearchResultType,
    val score: Float = 1.0f,
    val onClick: (Context) -> Unit
)
