package asia.jpedu.mail.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import kotlin.math.abs

enum class DragAxis { Horizontal, Vertical }

/** 通用方向锁:锁定前零consume,过R按锥角与正负开关仲裁;回调须读State/rememberUpdatedState。 */
fun Modifier.directionalDrag(
    key: Any? = Unit,
    axis: DragAxis = DragAxis.Horizontal,
    enabled: Boolean = true,
    allowPos: Boolean = true,
    allowNeg: Boolean = true,
    maxTan: Float = 0.57735f,
    slopScale: Float = 1.5f,
    canStart: (Offset) -> Boolean = { true },
    canLock: (Float) -> Boolean = { true },
    onLock: () -> Unit = {},
    onDrag: (Float) -> Unit,
    onEnd: (velocity: Float, cancelled: Boolean) -> Unit
): Modifier = if (!enabled) this else pointerInput(key, axis, allowPos, allowNeg, maxTan, slopScale) {
    val horiz = axis == DragAxis.Horizontal
    awaitPointerEventScope {
        while (true) {
            val down = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.changedToDown() } ?: continue
            if (down.isConsumed || !canStart(down.position)) continue
            val pid = down.id; val r = viewConfiguration.touchSlop * slopScale
            var dx = 0f; var dy = 0f; var cum = 0f; var locked = false; var ended = false
            val seg = LastSegmentVelocity()
            try {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val ch = ev.changes.firstOrNull { it.id == pid } ?: break
                    val d = ch.positionChange()
                    if (!locked) {
                        if (ch.isConsumed || !ch.pressed) break
                        dx += d.x; dy += d.y
                        if (dx * dx + dy * dy < r * r) continue
                        val main = if (horiz) dx else dy; val cross = if (horiz) dy else dx
                        if (!((main > 0f && allowPos) || (main < 0f && allowNeg)) || abs(cross) > maxTan * abs(main) || !canLock(main)) break
                        locked = true; seg.add(ch.uptimeMillis, 0f); onLock()
                    }
                    ev.changes.forEach { if (it.id != pid) it.consume() }
                    if (!ch.pressed) { ch.consume(); ended = true; onEnd(seg.velocity(), false); break }
                    val step = if (horiz) d.x else d.y
                    if (step != 0f) { cum += step; seg.add(ch.uptimeMillis, cum); onDrag(step) }
                    ch.consume()
                }
            } finally {
                if (locked && !ended) onEnd(0f, true)
            }
        }
    }
}
