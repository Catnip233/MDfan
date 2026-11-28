package reader.midifan

import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

@Composable
internal fun StartupAnimation(onFinished: () -> Unit) {
    val resources = LocalContext.current.resources
    val logo = remember(resources) { BitmapFactory.decodeResource(resources, R.drawable.mdfan_cat) }
    val progress = remember { Animatable(0f) }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val cells = 36
    val points = remember { FloatArray((cells + 1) * (cells + 1) * 2) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1040, easing = LinearEasing))
        onFinished()
    }

    Canvas(Modifier.fillMaxSize().background(Color.White)) {
        val t = progress.value
        val fade = smooth(t / 0.16f)
        val motion = ((t - 0.08f) / 0.82f).coerceIn(0f, 1f)
        val swing = sin(4 * PI * motion).toFloat() * sin(PI * motion).toFloat()
        val nod = sin(2 * PI * motion).toFloat() * sin(PI * motion).toFloat()
        val side = min(192.dp.toPx(), min(size.width * 0.60f, size.height * 0.55f))
        val left = (size.width - side) / 2f
        val top = size.height * 0.46f - side / 2f + side * 0.035f * (1f - fade)

        var index = 0
        for (row in 0..cells) {
            val y = row.toFloat() / cells
            for (col in 0..cells) {
                val x = col.toFloat() / cells
                val tail = smooth((x - 0.745f) / 0.048f) * smooth((0.91f - x) / 0.07f) *
                    smooth((0.49f - y) / 0.22f) * smooth((y - 0.18f) / 0.08f)
                val head = smooth((x - .15f) / .12f) * smooth((.77f - x) / .11f) *
                    smooth((.60f - y) / .18f) * smooth((y - .07f) / .09f)
                points[index++] = left + side * (x + .038f * tail * swing + head * (.017f + (.40f - y) * .15f) * nod)
                points[index++] = top + side * (y + .008f * tail * swing + head * (x - .48f) * .15f * nod)
            }
        }
        paint.alpha = (255 * fade).toInt()
        drawContext.canvas.nativeCanvas.drawBitmapMesh(logo, cells, cells, points, 0, null, 0, paint)

    }
}

private fun smooth(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
