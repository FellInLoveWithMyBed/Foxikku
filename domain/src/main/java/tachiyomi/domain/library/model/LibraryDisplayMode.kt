package tachiyomi.domain.library.model

sealed interface LibraryDisplayMode {

    data object CompactGrid : LibraryDisplayMode
    data object ComfortableGrid : LibraryDisplayMode
    data object List : LibraryDisplayMode
    data object CoverOnlyGrid : LibraryDisplayMode

    // FOX --> panorama cover, ported from Komikku/Anikku
    data object ComfortableGridPanorama : LibraryDisplayMode
    // FOX <--

    object Serializer {
        fun deserialize(serialized: String): LibraryDisplayMode {
            return Companion.deserialize(serialized)
        }

        fun serialize(value: LibraryDisplayMode): String {
            return value.serialize()
        }
    }

    companion object {
        val values by lazy { setOf(CompactGrid, ComfortableGrid, List, CoverOnlyGrid, ComfortableGridPanorama) }
        val default = CompactGrid

        fun deserialize(serialized: String): LibraryDisplayMode {
            return when (serialized) {
                "COMFORTABLE_GRID" -> ComfortableGrid

                "COMPACT_GRID" -> CompactGrid

                "COVER_ONLY_GRID" -> CoverOnlyGrid

                "LIST" -> List

                // FOX --> panorama cover, ported from Komikku/Anikku
                "COMFORTABLE_GRID_PANORAMA" -> ComfortableGridPanorama

                // FOX <--
                else -> default
            }
        }
    }

    fun serialize(): String {
        return when (this) {
            ComfortableGrid -> "COMFORTABLE_GRID"

            CompactGrid -> "COMPACT_GRID"

            CoverOnlyGrid -> "COVER_ONLY_GRID"

            List -> "LIST"

            // FOX --> panorama cover, ported from Komikku/Anikku
            ComfortableGridPanorama -> "COMFORTABLE_GRID_PANORAMA"
            // FOX <--
        }
    }
}
