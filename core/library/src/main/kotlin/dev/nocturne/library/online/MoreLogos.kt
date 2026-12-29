package dev.nocturne.library.online

import java.io.File

/** What an artist's further logos are called, {n} counting from 2. */
const val MORE_LOGOS = "logo{n}"
private const val NUMBER = "{n}"

/** [pattern] if it can tell one further logo from another, else the usual one. */
private fun usable(pattern: String): String = pattern.trim().takeIf { NUMBER in it } ?: MORE_LOGOS

/**
 * An artist's logos past the first: those called by [pattern] beside their logo,
 * and `Artist.2`, `Artist.3` in [LOGO_FOLDER]. In number order, one to a number,
 * so lossless and lossy copies of a folder don't show twice.
 */
fun moreLogos(
    paths: List<String>,
    artist: String,
    musicRoot: String,
    pattern: String = MORE_LOGOS,
): List<File> = numberedLogos(paths, artist, musicRoot, pattern).toSortedMap().values.toList()

private fun numberedLogos(
    paths: List<String>,
    artist: String,
    musicRoot: String,
    pattern: String,
): Map<Int, File> {
    val name = usable(pattern)
    val own = nameOf(name.substringBefore(NUMBER), name.substringAfter(NUMBER))
    val shared = nameOf("${safeFileName(artist)}.", "")
    val folders =
        logoFolders(paths, artist, musicRoot).map { it to own } + (File(musicRoot, LOGO_FOLDER) to shared)
    val found = mutableMapOf<Int, File>()
    for ((folder, wanted) in folders) {
        for (file in folder.listFiles().orEmpty().sortedBy { it.name }) {
            val number = wanted.matchEntire(file.name)?.groupValues?.get(1)?.toIntOrNull()
            if (number != null && number > 1 && file.isFile) found.getOrPut(number) { file }
        }
    }
    return found
}

private fun nameOf(
    before: String,
    after: String,
): Regex {
    val types = imageTypes.joinToString("|")
    val number = """(\d{1,4})"""
    return Regex("${Regex.escape(before)}$number${Regex.escape(after)}\\.($types)", RegexOption.IGNORE_CASE)
}

/** Where one more logo goes: beside the first, under the lowest number free. */
fun anotherLogoTarget(
    paths: List<String>,
    artist: String,
    musicRoot: String,
    pattern: String,
    type: String,
): File {
    val first = libraryLogo(paths, artist, musicRoot) ?: return logoTarget(paths, artist, musicRoot, type)
    val taken = numberedLogos(paths, artist, musicRoot, pattern).keys
    val number = generateSequence(2) { it + 1 }.first { it !in taken }
    val folder = first.parentFile
    val name =
        if (folder == File(musicRoot, LOGO_FOLDER)) {
            "${safeFileName(artist)}.$number"
        } else {
            usable(pattern).replace(NUMBER, number.toString())
        }
    return File(folder, "$name.$type")
}
