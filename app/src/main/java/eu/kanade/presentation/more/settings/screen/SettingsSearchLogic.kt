package eu.kanade.presentation.more.settings.screen

/** True when the setting title or subtitle contains the search text, ignoring case. */
internal fun settingMatchesQuery(title: String, subtitle: String?, searchKey: String): Boolean {
    return title.contains(searchKey, ignoreCase = true) ||
        (subtitle?.contains(searchKey, ignoreCase = true) ?: false)
}

/** Builds the breadcrumb text and follows the reading direction. */
internal fun getLocalizedBreadcrumb(nodes: List<String>, isLtr: Boolean): String {
    return if (isLtr) {
        // This locale reads left to right.
        nodes.joinToString(" > ")
    } else {
        // This locale reads right to left.
        nodes.reversed().joinToString(" < ")
    }
}
