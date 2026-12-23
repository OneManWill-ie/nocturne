package dev.nocturne.library.scan

/**
 * The file path behind a folder chosen in the system's picker, from its storage
 * provider id ("primary:Music", "1A2B-3C4D:Songs"). Null if it names no volume.
 */
fun pickedFolder(
    documentId: String,
    primaryRoot: String,
): String? {
    val volume = documentId.substringBefore(':', "")
    if (volume.isEmpty()) return null
    val base =
        when (volume) {
            "primary" -> primaryRoot
            "home" -> "$primaryRoot/Documents"
            else -> "/storage/$volume"
        }
    val inside = documentId.substringAfter(':').trim('/')
    return if (inside.isEmpty()) base else "$base/$inside"
}

fun isInside(
    path: String,
    folder: String,
): Boolean = path.startsWith(folder.trimEnd('/') + "/")
