package dev.nocturne.library.update

import dev.nocturne.library.online.Json

private const val REPOSITORY = "OneManWill-ie/nocturne"

/** Where GitHub says what the newest release is. */
const val LATEST_RELEASE = "https://api.github.com/repos/$REPOSITORY/releases/latest"

/** What every file of a release of ours starts with; nothing from elsewhere is installed. */
private const val DOWNLOADS = "https://github.com/$REPOSITORY/releases/download/"

/** A published release with an installable file. */
data class Release(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    /** The file's SHA-256 in hexadecimal, where GitHub lists one. */
    val sha256: String?,
)

/** The release GitHub's answer describes, or null if there is none to install. */
fun parseRelease(text: String): Release? {
    val json = Json.parse(text)
    val unfinished = json["draft"].flag == true || json["prerelease"].flag == true
    val version = json["tag_name"].string?.removePrefix("v")?.takeIf { it.isNotBlank() && !unfinished }
    val apk = json["assets"].list.firstOrNull(::isOurApp)
    val size = apk?.get("size")?.number
    return if (version == null || apk == null || size == null) {
        null
    } else {
        Release(
            version = version,
            notes = plainNotes(json["body"].string.orEmpty()),
            apkUrl = apk["browser_download_url"].string.orEmpty(),
            apkSize = size,
            sha256 = apk["digest"].string?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
        )
    }
}

private fun isOurApp(asset: Json): Boolean {
    val url = asset["browser_download_url"].string.orEmpty()
    return url.startsWith(DOWNLOADS) && url.endsWith(".apk")
}

/** Release notes are written in Markdown; this leaves the words and the bullets. */
fun plainNotes(markdown: String): String =
    markdown.replace("\r", "")
        .replace("**", "")
        .replace("`", "")
        .replace(Regex("(?m)^#+\\s*"), "")
        .replace(Regex("(?m)^(\\s*)[-*] "), "$1• ")
        .trim()

/** Whether [version], as 1.2.3, is later than [than]. */
fun isNewer(
    version: String,
    than: String,
): Boolean {
    val theirs = numbers(version)
    val ours = numbers(than)
    for (at in 0 until maxOf(theirs.size, ours.size)) {
        val apart = theirs.getOrElse(at) { 0 }.compareTo(ours.getOrElse(at) { 0 })
        if (apart != 0) return apart > 0
    }
    return false
}

private fun numbers(version: String) = version.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
