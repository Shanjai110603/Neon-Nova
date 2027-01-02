package org.nextgen.launcher.features.gestures

/** What swiping up on one icon does. Saved as text with the icon. */
sealed class SwipeAction {
    data class Run(val action: GestureAction) : SwipeAction()
    data class OpenApp(val appId: String) : SwipeAction()

    fun encode(): String = when (this) {
        is Run -> "action:${action.name}"
        is OpenApp -> "app:$appId"
    }

    companion object {
        /** Returns null for text this version does not understand. */
        fun decode(text: String?): SwipeAction? = when {
            text == null -> null
            text.startsWith("action:") ->
                GestureAction.entries.firstOrNull { it.name == text.removePrefix("action:") }?.let(::Run)
            text.startsWith("app:") -> OpenApp(text.removePrefix("app:"))
            else -> null
        }
    }
}
