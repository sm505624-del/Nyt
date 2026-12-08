package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.BackgroundFitMode
import com.example.model.BackgroundTemplate
import com.example.model.SceneBackground
import kotlin.math.max
import kotlin.math.min

object BackgroundRenderer {

    private val inkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#231F35")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun drawBackground(
        canvas: Canvas,
        width: Int,
        height: Int,
        background: SceneBackground,
        bitmapLoader: (String) -> Bitmap?
    ) {
        val w = width.toFloat()
        val h = height.toFloat()

        // Base dark studio floor behind translucent backgrounds
        val basePaint = Paint().apply { color = Color.parseColor("#11131E") }
        canvas.drawRect(0f, 0f, w, h, basePaint)

        val alphaInt = (background.opacity.coerceIn(0f, 1f) * 255f).toInt()
        val brightness = background.brightness.coerceIn(0.2f, 1.8f)

        val layerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt
            if (brightness != 1f) {
                val cm = ColorMatrix().apply {
                    setScale(brightness, brightness, brightness, 1f)
                }
                colorFilter = ColorMatrixColorFilter(cm)
            }
        }

        val saveLayerCount = canvas.saveLayer(0f, 0f, w, h, layerPaint)
        canvas.save()

        // Apply pan and scale around center
        val cx = w * 0.5f + background.panX * w
        val cy = h * 0.5f + background.panY * h
        val bgScale = background.scale.coerceIn(0.4f, 3.0f)
        canvas.translate(cx, cy)
        canvas.scale(bgScale, bgScale)
        canvas.translate(-w * 0.5f, -h * 0.5f)

        val customBitmap = if (background.isCustomImage) {
            background.customImagePath?.let { bitmapLoader(it) }
        } else null

        if (customBitmap != null && !customBitmap.isRecycled) {
            drawCustomBitmap(canvas, w, h, customBitmap, background)
        } else {
            val template = BackgroundTemplate.fromId(background.templateId)
            drawVectorTemplate(canvas, w, h, template)
        }

        canvas.restore()
        canvas.restoreToCount(saveLayerCount)
    }

    private fun drawCustomBitmap(
        canvas: Canvas,
        w: Float,
        h: Float,
        bitmap: Bitmap,
        bg: SceneBackground
    ) {
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val cLeft = bg.cropLeft.coerceIn(0f, 0.9f)
        val cTop = bg.cropTop.coerceIn(0f, 0.9f)
        val cRight = bg.cropRight.coerceIn(cLeft + 0.1f, 1f)
        val cBottom = bg.cropBottom.coerceIn(cTop + 0.1f, 1f)

        val srcRect = Rect(
            (cLeft * bw).toInt(),
            (cTop * bh).toInt(),
            (cRight * bw).toInt().coerceAtLeast(1),
            (cBottom * bh).toInt().coerceAtLeast(1)
        )
        val srcW = srcRect.width().toFloat().coerceAtLeast(1f)
        val srcH = srcRect.height().toFloat().coerceAtLeast(1f)
        val srcAspect = srcW / srcH
        val dstAspect = w / h

        val dstRect = when (bg.fitMode) {
            BackgroundFitMode.STRETCH -> RectF(0f, 0f, w, h)
            BackgroundFitMode.CONTAIN -> {
                if (srcAspect > dstAspect) {
                    val drawH = w / srcAspect
                    val top = (h - drawH) * 0.5f
                    RectF(0f, top, w, top + drawH)
                } else {
                    val drawW = h * srcAspect
                    val left = (w - drawW) * 0.5f
                    RectF(left, 0f, left + drawW, h)
                }
            }
            BackgroundFitMode.COVER -> {
                if (srcAspect > dstAspect) {
                    val drawW = h * srcAspect
                    val left = (w - drawW) * 0.5f
                    RectF(left, 0f, left + drawW, h)
                } else {
                    val drawH = w / srcAspect
                    val top = (h - drawH) * 0.5f
                    RectF(0f, top, w, top + drawH)
                }
            }
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, srcRect, dstRect, paint)
    }

    private fun drawVectorTemplate(
        canvas: Canvas,
        w: Float,
        h: Float,
        template: BackgroundTemplate
    ) {
        inkStroke.strokeWidth = max(1.6f, w * 0.0022f)
        when (template) {
            BackgroundTemplate.BEDROOM -> drawBedroom(canvas, w, h)
            BackgroundTemplate.LIVING_ROOM -> drawLivingRoom(canvas, w, h)
            BackgroundTemplate.SCHOOL -> drawSchool(canvas, w, h)
            BackgroundTemplate.CLASSROOM -> drawClassroom(canvas, w, h)
            BackgroundTemplate.STREET -> drawCityStreet(canvas, w, h)
            BackgroundTemplate.PARK -> drawPark(canvas, w, h)
            BackgroundTemplate.GARDEN -> drawGarden(canvas, w, h)
            BackgroundTemplate.OFFICE -> drawOffice(canvas, w, h)
            BackgroundTemplate.CITY -> drawCitySkyline(canvas, w, h)
            BackgroundTemplate.STUDIO -> drawPlainStudio(canvas, w, h)
            BackgroundTemplate.CAFE -> drawCafe(canvas, w, h)
        }
    }

    private fun fillRect(
        canvas: Canvas,
        l: Float, t: Float, r: Float, b: Float,
        hex: String,
        outline: Boolean = true
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(hex) }
        canvas.drawRect(l, t, r, b, p)
        if (outline) canvas.drawRect(l, t, r, b, inkStroke)
    }

    private fun fillRoundRect(
        canvas: Canvas,
        l: Float, t: Float, r: Float, b: Float,
        rx: Float,
        hex: String,
        outline: Boolean = true
    ) {
        val rect = RectF(l, t, r, b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(hex) }
        canvas.drawRoundRect(rect, rx, rx, p)
        if (outline) canvas.drawRoundRect(rect, rx, rx, inkStroke)
    }

    private fun drawBedroom(canvas: Canvas, w: Float, h: Float) {
        // Warm lavender-peach bedroom wall
        val wallPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.78f, Color.parseColor("#EDE7F6"), Color.parseColor("#D8CEF0"), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h * 0.78f, wallPaint)
        // Baseboard & wood floor
        fillRect(canvas, 0f, h * 0.74f, w, h * 0.78f, "#F5F2FB")
        fillRect(canvas, 0f, h * 0.78f, w, h, "#C7986B", outline = false)
        // Floor plank lines
        val plankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A5784E")
            strokeWidth = max(1.2f, h * 0.0025f)
        }
        canvas.drawLine(0f, h * 0.78f, w, h * 0.78f, inkStroke)
        for (i in 1..4) {
            val py = h * (0.78f + i * 0.05f)
            canvas.drawLine(0f, py, w, py, plankPaint)
        }
        // Cozy rug
        val rugPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF8FA3") }
        canvas.drawOval(RectF(w * 0.25f, h * 0.81f, w * 0.78f, h * 0.96f), rugPaint)
        canvas.drawOval(RectF(w * 0.25f, h * 0.81f, w * 0.78f, h * 0.96f), inkStroke)

        // Window with sky & clouds
        fillRoundRect(canvas, w * 0.08f, h * 0.12f, w * 0.34f, h * 0.50f, w * 0.01f, "#FFFFFF")
        fillRect(canvas, w * 0.10f, h * 0.14f, w * 0.32f, h * 0.48f, "#8EE3FF")
        val cloudP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(w * 0.17f, h * 0.27f, w * 0.03f, cloudP)
        canvas.drawCircle(w * 0.20f, h * 0.25f, w * 0.035f, cloudP)
        canvas.drawCircle(w * 0.24f, h * 0.27f, w * 0.028f, cloudP)
        canvas.drawLine(w * 0.21f, h * 0.14f, w * 0.21f, h * 0.48f, inkStroke)
        canvas.drawLine(w * 0.10f, h * 0.31f, w * 0.32f, h * 0.31f, inkStroke)

        // Framed poster
        fillRoundRect(canvas, w * 0.42f, h * 0.16f, w * 0.56f, h * 0.36f, w * 0.008f, "#FFE082")
        fillRoundRect(canvas, w * 0.44f, h * 0.185f, w * 0.54f, h * 0.335f, w * 0.004f, "#7C5CFF")

        // Modern Bed on the right
        fillRoundRect(canvas, w * 0.58f, h * 0.46f, w * 0.94f, h * 0.68f, w * 0.015f, "#5C4B8A")
        fillRoundRect(canvas, w * 0.61f, h * 0.50f, w * 0.75f, h * 0.60f, w * 0.012f, "#FFFFFF")
        fillRoundRect(canvas, w * 0.77f, h * 0.50f, w * 0.91f, h * 0.60f, w * 0.012f, "#FFFFFF")
        fillRoundRect(canvas, w * 0.56f, h * 0.58f, w * 0.96f, h * 0.79f, w * 0.015f, "#7C5CFF")
        fillRoundRect(canvas, w * 0.56f, h * 0.72f, w * 0.96f, h * 0.80f, w * 0.008f, "#4A3A70")

        // Nightstand + Lamp
        fillRoundRect(canvas, w * 0.42f, h * 0.62f, w * 0.53f, h * 0.79f, w * 0.008f, "#D4A373")
        fillRoundRect(canvas, w * 0.455f, h * 0.55f, w * 0.495f, h * 0.62f, w * 0.004f, "#2EC4B6")
        val shadePath = Path().apply {
            moveTo(w * 0.435f, h * 0.55f)
            lineTo(w * 0.515f, h * 0.55f)
            lineTo(w * 0.498f, h * 0.46f)
            lineTo(w * 0.452f, h * 0.46f)
            close()
        }
        canvas.drawPath(shadePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFD166") })
        canvas.drawPath(shadePath, inkStroke)
    }

    private fun drawLivingRoom(canvas: Canvas, w: Float, h: Float) {
        val wallPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.76f, Color.parseColor("#FFF3E0"), Color.parseColor("#FFE0B2"), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h * 0.76f, wallPaint)
        fillRect(canvas, 0f, h * 0.76f, w, h, "#9E6B47", outline = false)
        canvas.drawLine(0f, h * 0.76f, w, h * 0.76f, inkStroke)

        // Large window
        fillRoundRect(canvas, w * 0.62f, h * 0.10f, w * 0.90f, h * 0.50f, w * 0.01f, "#FFFFFF")
        fillRect(canvas, w * 0.64f, h * 0.12f, w * 0.88f, h * 0.48f, "#7BDFF2")
        fillRoundRect(canvas, w * 0.59f, h * 0.09f, w * 0.64f, h * 0.56f, w * 0.008f, "#FF758F")
        fillRoundRect(canvas, w * 0.88f, h * 0.09f, w * 0.93f, h * 0.56f, w * 0.008f, "#FF758F")

        // Wall art trio
        fillRoundRect(canvas, w * 0.16f, h * 0.14f, w * 0.26f, h * 0.34f, w * 0.006f, "#2EC4B6")
        fillRoundRect(canvas, w * 0.29f, h * 0.14f, w * 0.39f, h * 0.34f, w * 0.006f, "#FFBF69")
        fillRoundRect(canvas, w * 0.42f, h * 0.14f, w * 0.52f, h * 0.34f, w * 0.006f, "#FF5E8A")

        // Cozy teal sofa
        fillRoundRect(canvas, w * 0.14f, h * 0.49f, w * 0.58f, h * 0.72f, w * 0.025f, "#2A9D8F")
        fillRoundRect(canvas, w * 0.12f, h * 0.56f, w * 0.18f, h * 0.78f, w * 0.018f, "#21867A")
        fillRoundRect(canvas, w * 0.54f, h * 0.56f, w * 0.60f, h * 0.78f, w * 0.018f, "#21867A")
        fillRoundRect(canvas, w * 0.17f, h * 0.64f, w * 0.55f, h * 0.77f, w * 0.012f, "#38B6A6")
        // Cushions
        fillRoundRect(canvas, w * 0.20f, h * 0.53f, w * 0.28f, h * 0.64f, w * 0.012f, "#FFD166")
        fillRoundRect(canvas, w * 0.44f, h * 0.53f, w * 0.52f, h * 0.64f, w * 0.012f, "#FF6B6B")

        // Potted plant
        fillRoundRect(canvas, w * 0.74f, h * 0.65f, w * 0.83f, h * 0.78f, w * 0.008f, "#E76F51")
        val leafP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#43AA8B") }
        canvas.drawOval(RectF(w * 0.71f, h * 0.48f, w * 0.79f, h * 0.66f), leafP)
        canvas.drawOval(RectF(w * 0.78f, h * 0.46f, w * 0.86f, h * 0.65f), leafP)
        canvas.drawOval(RectF(w * 0.745f, h * 0.41f, w * 0.825f, h * 0.63f), leafP)
    }

    private fun drawClassroom(canvas: Canvas, w: Float, h: Float) {
        fillRect(canvas, 0f, 0f, w, h * 0.76f, "#FFF8E7", outline = false)
        fillRect(canvas, 0f, h * 0.76f, w, h, "#D7B38C", outline = false)
        canvas.drawLine(0f, h * 0.76f, w, h * 0.76f, inkStroke)

        // Chalkboard
        fillRoundRect(canvas, w * 0.22f, h * 0.12f, w * 0.78f, h * 0.50f, w * 0.01f, "#C68B59")
        fillRect(canvas, w * 0.24f, h * 0.145f, w * 0.76f, h * 0.475f, "#1E5631")
        val chalkP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E8F5E9")
            textSize = h * 0.055f
            strokeWidth = 2f
        }
        canvas.drawText("A + B = FUN!", w * 0.36f, h * 0.29f, chalkP)
        canvas.drawLine(w * 0.34f, h * 0.33f, w * 0.64f, h * 0.33f, chalkP)

        // Wall Clock
        val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(w * 0.12f, h * 0.22f, w * 0.045f, clockPaint)
        canvas.drawCircle(w * 0.12f, h * 0.22f, w * 0.045f, inkStroke)
        canvas.drawLine(w * 0.12f, h * 0.22f, w * 0.12f, h * 0.185f, inkStroke)
        canvas.drawLine(w * 0.12f, h * 0.22f, w * 0.145f, h * 0.22f, inkStroke)

        // Desks
        for (dx in listOf(0.14f, 0.44f, 0.72f)) {
            fillRoundRect(canvas, w * dx, h * 0.62f, w * (dx + 0.18f), h * 0.67f, w * 0.008f, "#E09F3E")
            fillRect(canvas, w * (dx + 0.02f), h * 0.67f, w * (dx + 0.04f), h * 0.81f, "#5C677D")
            fillRect(canvas, w * (dx + 0.14f), h * 0.67f, w * (dx + 0.16f), h * 0.81f, "#5C677D")
        }
    }

    private fun drawCityStreet(canvas: Canvas, w: Float, h: Float) {
        val sky = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.72f, Color.parseColor("#4EA8DE"), Color.parseColor("#BDE0FE"), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h * 0.72f, sky)

        // Distant skyline silhouettes
        val buildings = listOf(
            Triple(0.02f, 0.22f, "#5E60CE"),
            Triple(0.16f, 0.14f, "#7400B8"),
            Triple(0.32f, 0.26f, "#48BFE3"),
            Triple(0.49f, 0.12f, "#5390D9"),
            Triple(0.67f, 0.20f, "#6930C3"),
            Triple(0.83f, 0.17f, "#4EA8DE")
        )
        buildings.forEachIndexed { idx, (bx, by, hex) ->
            val bw = 0.16f
            fillRect(canvas, w * bx, h * by, w * (bx + bw), h * 0.72f, hex)
            // Windows
            val winP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF3B0") }
            var wy = by + 0.04f
            while (wy < 0.66f) {
                for (col in 0..2) {
                    val wx = bx + 0.025f + col * 0.042f
                    canvas.drawRect(w * wx, h * wy, w * (wx + 0.026f), h * (wy + 0.035f), winP)
                }
                wy += 0.07f
            }
        }

        // Sidewalk & Asphalt Road
        fillRect(canvas, 0f, h * 0.70f, w, h * 0.80f, "#CBD5E1")
        fillRect(canvas, 0f, h * 0.80f, w, h, "#334155", outline = false)
        // Road dashed stripe
        val stripeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBBF24") }
        for (i in 0..7) {
            val sx = i * 0.14f + 0.02f
            canvas.drawRect(w * sx, h * 0.89f, w * (sx + 0.08f), h * 0.915f, stripeP)
        }
        // Street lamp
        fillRect(canvas, w * 0.89f, h * 0.34f, w * 0.905f, h * 0.72f, "#1E293B")
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE68A") }
        canvas.drawCircle(w * 0.897f, h * 0.34f, w * 0.022f, glow)
        canvas.drawCircle(w * 0.897f, h * 0.34f, w * 0.022f, inkStroke)
    }

    private fun drawPark(canvas: Canvas, w: Float, h: Float) {
        val sky = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.72f, Color.parseColor("#64DFDF"), Color.parseColor("#D9F99D"), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h * 0.72f, sky)

        // Sun
        val sunP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFD166") }
        canvas.drawCircle(w * 0.84f, h * 0.18f, w * 0.055f, sunP)
        canvas.drawCircle(w * 0.84f, h * 0.18f, w * 0.055f, inkStroke)

        // Clouds
        drawCloud(canvas, w * 0.18f, h * 0.18f, w * 0.05f)
        drawCloud(canvas, w * 0.52f, h * 0.14f, w * 0.045f)

        // Rolling hills
        val hillBack = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#70E000") }
        canvas.drawOval(RectF(-w * 0.1f, h * 0.54f, w * 0.65f, h * 0.95f), hillBack)
        canvas.drawOval(RectF(w * 0.40f, h * 0.56f, w * 1.15f, h * 0.96f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38B000") })

        // Park grass & walkway
        fillRect(canvas, 0f, h * 0.74f, w, h, "#52B788", outline = false)
        fillRect(canvas, 0f, h * 0.82f, w, h * 0.95f, "#E9D8A6")

        // Cartoon Trees
        drawTree(canvas, w * 0.15f, h * 0.54f, w, h)
        drawTree(canvas, w * 0.86f, h * 0.53f, w, h)

        // Park Bench
        fillRoundRect(canvas, w * 0.36f, h * 0.63f, w * 0.64f, h * 0.70f, w * 0.008f, "#BC6C25")
        fillRoundRect(canvas, w * 0.34f, h * 0.71f, w * 0.66f, h * 0.75f, w * 0.006f, "#DDA15E")
        fillRect(canvas, w * 0.38f, h * 0.75f, w * 0.40f, h * 0.82f, "#283618")
        fillRect(canvas, w * 0.60f, h * 0.75f, w * 0.62f, h * 0.82f, "#283618")
    }

    private fun drawCloud(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(cx - r * 0.7f, cy + r * 0.1f, r * 0.65f, p)
        canvas.drawCircle(cx, cy - r * 0.15f, r * 0.85f, p)
        canvas.drawCircle(cx + r * 0.75f, cy + r * 0.1f, r * 0.65f, p)
    }

    private fun drawTree(canvas: Canvas, cx: Float, baseY: Float, w: Float, h: Float) {
        fillRect(canvas, cx - w * 0.018f, baseY, cx + w * 0.018f, baseY + h * 0.21f, "#7F4F24")
        val canopy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2D6A4F") }
        val canopyHi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#40916C") }
        canvas.drawCircle(cx - w * 0.04f, baseY - h * 0.03f, w * 0.055f, canopy)
        canvas.drawCircle(cx + w * 0.04f, baseY - h * 0.03f, w * 0.055f, canopy)
        canvas.drawCircle(cx, baseY - h * 0.09f, w * 0.068f, canopyHi)
        canvas.drawCircle(cx, baseY - h * 0.09f, w * 0.068f, inkStroke)
    }

    private fun drawCafe(canvas: Canvas, w: Float, h: Float) {
        val wall = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.78f, Color.parseColor("#FDE2C8"), Color.parseColor("#F3C59F"), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h * 0.78f, wall)
        fillRect(canvas, 0f, h * 0.78f, w, h, "#8D5B4C", outline = false)
        canvas.drawLine(0f, h * 0.78f, w, h * 0.78f, inkStroke)

        // Cafe Window
        fillRoundRect(canvas, w * 0.07f, h * 0.12f, w * 0.34f, h * 0.56f, w * 0.01f, "#4A2C2A")
        fillRect(canvas, w * 0.085f, h * 0.14f, w * 0.325f, h * 0.54f, "#A8DADC")
        // Awning stripes
        for (i in 0..5) {
            val sx = 0.07f + i * 0.045f
            val col = if (i % 2 == 0) "#E63946" else "#F1FAEE"
            fillRect(canvas, w * sx, h * 0.12f, w * (sx + 0.045f), h * 0.21f, col)
        }

        // Menu Chalkboard
        fillRoundRect(canvas, w * 0.42f, h * 0.12f, w * 0.66f, h * 0.42f, w * 0.01f, "#582F0E")
        fillRect(canvas, w * 0.435f, h * 0.14f, w * 0.645f, h * 0.40f, "#2B2D42")
        val menuText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFD166")
            textSize = h * 0.045f
        }
        canvas.drawText("CAFE MENU", w * 0.465f, h * 0.23f, menuText)
        val itemText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = h * 0.032f
        }
        canvas.drawText("• Latte  • Mocha", w * 0.46f, h * 0.30f, itemText)
        canvas.drawText("• Croissant", w * 0.46f, h * 0.35f, itemText)

        // Coffee Counter
        fillRoundRect(canvas, w * 0.68f, h * 0.54f, w * 0.96f, h * 0.78f, w * 0.01f, "#6F4E37")
        fillRoundRect(canvas, w * 0.67f, h * 0.52f, w * 0.97f, h * 0.56f, w * 0.006f, "#EDE0D4")
        // Espresso machine
        fillRoundRect(canvas, w * 0.76f, h * 0.39f, w * 0.90f, h * 0.52f, w * 0.01f, "#ADB5BD")

        // Pendant lamps
        for (lx in listOf(0.24f, 0.54f, 0.82f)) {
            canvas.drawLine(w * lx, 0f, w * lx, h * 0.09f, inkStroke)
            canvas.drawArc(RectF(w * (lx - 0.035f), h * 0.08f, w * (lx + 0.035f), h * 0.15f), 180f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFB703") })
        }
    }

    private fun drawOffice(canvas: Canvas, w: Float, h: Float) {
        fillRect(canvas, 0f, 0f, w, h * 0.76f, "#E2E8F0", outline = false)
        fillRect(canvas, 0f, h * 0.76f, w, h, "#64748B", outline = false)
        canvas.drawLine(0f, h * 0.76f, w, h * 0.76f, inkStroke)

        // Panoramic glass window
        fillRoundRect(canvas, w * 0.10f, h * 0.08f, w * 0.62f, h * 0.54f, w * 0.008f, "#334155")
        fillRect(canvas, w * 0.115f, h * 0.10f, w * 0.605f, h * 0.52f, "#93C5FD")
        fillRect(canvas, w * 0.16f, h * 0.28f, w * 0.25f, h * 0.52f, "#64748B")
        fillRect(canvas, w * 0.29f, h * 0.20f, w * 0.40f, h * 0.52f, "#475569")
        fillRect(canvas, w * 0.44f, h * 0.32f, w * 0.54f, h * 0.52f, "#64748B")

        // Office Desk & Monitor
        fillRoundRect(canvas, w * 0.64f, h * 0.62f, w * 0.94f, h * 0.66f, w * 0.006f, "#CBD5E1")
        fillRect(canvas, w * 0.66f, h * 0.66f, w * 0.68f, h * 0.78f, "#334155")
        fillRect(canvas, w * 0.90f, h * 0.66f, w * 0.92f, h * 0.78f, "#334155")
        // Monitor
        fillRoundRect(canvas, w * 0.72f, h * 0.44f, w * 0.88f, h * 0.58f, w * 0.008f, "#1E293B")
        fillRect(canvas, w * 0.73f, h * 0.455f, w * 0.87f, h * 0.565f, "#38BDF8")
        fillRect(canvas, w * 0.785f, h * 0.58f, w * 0.815f, h * 0.62f, "#475569")
    }

    private fun drawPlainStudio(canvas: Canvas, w: Float, h: Float) {
        val bg = Paint().apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.42f, w * 0.68f,
                Color.parseColor("#3B4268"),
                Color.parseColor("#181B2C"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bg)

        // Studio cyclorama floor horizon highlight
        val floor = Paint().apply {
            shader = LinearGradient(0f, h * 0.75f, 0f, h, Color.parseColor("#252A44"), Color.parseColor("#131624"), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, h * 0.76f, w, h, floor)
        val spotlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(40, 124, 92, 255)
        }
        canvas.drawOval(RectF(w * 0.16f, h * 0.79f, w * 0.84f, h * 0.94f), spotlight)
    }

    private fun drawSchool(canvas: Canvas, w: Float, h: Float) {
        // School hallway walls & tiled floor
        fillRect(canvas, 0f, 0f, w, h * 0.76f, "#FFF5D6", outline = false)
        fillRect(canvas, 0f, h * 0.48f, w, h * 0.76f, "#94A3B8", outline = false)
        fillRect(canvas, 0f, h * 0.76f, w, h, "#CBD5E1", outline = false)
        canvas.drawLine(0f, h * 0.76f, w, h * 0.76f, inkStroke)

        // Row of colorful school lockers on left & right
        for (i in 0..3) {
            val lx = 0.04f + i * 0.075f
            fillRoundRect(canvas, w * lx, h * 0.24f, w * (lx + 0.07f), h * 0.75f, w * 0.004f, "#3B82F6")
            fillRect(canvas, w * (lx + 0.015f), h * 0.28f, w * (lx + 0.055f), h * 0.34f, "#1D4ED8")
        }
        for (i in 0..2) {
            val rx = 0.73f + i * 0.078f
            fillRoundRect(canvas, w * rx, h * 0.24f, w * (rx + 0.07f), h * 0.75f, w * 0.004f, "#3B82F6")
            fillRect(canvas, w * (rx + 0.015f), h * 0.28f, w * (rx + 0.055f), h * 0.34f, "#1D4ED8")
        }

        // Central double school doors + "SCHOOL" banner
        fillRoundRect(canvas, w * 0.38f, h * 0.10f, w * 0.65f, h * 0.19f, w * 0.008f, "#EF4444")
        val bannerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = h * 0.048f
        }
        canvas.drawText("HIGH SCHOOL", w * 0.42f, h * 0.165f, bannerText)

        fillRoundRect(canvas, w * 0.40f, h * 0.24f, w * 0.515f, h * 0.76f, w * 0.006f, "#B45309")
        fillRoundRect(canvas, w * 0.525f, h * 0.24f, w * 0.64f, h * 0.76f, w * 0.006f, "#B45309")
        fillRect(canvas, w * 0.425f, h * 0.29f, w * 0.49f, h * 0.49f, "#93C5FD")
        fillRect(canvas, w * 0.55f, h * 0.29f, w * 0.615f, h * 0.49f, "#93C5FD")
    }

    private fun drawGarden(canvas: Canvas, w: Float, h: Float) {
        val sky = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.68f, Color.parseColor("#72EFDD"), Color.parseColor("#E0F2FE"), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h * 0.68f, sky)
        drawCloud(canvas, w * 0.24f, h * 0.16f, w * 0.045f)
        drawCloud(canvas, w * 0.72f, h * 0.14f, w * 0.052f)

        // Lush hedges
        val hedgeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2D6A4F") }
        for (i in 0..8) {
            canvas.drawCircle(w * (0.06f + i * 0.115f), h * 0.61f, w * 0.085f, hedgeP)
        }

        // White picket fence
        fillRect(canvas, 0f, h * 0.58f, w, h * 0.61f, "#FFFFFF")
        fillRect(canvas, 0f, h * 0.67f, w, h * 0.70f, "#FFFFFF")
        for (i in 0..14) {
            val fx = 0.02f + i * 0.068f
            fillRoundRect(canvas, w * fx, h * 0.52f, w * (fx + 0.032f), h * 0.74f, w * 0.006f, "#FFFFFF")
        }

        // Lawn & winding stone path
        fillRect(canvas, 0f, h * 0.72f, w, h, "#40916C", outline = false)
        val pathPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E9D8A6") }
        val gardenPath = Path().apply {
            moveTo(w * 0.36f, h * 0.72f)
            quadTo(w * 0.46f, h * 0.85f, w * 0.30f, h)
            lineTo(w * 0.70f, h)
            quadTo(w * 0.58f, h * 0.85f, w * 0.62f, h * 0.72f)
            close()
        }
        canvas.drawPath(gardenPath, pathPaint)
        canvas.drawPath(gardenPath, inkStroke)

        // Blooming colorful flowers
        val flowerColors = listOf("#FF5E8A", "#FBBF24", "#A855F7", "#FB7185", "#38BDF8")
        val spots = listOf(0.08f, 0.16f, 0.25f, 0.76f, 0.84f, 0.92f)
        spots.forEachIndexed { idx, fx ->
            val fy = if (idx % 2 == 0) h * 0.81f else h * 0.88f
            val petalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(flowerColors[idx % flowerColors.size])
            }
            val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047") }
            canvas.drawCircle(w * fx - w * 0.012f, fy, w * 0.013f, petalPaint)
            canvas.drawCircle(w * fx + w * 0.012f, fy, w * 0.013f, petalPaint)
            canvas.drawCircle(w * fx, fy - w * 0.012f, w * 0.013f, petalPaint)
            canvas.drawCircle(w * fx, fy + w * 0.012f, w * 0.013f, petalPaint)
            canvas.drawCircle(w * fx, fy, w * 0.010f, centerPaint)
        }
    }

    private fun drawCitySkyline(canvas: Canvas, w: Float, h: Float) {
        // Golden sunset / twilight downtown skyline
        val sky = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.76f, Color.parseColor("#312E81"), Color.parseColor("#F472B6"), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h * 0.76f, sky)

        // Glowing moon / setting sun
        val sunP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE68A") }
        canvas.drawCircle(w * 0.78f, h * 0.22f, w * 0.06f, sunP)

        // Tall downtown towers
        val towers = listOf(
            Triple(0.03f, 0.18f, "#1E1B4B"),
            Triple(0.15f, 0.09f, "#312E81"),
            Triple(0.28f, 0.24f, "#1E293B"),
            Triple(0.41f, 0.07f, "#3730A3"),
            Triple(0.55f, 0.16f, "#1E1B4B"),
            Triple(0.69f, 0.21f, "#312E81"),
            Triple(0.83f, 0.12f, "#1E293B")
        )
        towers.forEach { (tx, ty, hex) ->
            fillRect(canvas, w * tx, h * ty, w * (tx + 0.14f), h * 0.76f, hex)
            val litWin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047") }
            var wy = ty + 0.04f
            while (wy < 0.70f) {
                for (c in 0..2) {
                    val wx = tx + 0.02f + c * 0.036f
                    canvas.drawRect(w * wx, h * wy, w * (wx + 0.022f), h * (wy + 0.03f), litWin)
                }
                wy += 0.065f
            }
        }

        // Downtown plaza terrace
        fillRect(canvas, 0f, h * 0.76f, w, h, "#475569", outline = false)
        fillRect(canvas, 0f, h * 0.76f, w, h * 0.80f, "#94A3B8")
    }
}
