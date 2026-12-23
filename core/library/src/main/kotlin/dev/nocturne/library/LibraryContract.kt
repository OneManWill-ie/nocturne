package dev.nocturne.library

/** Audio extensions the v1 tag parser will read (spec-replaygain §1). */
object LibraryContract {
    /**
     * Bumped when the parser reads something it used to miss, so that files are
     * read again even though they haven't changed. 2: R128 gain, 1-5 ratings.
     */
    const val TAGS_VERSION: Int = 2

    const val SUPPORTED_EXTENSIONS: String = "mp3,flac,ogg,opus,oga,m4a,wav,wv,mpc,ape"
}
