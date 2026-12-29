package eu.kanade.presentation.category

/**
 * Returns true when [trimmedName] is already used by another category.
 * The category being renamed is skipped through [originalName].
 */
fun isCategoryNameTaken(
    trimmedName: String,
    existingNames: List<String>,
    originalName: String? = null,
): Boolean {
    return existingNames.any { it.trim() == trimmedName && it.trim() != originalName?.trim() }
}

/**
 * Returns the trimmed name to save for a category, or null when the name is blank, unchanged
 * or already used by another category.
 */
fun newCategoryName(
    input: String,
    existingNames: List<String>,
    originalName: String? = null,
): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    if (originalName != null && trimmed == originalName.trim()) return null
    if (isCategoryNameTaken(trimmed, existingNames, originalName)) return null
    return trimmed
}
