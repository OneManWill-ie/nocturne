package dev.nocturne.library.online

/** What looking for a logo online came to. */
sealed interface FoundLogo {
    /** The picture's [bytes] and the file [type] they are. */
    class Image(val bytes: ByteArray, val type: String) : FoundLogo

    /** There is none to be had, or the band can't be told from its namesakes. */
    data object None : FoundLogo

    /** A site couldn't be asked; worth trying again. */
    data object Unreachable : FoundLogo
}

/**
 * Finds a band's logo: MusicBrainz says which band it is, then fanart.tv if the
 * user has a key for it, then the picture Wikidata points at on Wikimedia
 * Commons, then TheAudioDB with a key of theirs.
 */
class LogoLookup(private val web: Web) {
    fun find(
        artist: String,
        knownId: String?,
        albums: List<String>,
        audioDbKey: String,
        fanartKey: String = "",
    ): FoundLogo {
        var reached = true
        val ask = Web { url -> web.get(url)?.takeUnless(::isComplaint).also { if (it == null) reached = false } }
        val id = knownId ?: identify(ask, artist, albums)
        // fanart.tv has far the most, so it is asked first where there is a key for it.
        val image = id?.let { fanart(ask, it, fanartKey) ?: wikimedia(ask, it) ?: audioDb(ask, it, audioDbKey) }
        return image ?: if (reached) FoundLogo.None else FoundLogo.Unreachable
    }

    private fun fanart(
        web: Web,
        id: String,
        key: String,
    ): FoundLogo.Image? = fanartOffers(web, id, icons = false, key = key).firstOrNull()?.let { picture(web, it.full) }

    /** MusicBrainz's id for [artist], settled by an album of theirs so a namesake isn't taken for them. */
    internal fun identify(
        web: Web,
        artist: String,
        albums: List<String>,
    ): String? =
        albums.asSequence().take(ALBUMS_TRIED).firstNotNullOfOrNull { album ->
            val query = "releasegroup:${quoted(album)} AND artist:${quoted(artist)}"
            val groups = json(web, "$MUSICBRAINZ?query=${encoded(query)}&limit=$HITS&fmt=json")["release-groups"]
            groups.list
                .filter { (it["score"].number ?: 0) >= SURE && plain(it["title"].string.orEmpty()) == plain(album) }
                .flatMap { it["artist-credit"].list }
                .firstOrNull { plain(it["name"].string.orEmpty()) == plain(artist) }
                ?.get("artist")?.get("id")?.string
        }

    private fun wikimedia(
        web: Web,
        id: String,
    ): FoundLogo.Image? {
        val search = "$WIKIDATA&action=query&list=search&srsearch=${encoded("haswbstatement:P434=$id")}"
        val item = json(web, search)["query"]["search"].list.firstOrNull()?.get("title")?.string
        val file =
            item?.let { json(web, "$WIKIDATA&action=wbgetclaims&property=P154&entity=${encoded(it)}") }
                ?.get("claims")?.get("P154")?.list?.firstOrNull()?.get("mainsnak")?.get("datavalue")?.get("value")
                ?.string
        // Asking for a width turns a drawing (SVG) into a picture.
        return file?.let { picture(web, "$COMMONS${encoded(it.replace(' ', '_'))}?width=$WIDTH") }
    }

    private fun audioDb(
        web: Web,
        id: String,
        key: String,
    ): FoundLogo.Image? {
        if (key.isBlank()) return null
        val url = "https://www.theaudiodb.com/api/v1/json/${encoded(key.trim())}/artist-mb.php?i=${encoded(id)}"
        val logo = json(web, url)["artists"].list.firstOrNull()?.get("strArtistLogo")?.string
        return logo?.takeIf { it.startsWith("https://") }?.let { picture(web, it) }
    }

    private fun json(
        web: Web,
        url: String,
    ): Json = Json.parse(web.get(url)?.decodeToString().orEmpty())

    private fun picture(
        web: Web,
        url: String,
    ): FoundLogo.Image? = web.get(url)?.let { bytes -> imageType(bytes)?.let { FoundLogo.Image(bytes, it) } }

    private companion object {
        const val MUSICBRAINZ = "https://musicbrainz.org/ws/2/release-group"
        const val WIKIDATA = "https://www.wikidata.org/w/api.php?format=json"
        const val COMMONS = "https://commons.wikimedia.org/wiki/Special:FilePath/"
        const val ALBUMS_TRIED = 3
        const val HITS = 5
        const val SURE = 90
        const val WIDTH = 800
    }
}

/** A busy or unhappy site can answer politely with an error where results should be. */
private fun isComplaint(body: ByteArray): Boolean =
    body.firstOrNull() == '{'.code.toByte() && Json.parse(body.decodeToString())["error"].exists

/** png, jpg or webp by how the file starts; null for anything else. */
fun imageType(bytes: ByteArray): String? {
    val start = bytes.take(SIGNATURE).joinToString("") { "%02x".format(it) }
    return when {
        start.startsWith("89504e47") -> "png"
        start.startsWith("ffd8ff") -> "jpg"
        // RIFF....WEBP
        start.startsWith("52494646") && start.endsWith("57454250") -> "webp"
        else -> null
    }
}

private const val SIGNATURE = 12

/** The artist's MusicBrainz id as a song's [tags] give it, matched to the name beside it. */
fun taggedArtistId(
    artist: String,
    tags: Map<String, List<String>>,
): String? =
    listOf("ARTIST" to "MUSICBRAINZ_ARTISTID", "ALBUMARTIST" to "MUSICBRAINZ_ALBUMARTISTID")
        .firstNotNullOfOrNull { (names, ids) ->
            val named = tags[names].orEmpty()
            val listed = tags[ids].orEmpty()
            val at = named.indexOfFirst { plain(it) == plain(artist) }
            // Only when names and ids pair off; otherwise which is whose is a guess.
            listed.getOrNull(at)?.takeIf { listed.size == named.size }
        }

/** MusicBrainz's id for [artist] where one of their [albums] settles which band it is. */
fun bandByAlbum(
    web: Web,
    artist: String,
    albums: List<String>,
): String? = LogoLookup(web).identify(web, artist, albums)
