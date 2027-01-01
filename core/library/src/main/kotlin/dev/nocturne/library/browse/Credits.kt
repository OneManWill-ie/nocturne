package dev.nocturne.library.browse

/** How what [BandLibrary.ofBands] says begins. */
internal const val OF_BAND = "(of "

/** A name on a song: whether the album is theirs, and what is to be said of them, if anything. */
data class Credit(
    val name: String,
    val own: Boolean,
    val said: String? = null,
)

/**
 * The names to show for [credits], ';'-joined, each followed by what is said of
 * them. Featured people of the same band are named together, as "A and B (both
 * of Band)"; the album's own artists then lead and everyone else follows, so that
 * it is plain who the bracket takes in.
 */
fun creditNames(credits: List<Credit>): String {
    val shared = credits.filter { it.said != null }.groupBy { it.said }.filterValues { it.size > 1 }
    if (shared.isEmpty()) return credits.joinToString(";") { it.alone() }
    val together = shared.map { (said, them) -> together(them.map { it.name }, said!!) }
    val (own, others) = credits.filterNot { it.said in shared }.partition { it.own }
    return (own.map { it.alone() } + together + others.map { it.alone() }).joinToString(";")
}

private fun Credit.alone(): String = if (said == null) name else "$name $said"

private fun together(
    names: List<String>,
    said: String,
): String {
    val listed = names.dropLast(1).joinToString(", ") + " and " + names.last()
    val howMany = if (names.size == 2) "both" else "all"
    return "$listed ${said.replaceFirst(OF_BAND, "($howMany of ")}"
}
