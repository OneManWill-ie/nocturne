package dev.nocturne.library.browse

import dev.nocturne.library.db.TrackEntity

/**
 * Every folder under [musicRoot] with songs somewhere beneath it, each holding
 * all of them, so that playing one plays what is inside it too. [folders] are
 * those with songs of their own, in path order.
 */
fun folderTree(
    folders: List<TrackGroup>,
    musicRoot: String,
): List<TrackGroup> {
    val root = musicRoot.trimEnd('/')
    val beneath = HashMap<String, MutableList<TrackEntity>>()
    for (folder in folders) {
        generateSequence(folder.key, ::parentOf)
            .takeWhile { it.length > root.length }
            .forEach { beneath.getOrPut(it) { mutableListOf() }.addAll(folder.tracks) }
    }
    val inside = beneath.keys.groupingBy(::parentOf).eachCount()
    return beneath.keys.sortedWith(String.CASE_INSENSITIVE_ORDER).map { path ->
        val songs = beneath.getValue(path)
        val detail = listOfNotNull(inside[path]?.let { count(it, "folder") }, count(songs.size, "song"))
        TrackGroup(path, path.substringAfterLast('/'), detail.joinToString(" · "), songs)
    }
}

/** The folders of [tree] directly inside [parent]. */
fun foldersIn(
    tree: List<TrackGroup>,
    parent: String,
): List<TrackGroup> {
    val wanted = parent.trimEnd('/')
    return tree.filter { parentOf(it.key) == wanted }
}

private fun parentOf(path: String): String = path.substringBeforeLast('/', "")
