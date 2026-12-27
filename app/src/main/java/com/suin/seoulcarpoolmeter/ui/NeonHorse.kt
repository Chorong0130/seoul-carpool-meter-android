package com.suin.seoulcarpoolmeter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import com.suin.seoulcarpoolmeter.meter.FareCalculator
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay

private enum class Gait(val glow: Color, val core: Color) {
    STILL(Color(0xFF658CA5), Color(0xFFABD6EB)),
    WALK(Color(0xFFFF7400), Color(0xFFFFD76A)),
    GALLOP(Color(0xFF00F2A4), Color(0xFF80FFFF)),
    SPRINT(Color(0xFFFF005A), Color(0xFFFF739D))
}

private fun gaitFor(running: Boolean, speed: Double) = when {
    !running || !speed.isFinite() || speed < 0.5 -> Gait.STILL
    speed < FareCalculator.SLOW_SPEED_KMH -> Gait.WALK
    speed < 60.0 -> Gait.GALLOP
    else -> Gait.SPRINT
}

// 8개 핵심 자세. 각 쌍은 관절과 발굽의 좌표이며, 반대편 다리는 위상을 달리한다.
private class Step(val jointX: Int, val jointY: Int, val hoofX: Int, val hoofY: Int)

private val fore = listOf(
    Step(117, 39, 132, 43), Step(115, 44, 124, 58),
    Step(108, 49, 110, 65), Step(99, 49, 90, 65),
    Step(94, 46, 80, 57), Step(104, 47, 89, 46),
    Step(114, 43, 104, 51), Step(119, 38, 121, 52)
)
private val hind = listOf(
    Step(48, 42, 34, 46), Step(47, 43, 35, 54),
    Step(52, 50, 48, 60), Step(61, 52, 72, 58),
    Step(71, 50, 82, 60), Step(68, 51, 73, 65),
    Step(54, 51, 52, 65), Step(48, 46, 36, 57)
)

private class Pose(val outline: Path, val detail: Path, val rear: Path, val eye: Offset)

private fun horsePose(frame: Int, gait: Gait): Pose {
    val still = gait == Gait.STILL
    val walking = gait == Gait.WALK
    val phase = frame / 24f
    val wave = sin(2 * PI * phase).toFloat()
    val bob = when {
        still -> 0f
        walking -> sin(4 * PI * phase).toFloat()
        else -> -3f * sin(2 * PI * (phase + .14)).toFloat()
    }
    val nod = if (still) 0f else wave * 1.8f
    val tail = if (still) 18f else if (walking) 10f + wave * 3f else wave * 4f
    val outline = Path()
    val detail = Path()
    val rear = Path()

    // 둥근 엉덩이부터 등, 목, 귀, 콧등, 턱, 가슴과 배로 이어지는 외곽선.
    with(outline) {
        moveTo(54f, 34f + bob)
        quadraticBezierTo(54f, 21f + bob, 68f, 23f + bob)
        quadraticBezierTo(81f, 27f + bob, 94f, 22f + bob)
        lineTo(107f, 12f + bob + nod)
        lineTo(115f, 10f + bob + nod)
        lineTo(118f, 5f + bob + nod)
        lineTo(120f, 12f + bob + nod)
        lineTo(125f, 15f + bob + nod)
        lineTo(133f, 25f + bob + nod)
        lineTo(130f, 30f + bob + nod)
        lineTo(125f, 29f + bob + nod)
        lineTo(117f, 23f + bob + nod)
        lineTo(113f, 24f + bob + nod)
        quadraticBezierTo(110f, 39f + bob, 100f, 41f + bob)
        quadraticBezierTo(86f, 45f + bob, 72f, 39f + bob)
        quadraticBezierTo(57f, 46f + bob, 54f, 34f + bob)
        close()
        moveTo(56f, 28f + bob)
        cubicTo(43f, 17f + bob, 37f, 36f + tail, 23f, 29f + tail)
        quadraticBezierTo(32f, 41f + tail, 48f, 31f + bob)
        lineTo(54f, 32f + bob)
        moveTo(112f, 11f + bob + nod)
        lineTo(101f, 12f + bob)
        lineTo(89f, 18f + bob)
        lineTo(97f, 18f + bob)
    }
    with(detail) {
        moveTo(55f, 34f + bob)
        lineTo(66f, 28f + bob)
        lineTo(73f, 39f + bob)
        lineTo(92f, 25f + bob)
        lineTo(101f, 39f + bob)
        lineTo(113f, 16f + bob + nod)
        moveTo(66f, 28f + bob)
        lineTo(89f, 32f + bob)
        lineTo(101f, 39f + bob)
        moveTo(115f, 16f + bob + nod)
        lineTo(117f, 23f + bob + nod)
        moveTo(94f, 23f + bob)
        lineTo(83f, 20f + bob)
        lineTo(97f, 18f + bob)
    }

    fun leg(front: Boolean, far: Boolean) {
        val root = if (front) 101f else 64f
        val dx = if (far) -4f else 2f
        val x = root + dx
        val y = (if (front) 36f else 35f) + bob
        val kneeX: Float
        val kneeY: Float
        val toeX: Float
        val toeY: Float
        if (still || walking) {
            val angle = 2 * PI * (phase + (if (far) .5 else 0.0) + (if (front) .25 else 0.0))
            val stride = if (still) 0f else 11f * kotlin.math.cos(angle).toFloat()
            val lift = if (still) 0f else 8f * (-sin(angle).toFloat()).coerceAtLeast(0f)
            toeX = x + dx + stride
            toeY = 65f - lift
            kneeX = x + stride * .48f + if (front) lift * .8f else -5f
            kneeY = 50f + bob * .5f - lift * .38f
        } else {
            val cycle = if (front) fore else hind
            val i = (frame + if (far) 4 else 0) % 24
            val a = cycle[i / 3]
            val b = cycle[(i / 3 + 1) % 8]
            fun blend(v: Int, w: Int) = v + (w - v) * (i % 3) / 3f
            kneeX = blend(a.jointX, b.jointX) + dx
            kneeY = blend(a.jointY, b.jointY) + bob * .5f
            toeX = blend(a.hoofX, b.hoofX) + dx
            toeY = blend(a.hoofY, b.hoofY)
        }
        with(if (far) rear else outline) {
            moveTo(x - 3f, y)
            if (!front) lineTo(x + (kneeX - x) * .28f + 3f, y + 7f)
            lineTo(kneeX, kneeY)
            lineTo(toeX, toeY - 2f)
            lineTo(toeX + 3.5f, toeY)
            lineTo(toeX - 1f, toeY)
            moveTo(x + 3f, y)
            lineTo(kneeX + 1f, kneeY)
        }
    }
    leg(false, true)
    leg(true, true)
    leg(false, false)
    leg(true, false)
    return Pose(outline, detail, rear, Offset(121f, 18f + bob + nod))
}

