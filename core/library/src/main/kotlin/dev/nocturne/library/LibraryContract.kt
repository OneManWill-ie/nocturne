package dev.nocturne.library

/** Audio extensions the v1 tag parser will read (spec-replaygain §1). */
object LibraryContract {
    /**
     * Bumped when the parser reads something it used to miss, so that files are
     * read again even though they haven't changed. 2: R128 gain, 1-5 ratings.
     * 5: WAV and AIFF tags, packed ID3 frames, ID3v1, FLAC in Ogg.
     * 6: disc names. 7: band members.
     */
    const val TAGS_VERSION: Int = 7

    /**
     * mp4 is only taken when it holds no video. WavPack, Musepack and Monkey's
     * Audio are listed but can't be played.
     */
    const val SUPPORTED_EXTENSIONS: String = "mp3,flac,ogg,opus,oga,m4a,m4b,mp4,aac,wav,aif,aiff,wv,mpc,ape"
}
