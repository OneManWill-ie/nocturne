@file:Suppress("MagicNumber") // icon geometry on a 24x24 grid

package dev.nocturne.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The app's own transport glyphs; tinted by whoever draws them. */
object Glyphs {
    val Play = glyph("M8,5 L19,12 L8,19 Z")
    val Pause = glyph("M7,5 H10.5 V19 H7 Z M13.5,5 H17 V19 H13.5 Z")
    val Next = glyph("M6,6 L14.5,12 L6,18 Z M15.5,6 H18 V18 H15.5 Z")
    val Previous = glyph("M18,6 L9.5,12 L18,18 Z M6,6 H8.5 V18 H6 Z")
    val Down = glyph("M6,8.5 L12,14.5 L18,8.5 L19.5,10 L12,17.5 L4.5,10 Z")
    val Repeat = glyph("M7,7 H17 V4 L21,8 L17,12 V9 H9 V12 H7 Z M17,17 H7 V20 L3,16 L7,12 V15 H15 V12 H17 Z")
    val RepeatOne =
        glyph(
            "M7,7 H17 V4 L21,8 L17,12 V9 H9 V12 H7 Z M17,17 H7 V20 L3,16 L7,12 V15 H15 V12 H17 Z " +
                "M11,10.5 H13 V14 H11.8 V11.6 H11 Z",
        )
    val Note = glyph("M11,4 L18,6 V9 L13,7.6 V16.5 A3.5,3.5 0 1 1 11,13.4 Z")

    private fun glyph(path: String): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(pathData = PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.White))
            .build()
}