private fun DrawScope.neon(path: Path, color: Color, width: Float, alpha: Float) {
    drawPath(path, color, alpha = alpha,
        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
internal fun NeonHorse(running: Boolean, speedKmh: Double, modifier: Modifier = Modifier) {
    val gait = gaitFor(running, speedKmh)
    val poses = remember(gait) {
        List(if (gait == Gait.STILL) 1 else 24) { horsePose(it, gait) }
    }
    val speed by rememberUpdatedState(speedKmh)
    val phase = remember(gait) { mutableFloatStateOf(0f) }
    // 프레임 상태는 그리기 단계에서만 읽는다.
    LaunchedEffect(gait) {
        if (gait == Gait.STILL) {
            while (true) {
                delay(100)
                phase.floatValue = (phase.floatValue + 1f / 32f) % 1f
            }
        }
        var previous = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val seconds = (now - previous).coerceIn(0L, 80_000_000L) / 1e9f
                previous = now
                val hz = when (gait) {
                    Gait.STILL -> 0f
                    Gait.WALK -> .55f + speed.toFloat() * .035f
                    Gait.GALLOP -> 1.18f + speed.toFloat() * .017f
                    Gait.SPRINT -> 2.4f + (speed.toFloat() - 60f).coerceIn(0f, 80f) * .012f
                }
                phase.floatValue = (phase.floatValue + seconds * hz) % 1f
            }
        }
    }

    Canvas(modifier) {
        val p = phase.floatValue
        val pose = poses[(p * poses.size).toInt().coerceIn(poses.indices)]
        val light = if (gait == Gait.STILL) .48f + .08f * sin(2 * PI * p).toFloat() else 1f
        val scale = minOf(size.width / 156f, size.height / 74f)
        if (scale <= 0f) return@Canvas
        val half = size.width / (2f * scale)
        withTransform({
            translate(size.width / 2f - 78f * scale, (size.height - 74f * scale) / 2f)
            scale(scale, scale, Offset.Zero)
        }) {
            val glow = gait.glow
            val core = gait.core
            val left = 78f - half
            val right = 78f + half
            drawLine(glow.copy(alpha = .22f * light), Offset(left, 68f), Offset(right, 68f), .8f)
            for (i in 0 until (size.width / (scale * 8)).toInt()) {
                val x = left + 8f * i
                drawCircle(core.copy(alpha = light * .42f), .8f, Offset(x, 68f))
            }
            if (gait == Gait.SPRINT) {
                repeat(6) { i ->
                    val t = (p * 2f + i * .37f) % 1f
                    val x = 54f - t * (54f - left)
                    val y = 15f + i * 7f
                    val start = Offset(maxOf(left, x - 14f - 5f * (i % 3)), y)
                    val end = Offset(x, y)
                    val fade = sin(PI * t).toFloat()
                    drawLine(glow.copy(alpha = fade * .28f), start, end, 3.6f)
                    drawLine(core.copy(alpha = fade), start, end, 1.1f)
                }
                translate(-9f, 0f) { neon(pose.outline, glow, 1.4f, .17f) }
            }
            neon(pose.rear, glow, 2f, .54f * light)
            drawPath(pose.outline, glow, alpha = .09f * light)
            neon(pose.outline, glow, 8f, .065f * light)
            neon(pose.outline, glow, 4.5f, .18f * light)
            neon(pose.detail, core, 1f, .58f * light)
            neon(pose.outline, glow, 2.5f, .9f * light)
            neon(pose.outline, core, 1.25f, light)
            drawCircle(Color.White.copy(alpha = light), 1.25f, pose.eye)
        }
    }
}
