// FOX --> ported from komikku-app/anikku, mass migration. Adapted for anime.
package mihon.domain.migration.model

/**
 * Data that an anime can carry from the old source to the new source.
 *
 * The int value of each entry is one bit, so a set of flags fits in one preference.
 * Do not change an existing bit: saved preferences use them.
 */
enum class MigrationFlag(val flag: Int) {
    EPISODES(0b000001),
    CATEGORY(0b000010),
    TRACK(0b000100),
    CUSTOM_COVER(0b001000),
    REMOVE_DOWNLOAD(0b010000),
    EXTRA(0b100000),
    CUSTOM_BACKGROUND(0b1000000),
    ;

    companion object {
        fun fromBit(bit: Int): Set<MigrationFlag> {
            return buildSet {
                entries.forEach { entry ->
                    if (bit and entry.flag != 0) add(entry)
                }
            }
        }

        fun toBit(flags: Set<MigrationFlag>): Int {
            return flags.map { it.flag }
                .reduceOrNull { acc, mask -> acc or mask }
                ?: 0
        }

        fun all(): Int = toBit(entries.toSet())
    }
}
// FOX <--
