@file:Suppress("MagicNumber") // icon geometry on a 24x24 grid

package dev.nocturne.player.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The app's own transport glyphs; tinted by whoever draws them. */
object Glyphs {
    private const val STAR =
        "M12,3.5 L14.6,9 L20.5,9.7 L16.1,13.8 L17.3,19.8 L12,16.8 L6.7,19.8 L7.9,13.8 L3.5,9.7 L9.4,9 Z"
    private const val HEART =
        "M12,20 L4.5,12.6 C2.5,10.6 2.5,7.4 4.5,5.5 C6.6,3.6 9.8,4 12,6.5 " +
            "C14.2,4 17.4,3.6 19.5,5.5 C21.5,7.4 21.5,10.6 19.5,12.6 Z"

    val Play = glyph("M8,5 L19,12 L8,19 Z")
    val Pause = glyph("M7,5 H10.5 V19 H7 Z M13.5,5 H17 V19 H13.5 Z")
    val Next = glyph("M6,6 L14.5,12 L6,18 Z M15.5,6 H18 V18 H15.5 Z")
    val Previous = glyph("M18,6 L9.5,12 L18,18 Z M6,6 H8.5 V18 H6 Z")

    // Set off centre in their boxes: the weight of a triangle is nearer its flat side than its point.
    val Rewind = glyph("M10.5,5 L0.5,12 L10.5,19 Z M20.5,5 L10.5,12 L20.5,19 Z")
    val FastForward = glyph("M3.5,5 L13.5,12 L3.5,19 Z M13.5,5 L23.5,12 L13.5,19 Z")
    val PreviousAlbum = glyph("M8,8 L1,12 L8,16 Z M15.5,8 L8.5,12 L15.5,16 Z M23,8 L16,12 L23,16 Z")
    val NextAlbum = glyph("M1,8 L8,12 L1,16 Z M8.5,8 L15.5,12 L8.5,16 Z M16,8 L23,12 L16,16 Z")
    val Filter = glyph("M3.5,5 H20.5 L14,12.8 V19.5 L10,17.5 V12.8 Z")
    val Down = glyph("M6,8.5 L12,14.5 L18,8.5 L19.5,10 L12,17.5 L4.5,10 Z")
    val Up = glyph("M6,15.5 L12,9.5 L18,15.5 L19.5,14 L12,6.5 L4.5,14 Z")
    val Repeat = glyph("M7,7 H17 V4 L21,8 L17,12 V9 H9 V12 H7 Z M17,17 H7 V20 L3,16 L7,12 V15 H15 V12 H17 Z")
    val RepeatOne =
        glyph(
            "M7,7 H17 V4 L21,8 L17,12 V9 H9 V12 H7 Z M17,17 H7 V20 L3,16 L7,12 V15 H15 V12 H17 Z " +
                "M11,10.5 H13 V14 H11.8 V11.6 H11 Z",
        )
    val Shuffle =
        glyph(
            "M4,6 H8 L16,16 H17 V13.5 L21,17 L17,20.5 V18 H15 L7,8 H4 Z M4,16 H7 L9,13.7 L10.3,15.3 L8,18 H4 Z " +
                "M13.7,8.7 L15,7 H17 V4 L21,7.5 L17,11 V9 H16 L15,10.3 Z",
        )
    val Search = outline("M10.5,4.5 a6,6 0 1,0 0.01,0 Z M15,15 L20,20")
    val Sort = glyph("M4,6 H20 V8 H4 Z M4,11 H15 V13 H4 Z M4,16 H10 V18 H4 Z")
    val Check = glyph("M9,16.2 L4.8,12 L3.4,13.4 L9,19 L21,7 L19.6,5.6 Z")
    val Close =
        glyph("M6.4,5 L12,10.6 L17.6,5 L19,6.4 L13.4,12 L19,17.6 L17.6,19 L12,13.4 L6.4,19 L5,17.6 L10.6,12 L5,6.4 Z")
    val Settings =
        glyph(
            "M10.3,4.8 L10.7,2.5 L13.3,2.5 L13.7,4.8 L15.9,5.7 L17.8,4.3 L19.7,6.2 L18.3,8.1 " +
                "L19.2,10.3 L21.5,10.7 L21.5,13.3 L19.2,13.7 L18.3,15.9 L19.7,17.8 L17.8,19.7 " +
                "L15.9,18.3 L13.7,19.2 L13.3,21.5 L10.7,21.5 L10.3,19.2 L8.1,18.3 L6.2,19.7 L4.3,17.8 " +
                "L5.7,15.9 L4.8,13.7 L2.5,13.3 L2.5,10.7 L4.8,10.3 L5.7,8.1 L4.3,6.2 L6.2,4.3 " +
                "L8.1,5.7 Z M12,8.8 a3.2,3.2 0 1,0 0.01,0 Z",
        )
    val Queue = glyph("M4,6 H16 V8 H4 Z M4,11 H16 V13 H4 Z M4,16 H11 V18 H4 Z M14.5,14 L21,17.5 L14.5,21 Z")
    val QueueAdd =
        glyph(
            "M3,6 H15 V8 H3 Z M3,11 H15 V13 H3 Z M3,16 H11 V18 H3 Z " +
                "M17,13 H19 V16 H22 V18 H19 V21 H17 V18 H14 V16 H17 Z",
        )
    val Lyrics =
        glyph("M3,5 H21 V7 H3 Z M3,9.5 H15 V11.5 H3 Z M3,14 H21 V16 H3 Z M3,18.5 H12 V20.5 H3 Z")
    val Moon = glyph("M12,3 C7,3.5 3.5,7.5 3.5,12 C3.5,17 7.5,21 12.5,21 C16.5,21 19.5,18.5 20.8,15 C13,17 8,11 12,3 Z")
    val Plus = glyph("M11,5 H13 V11 H19 V13 H13 V19 H11 V13 H5 V11 H11 Z")
    val Undo =
        glyph(
            "M9,3 L3,9 L9,15 V11 H14 C16.2,11 18,12.8 18,15 C18,17.2 16.2,19 14,19 H11 V21 H14 " +
                "C17.3,21 20,18.3 20,15 C20,11.7 17.3,9 14,9 H9 Z",
        )
    val Redo =
        glyph(
            "M15,3 L21,9 L15,15 V11 H10 C7.8,11 6,12.8 6,15 C6,17.2 7.8,19 10,19 H13 V21 H10 " +
                "C6.7,21 4,18.3 4,15 C4,11.7 6.7,9 10,9 H15 Z",
        )
    val Handle = glyph("M5,8 H19 V9.8 H5 Z M5,14.2 H19 V16 H5 Z")
    val More = glyph("M10,4 H14 V8 H10 Z M10,10 H14 V14 H10 Z M10,16 H14 V20 H10 Z")
    val Star = glyph(STAR)
    val StarOutline = outline(STAR)
    val Heart = glyph(HEART)
    val HeartOutline = outline(HEART)
    val Save =
        glyph(
            "M5,3 H16 L21,8 V19 A2,2 0 0 1 19,21 H5 A2,2 0 0 1 3,19 V5 A2,2 0 0 1 5,3 Z " +
                "M6,5 V9 H15 V5 Z M12,12 A3,3 0 1 0 12,18 A3,3 0 1 0 12,12 Z",
        )
    val Note = glyph("M11,4 L18,6 V9 L13,7.6 V16.5 A3.5,3.5 0 1 1 11,13.4 Z")
    val PlaylistAdd =
        glyph(
            "M8,3 L15,5 V8 L10,6.6 V15.5 A3.5,3.5 0 1 1 8,12.4 Z " +
                "M16,13 H18 V16 H21 V18 H18 V21 H16 V18 H13 V16 H16 Z",
        )
    val QueueBelow =
        glyph("M11,4 H13 V13.2 L16.6,9.6 L18,11 L12,17 L6,11 L7.4,9.6 L11,13.2 Z M5,18.5 H19 V20.5 H5 Z")
    val Album = outline("M12,3.5 a8.5,8.5 0 1,0 0.01,0 Z M12,10 a2,2 0 1,0 0.01,0 Z")
    val Info = outline("M12,3.5 a8.5,8.5 0 1,0 0.01,0 Z M12,11 V16.5 M12,7.2 V8.4")
    val Analysis = outline("M3,13 H7 L10,5 L14,19 L17,11 H21")
    val Folder = glyph("M3,5.5 H9.5 L11.5,7.5 H21 V19 H3 Z")
    val Person = glyph("M12,4 a4,4 0 1,0 0.01,0 Z M4.5,20 C4.5,16 8,14 12,14 C16,14 19.5,16 19.5,20 Z")
    val Colour = glyph("M12,3 C15,7.5 18,11 18,14.5 A6,6 0 0 1 6,14.5 C6,11 9,7.5 12,3 Z")
    val Badge = outline("M12,3.5 a8.5,8.5 0 1,0 0.01,0 Z M7,15.5 L10.5,11 L13,14 L14.5,12.5 L17,15.5")
    val Globe =
        outline(
            "M12,3.5 a8.5,8.5 0 1,0 0.01,0 Z M3.5,12 H20.5 M12,3.5 C8,8 8,16 12,20.5 C16,16 16,8 12,3.5",
        )
    val Picture = outline("M4,5 H20 V19 H4 Z M6,16 L10,11 L13,14.5 L15,12.5 L18,16")
    val LogoBackground = outline("M4,4 H20 V20 H4 Z M8,9 H16 V15 H8 Z")
    val Edit = outline("M5,19 L6,15 L16,5 L19,8 L9,18 Z M14,7 L17,10")
    val Bin = outline("M4,7 H20 M9,7 V4.5 H15 V7 M6.5,7 L7.5,20 H16.5 L17.5,7 M10,10.5 V16.5 M14,10.5 V16.5")
    val Swipe = outline("M5,12 H19 M8,9 L5,12 L8,15 M16,9 L19,12 L16,15")
    val Car =
        outline(
            "M4,17 V12 L6.5,7 H17.5 L20,12 V17 Z M4,12 H20 M6.5,17 V19 M17.5,17 V19 M7,14.5 H8.5 M15.5,14.5 H17",
        )
    val Select = outline("M5,5 H19 V19 H5 Z M8,12 L11,15 L16,9")
    val Remove = outline("M12,4 a8,8 0 1,0 0.01,0 Z M8,12 H16")

    private fun outline(path: String): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
            )
            .build()

    private fun glyph(path: String): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(pathData = PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.White))
            .build()
}
