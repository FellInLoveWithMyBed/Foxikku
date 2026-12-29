package mihon.domain.extensionrepo.service

/**
 * Validates decoded extension store details before they are saved or shown.
 *
 * Protobuf decoding of garbage, HTML or an unsupported store index can succeed with default
 * values (blank name and blank signing key). Such a store must be rejected.
 */
object ExtensionRepoValidation {
    fun isValidStoreDetails(name: String, signingKey: String): Boolean =
        name.isNotBlank() && signingKey.isNotBlank()
}
