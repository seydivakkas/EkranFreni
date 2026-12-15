package com.ekranfreni.app.ui

import android.graphics.Point
import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.min

object CoordinateMapper {

    private data class Transform(
        val scale: Float,
        val offsetX: Float,
        val offsetY: Float
    )

    private fun computeTransform(
        containerSize: IntSize,
        bitmapWidth: Int,
        bitmapHeight: Int
    ): Transform? {
        if (containerSize.width <= 0 || containerSize.height <= 0 || bitmapWidth <= 0 || bitmapHeight <= 0) {
            return null
        }
        val scale = min(
            containerSize.width.toFloat() / bitmapWidth,
            containerSize.height.toFloat() / bitmapHeight
        )
        val renderedWidth = bitmapWidth * scale
        val renderedHeight = bitmapHeight * scale
        val offsetX = (containerSize.width - renderedWidth) / 2f
        val offsetY = (containerSize.height - renderedHeight) / 2f
        return Transform(scale, offsetX, offsetY)
    }

    fun screenDragToBitmapRect(
        start: Offset,
        end: Offset,
        containerSize: IntSize,
        bitmapWidth: Int,
        bitmapHeight: Int
    ): Rect? {
        val t = computeTransform(containerSize, bitmapWidth, bitmapHeight) ?: return null

        fun toBitmapX(x: Float) = ((x - t.offsetX) / t.scale).toInt().coerceIn(0, bitmapWidth)
        fun toBitmapY(y: Float) = ((y - t.offsetY) / t.scale).toInt().coerceIn(0, bitmapHeight)

        val left = min(toBitmapX(start.x), toBitmapX(end.x))
        val top = min(toBitmapY(start.y), toBitmapY(end.y))
        val right = max(toBitmapX(start.x), toBitmapX(end.x))
        val bottom = max(toBitmapY(start.y), toBitmapY(end.y))

        return if (right > left && bottom > top) Rect(left, top, right, bottom) else null
    }

    fun screenTapToBitmapPoint(
        tap: Offset,
        containerSize: IntSize,
        bitmapWidth: Int,
        bitmapHeight: Int
    ): Point? {
        val t = computeTransform(containerSize, bitmapWidth, bitmapHeight) ?: return null
        val bx = ((tap.x - t.offsetX) / t.scale).toInt()
        val by = ((tap.y - t.offsetY) / t.scale).toInt()
        if (bx !in 0..bitmapWidth || by !in 0..bitmapHeight) return null
        return Point(bx, by)
    }

    fun bitmapRectToScreenRect(
        box: Rect,
        containerSize: IntSize,
        bitmapWidth: Int,
        bitmapHeight: Int,
        padX: Int = 0,
        padY: Int = 0
    ): ComposeRect? {
        val t = computeTransform(containerSize, bitmapWidth, bitmapHeight) ?: return null

        val paddedLeft = (box.left - padX).coerceAtLeast(0)
        val paddedTop = (box.top - padY).coerceAtLeast(0)
        val paddedRight = (box.right + padX).coerceAtMost(bitmapWidth)
        val paddedBottom = (box.bottom + padY).coerceAtMost(bitmapHeight)

        return ComposeRect(
            left = t.offsetX + paddedLeft * t.scale,
            top = t.offsetY + paddedTop * t.scale,
            right = t.offsetX + paddedRight * t.scale,
            bottom = t.offsetY + paddedBottom * t.scale
        )
    }
}
