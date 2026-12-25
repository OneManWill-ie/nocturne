package dev.nocturne.library.tags

/**
 * ID3v1's numbered genres, with Winamp's additions. ID3v2 text and MP4's
 * `gnre` atom still use the numbers.
 */
internal object Genres {
    private val NAMES =
        (
            "Blues|Classic Rock|Country|Dance|Disco|Funk|Grunge|Hip-Hop|Jazz|Metal|New Age|Oldies|Other|Pop|R&B|" +
                "Rap|Reggae|Rock|Techno|Industrial|Alternative|Ska|Death Metal|Pranks|Soundtrack|Euro-Techno|" +
                "Ambient|Trip-Hop|Vocal|Jazz+Funk|Fusion|Trance|Classical|Instrumental|Acid|House|Game|" +
                "Sound Clip|Gospel|Noise|AlternRock|Bass|Soul|Punk|Space|Meditative|Instrumental Pop|" +
                "Instrumental Rock|Ethnic|Gothic|Darkwave|Techno-Industrial|Electronic|Pop-Folk|Eurodance|" +
                "Dream|Southern Rock|Comedy|Cult|Gangsta|Top 40|Christian Rap|Pop/Funk|Jungle|Native American|" +
                "Cabaret|New Wave|Psychadelic|Rave|Showtunes|Trailer|Lo-Fi|Tribal|Acid Punk|Acid Jazz|Polka|" +
                "Retro|Musical|Rock & Roll|Hard Rock|Folk|Folk-Rock|National Folk|Swing|Fast Fusion|Bebob|" +
                "Latin|Revival|Celtic|Bluegrass|Avantgarde|Gothic Rock|Progressive Rock|Psychedelic Rock|" +
                "Symphonic Rock|Slow Rock|Big Band|Chorus|Easy Listening|Acoustic|Humour|Speech|Chanson|Opera|" +
                "Chamber Music|Sonata|Symphony|Booty Bass|Primus|Porn Groove|Satire|Slow Jam|Club|Tango|Samba|" +
                "Folklore|Ballad|Power Ballad|Rhythmic Soul|Freestyle|Duet|Punk Rock|Drum Solo|A capella|" +
                "Euro-House|Dance Hall"
        ).split('|')

    // "(17)", "17", or "(17)Rock" with the name spelled out after.
    private val NUMBERED = Regex("""^\((\d{1,3})\)(.*)$|^(\d{1,3})$""")

    fun byNumber(number: Int): String? = NAMES.getOrNull(number)

    /** [text] with a genre number swapped for its name; anything else as it is. */
    fun named(text: String): String {
        val match = NUMBERED.find(text) ?: return text
        val (bracketed, rest, bare) = match.destructured
        return rest.ifBlank { byNumber(bracketed.ifEmpty { bare }.toInt()) ?: text }
    }
}
