package dev.nocturne.library.tags

/** One change to a file's tags. */
internal sealed interface TagEdit {
    /** The rating in stars, 0 taking it away. */
    class Rate(val stars: Int) : TagEdit

    /** A tag the file doesn't have, under its Vorbis [name]. */
    class Add(val name: String, val value: String) : TagEdit

    /** Lyrics under [name], in place of any there; null takes the tag away. */
    class Lyrics(val name: String, val text: String?) : TagEdit
}
