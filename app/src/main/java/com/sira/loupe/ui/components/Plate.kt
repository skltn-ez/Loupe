package com.sira.loupe.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import com.sira.loupe.ui.theme.GlassInk
import com.sira.loupe.ui.theme.LocalSkin

/** Plain, nearly solid pills with thin icons, in place of glass. */
@Immutable
class Plate(val fill: Color, val ink: Color, /** Text on a pill filled with [ink]. */ val onInk: Color)

val LightPlate = Plate(Color(0xF5E4E4E7), ink = Color(0xFF111113), onInk = Color.White)
val DarkPlate = Plate(Color(0xF0252528), ink = Color.White, onInk = Color(0xFF111113))

/** No pill at all: white icons straight on a video, which is dimmed behind them. */
val BarePlate = Plate(Color.Transparent, ink = Color.White, onInk = Color(0xFF111113))

/** Set by a screen whose pills are plates. Null where they are glass. */
val LocalPlate = compositionLocalOf<Plate?> { null }

/** Text and icons on a pill: on glass, a plate or a [fill] of its own. */
@Composable
fun pillInk(fill: Color? = null): Color =
    if (fill == null) LocalPlate.current?.ink ?: LocalSkin.current.glassInk else GlassInk

/** The same drawing with lines [width] wide. */
internal fun ImageVector.withLines(width: Float): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = defaultWidth,
    defaultHeight = defaultHeight,
    viewportWidth = viewportWidth,
    viewportHeight = viewportHeight,
    tintColor = tintColor,
    tintBlendMode = tintBlendMode,
    autoMirror = autoMirror,
).also { it.addAll(root, width) }.build()

private fun ImageVector.Builder.addAll(group: VectorGroup, width: Float) {
    for (node in group) {
        when (node) {
            is VectorGroup -> {
                addGroup(
                    name = node.name,
                    rotate = node.rotation,
                    pivotX = node.pivotX,
                    pivotY = node.pivotY,
                    scaleX = node.scaleX,
                    scaleY = node.scaleY,
                    translationX = node.translationX,
                    translationY = node.translationY,
                    clipPathData = node.clipPathData,
                )
                addAll(node, width)
                clearGroup()
            }
            is VectorPath -> addPath(
                pathData = node.pathData,
                pathFillType = node.pathFillType,
                name = node.name,
                fill = node.fill,
                fillAlpha = node.fillAlpha,
                stroke = node.stroke,
                strokeAlpha = node.strokeAlpha,
                strokeLineWidth = if (node.stroke == null) node.strokeLineWidth else width,
                strokeLineCap = node.strokeLineCap,
                strokeLineJoin = node.strokeLineJoin,
                strokeLineMiter = node.strokeLineMiter,
                trimPathStart = node.trimPathStart,
                trimPathEnd = node.trimPathEnd,
                trimPathOffset = node.trimPathOffset,
            )
        }
    }
}
