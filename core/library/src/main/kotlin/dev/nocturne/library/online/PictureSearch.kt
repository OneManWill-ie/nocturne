package dev.nocturne.library.online

/** Where pictures of bands can be searched for. */
enum class PictureSource(val label: String) {
    FanartTv("fanart.tv"),
    AudioDb("TheAudioDB"),
    Commons("Wikimedia Commons"),
}

/** A band MusicBrainz knows by the name searched for; [note] tells it from its namesakes. */
class Band(val id: String, val name: String, val note: String)

/** One picture on offer: [preview] to show, [full] to keep. */
class Offer(val source: PictureSource, val preview: String, val full: String, val note: String = "")

/** What the sites had, and those among them that couldn't be asked. */
class Offers(val found: List<Offer>, val failed: List<PictureSource>)

/** The user's own keys; a site that needs one is left out without it. */
class SearchKeys(val fanartTv: String = "", val audioDb: String = "")

/** The bands called something like [name], likeliest first; null if MusicBrainz couldn't be asked. */
fun bandsNamed(
    web: Web,
    name: String,
): List<Band>? {
    val url = "https://musicbrainz.org/ws/2/artist?query=${encoded("artist:${quoted(name)}")}&limit=8&fmt=json"
    val artists = web.get(url)?.let { Json.parse(it.decodeToString())["artists"] }
    return artists?.takeIf { it.exists }?.list?.mapNotNull { artist ->
        val id = artist["id"].string
        val note = listOf("disambiguation", "type", "country").mapNotNull { artist[it].string }
        id?.let { Band(it, artist["name"].string.orEmpty(), note.filter(String::isNotBlank).joinToString(" · ")) }
    }
}

/** The one of [bands] that must be meant: the only one going by exactly [name]. */
fun onlyBand(
    bands: List<Band>,
    name: String,
): Band? = bands.filter { plain(it.name) == plain(name) }.singleOrNull()

/** Asks each site for its logos, or for pictures to make icons of. */
class PictureSearch(private val web: Web) {
    fun offers(
        id: String,
        icons: Boolean,
        keys: SearchKeys,
        sources: Set<PictureSource>,
    ): Offers {
        val failed = mutableListOf<PictureSource>()
        val found =
            PictureSource.entries.filter { it in sources }.flatMap { source ->
                var reached = true
                val ask = Web { url -> web.get(url).also { if (it == null) reached = false } }
                val offers =
                    when (source) {
                        PictureSource.FanartTv -> fanartOffers(ask, id, icons, keys.fanartTv)
                        PictureSource.AudioDb -> audioDbOffers(ask, id, icons, keys.audioDb)
                        PictureSource.Commons -> commonsOffers(ask, id, icons)
                    }
                if (!reached) failed.add(source)
                offers
            }
        return Offers(found, failed)
    }
}

/** fanart.tv's pictures for a band, the best liked first; none without a [key]. */
fun fanartOffers(
    web: Web,
    id: String,
    icons: Boolean,
    key: String,
): List<Offer> {
    if (key.isBlank()) return emptyList()
    val url = "https://webservice.fanart.tv/v3/music/${encoded(id)}?api_key=${encoded(key.trim())}"
    val answer = asJson(web, url)
    val kinds = if (icons) listOf("artistthumb") else listOf("hdmusiclogo", "musiclogo")
    return kinds.flatMap { kind ->
        answer[kind].list
            .sortedByDescending { it["likes"].string?.toIntOrNull() ?: 0 }
            .mapNotNull { it["url"].string?.takeIf(::isSecure) }
            .map { Offer(PictureSource.FanartTv, it.replaceFirst("/fanart/", "/preview/"), it) }
    }
}

private fun audioDbOffers(
    web: Web,
    id: String,
    icons: Boolean,
    key: String,
): List<Offer> {
    if (key.isBlank()) return emptyList()
    val url = "https://www.theaudiodb.com/api/v1/json/${encoded(key.trim())}/artist-mb.php?i=${encoded(id)}"
    val artist = asJson(web, url)["artists"].list.firstOrNull()
    val picture = artist?.get(if (icons) "strArtistThumb" else "strArtistLogo")?.string?.takeIf(::isSecure)
    return listOfNotNull(picture?.let { Offer(PictureSource.AudioDb, it, it) })
}

/** The logos, or photos, Wikidata has for the band, each under its own licence. */
private fun commonsOffers(
    web: Web,
    id: String,
    icons: Boolean,
): List<Offer> {
    val search = "$WIKIDATA&action=query&list=search&srsearch=${encoded("haswbstatement:P434=$id")}"
    val item = asJson(web, search)["query"]["search"].list.firstOrNull()?.get("title")?.string ?: return emptyList()
    // A logo, or a photo of them.
    val property = if (icons) "P18" else "P154"
    val claims = asJson(web, "$WIKIDATA&action=wbgetclaims&property=$property&entity=${encoded(item)}")
    return claims["claims"][property].list
        .mapNotNull { it["mainsnak"]["datavalue"]["value"].string }
        .take(COMMONS_MOST)
        .map { name ->
            val file = "https://commons.wikimedia.org/wiki/Special:FilePath/${encoded(name.replace(' ', '_'))}"
            val small = "$file?width=$PREVIEW_WIDTH"
            Offer(PictureSource.Commons, small, "$file?width=$FULL_WIDTH", licence(web, name))
        }
}

private fun licence(
    web: Web,
    name: String,
): String {
    val url =
        "https://commons.wikimedia.org/w/api.php?format=json&action=query&prop=imageinfo" +
            "&iiprop=extmetadata&titles=${encoded("File:$name")}"
    val pages = asJson(web, url)["query"]["pages"]
    val page = pages.names.firstOrNull()?.let { pages[it] }
    return page?.get("imageinfo")?.list?.firstOrNull()?.get("extmetadata")?.get("LicenseShortName")
        ?.get("value")?.string.orEmpty()
}

private fun asJson(
    web: Web,
    url: String,
): Json = Json.parse(web.get(url)?.decodeToString().orEmpty())

private fun isSecure(url: String): Boolean = url.startsWith("https://")

private const val WIKIDATA = "https://www.wikidata.org/w/api.php?format=json"
private const val PREVIEW_WIDTH = 320
private const val FULL_WIDTH = 800
private const val COMMONS_MOST = 4
