// FOX --> result of migrating one entry, so the dialog can show the reason of a failure
package mihon.domain.migration.model

/**
 * Result of migrating one entry. On [Failure] the old entry stays untouched.
 */
sealed interface MigrationOutcome {
    data object Success : MigrationOutcome

    data class Failure(
        val reason: FailureReason,
        val cause: Throwable? = null,
    ) : MigrationOutcome

    enum class FailureReason {
        /** The source of the target entry is not installed or not available. */
        SOURCE_NOT_INSTALLED,

        /** The new source failed to load the chapters or episodes. */
        SOURCE_FETCH_FAILED,

        /** The migrated data could not be written. */
        WRITE_FAILED,
    }
}
// FOX <--
