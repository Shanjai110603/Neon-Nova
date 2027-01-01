package org.nextgen.launcher.features.search

import android.content.Context
import android.graphics.drawable.Drawable

enum class SearchResultType(val label: String) {
    APPLICATION("Apps"),
    SHORTCUT("Shortcuts"),
    CALCULATION("Calculator"),
    SETTING("Settings"),
    FILE("Files"),
    CONTACT("Contacts"),
    COMMAND("Commands"),
    WEB("Web")
}

data class SearchResult(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val icon: Drawable? = null,
    val type: SearchResultType,
    val score: Float = 1.0f,
    val onClick: (Context) -> Unit
)
