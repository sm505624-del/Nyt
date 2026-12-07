package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.CharacterTemplate
import com.example.model.SceneCharacter
import kotlin.math.max
import kotlin.math.min

data class CharacterPalette(
    val skin: Int,
    val skinShadow: Int,
    val hair: Int,
    val hairHighlight: Int,
    val shirt: Int,
    val shirtAccent: Int,
    val pants: Int,
    val shoes: Int,
    val iris: Int,
    val blush: Int
)

object CharacterRenderer {

    private val outlineColor = Color.parseColor("#1D192B")

    fun paletteFor(template: CharacterTemplate): CharacterPalette = when (template) {
        CharacterTemplate.LEO -> CharacterPalette(
            skin = Color.parseColor("#FAD4B8"),
            skinShadow = Color.parseColor("#E9B896"),
            hair = Color.parseColor("#1E1E2E"),
            hairHighlight = Color.parseColor("#434663"),
            shirt = Color.parseColor("#FF6B57"),
            shirtAccent = Color.parseColor("#FFD166"),
            pants = Color.parseColor("#334D73"),
            shoes = Color.parseColor("#FFFFFF"),
            iris = Color.parseColor("#3B281E"),
            blush = Color.parseColor("#FF8FA3")
        )
        CharacterTemplate.MAYA -> CharacterPalette(
            skin = Color.parseColor("#F5C6A5"),
            skinShadow = Color.parseColor("#E0A780"),
            hair = Color.parseColor("#2E1D3B"),
            hairHighlight = Color.parseColor("#6A4C82"),
            shirt = Color.parseColor("#7C5CFF"),
            shirtAccent = Color.parseColor("#F472B6"),
            pants = Color.parseColor("#222940"),
            shoes = Color.parseColor("#FF5E8A"),
            iris = Color.parseColor("#4F46E5"),
            blush = Color.parseColor("#FF758F")
        )
        CharacterTemplate.BOBO -> CharacterPalette(
            skin = Color.parseColor("#FFE0BD"),
            skinShadow = Color.parseColor("#EBC094"),
            hair = Color.parseColor("#F97316"),
            hairHighlight = Color.parseColor("#FDBA74"),
            shirt = Color.parseColor("#22D3EE"),
            shirtAccent = Color.parseColor("#FBBF24"),
            pants = Color.parseColor("#0F766E"),
            shoes = Color.parseColor("#EF4444"),
            iris = Color.parseColor("#0369A1"),
            blush = Color.parseColor("#FB7185")
        )
        CharacterTemplate.ZARA -> CharacterPalette(
            skin = Color.parseColor("#D69E78"),
            skinShadow = Color.parseColor("#BA805A"),
            hair = Color.parseColor("#1A1726"),
            hairHighlight = Color.parseColor("#4C4369"),
            shirt = Color.parseColor("#FBBF24"),
            shirtAccent = Color.parseColor("#3B82F6"),
            pants = Color.parseColor("#1E293B"),
            shoes = Color.parseColor("#22D3EE"),
            iris = Color.parseColor("#422006"),
            blush = Color.parseColor("#F43F5E")
        )
    }

    /**
     * Returns the base reference height (in canvas pixels) for scale=1.0 character.
     */
    fun baseCharacterHeight(canvasHeight: Float): Float = canvasHeight * 0.54f

    /**
     * Returns unrotated bounding box [left, top, right, bottom] in canvas pixels around (cx, cy).
     * Origin of character is bottom-center (feet/ground).
     */
    fun getCharacterBoundsPx(
        character: SceneCharacter,
        canvasWidth: Float,
        canvasHeight: Float
    ): RectF {
        val baseH = baseCharacterHeight(canvasHeight) * character.scale
        val baseW = baseH * 0.56f
        val cx = character.x * canvasWidth
        val footY = character.y * canvasHeight
        return RectF(
            cx - baseW * 0.5f,
            footY - baseH,
            cx + baseW * 0.5f,
            footY
        )
    }

    fun drawCharacter(
        canvas: Canvas,
        canvasWidth: Float,
        canvasHeight: Float,
        character: SceneCharacter,
        pose: CharacterPose,
        bitmapLoader: (String) -> Bitmap?
    ) {
        val cx = character.x * canvasWidth
        val footY = character.y * canvasHeight
        val baseH = baseCharacterHeight(canvasHeight)
        // Unit scale relative to a 320-unit rig coordinate system (foot at y=0, head top around y=-320)
        val unit = (baseH / 320f) * character.scale

        canvas.save()
        canvas.translate(cx, footY)

        // Ground shadow (stays on floor even if character jumps!)
        val shadowAlpha = (90f * (1f - (absOffset(pose.bodyOffsetY) / 140f)).coerceIn(0.35f, 1f)).toInt()
        val shadowScale = (1f - (absOffset(pose.bodyOffsetY) / 260f)).coerceIn(0.55f, 1f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(shadowAlpha, 14, 16, 28)
        }
        canvas.drawOval(
            RectF(-56f * unit * shadowScale, -10f * unit, 56f * unit * shadowScale, 12f * unit),
            shadowPaint
        )

        // Character rotation around center of body
        val pivotY = -160f * unit
        canvas.translate(0f, pivotY)
        canvas.rotate(character.rotationDeg)
        if (character.flipX) {
            canvas.scale(-1f, 1f)
        }
        canvas.translate(0f, -pivotY)

        if (character.isCustomImage) {
            drawCustomCharacterImage(canvas, unit, character, pose, bitmapLoader)
            canvas.restore()
            return
        }

        // Apply jump / bounce / body translation
        canvas.translate(pose.bodyOffsetX * unit, pose.bodyOffsetY * unit)

        val template = CharacterTemplate.fromId(character.templateId)
        val palette = paletteFor(template)
        val strokeW = max(2.2f, 3.6f * unit)
        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = outlineColor
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val hipY = -114f * unit + pose.hipsDropY * unit
        val shoulderY = hipY - 82f * unit

        // 1. Back Arm (Left arm in character space when facing right)
        drawArm(
            canvas = canvas,
            unit = unit,
            shoulderX = 24f * unit,
            shoulderY = shoulderY + 6f * unit,
            shoulderDeg = pose.leftShoulderDeg,
            elbowDeg = pose.leftElbowDeg,
            palette = palette,
            outlinePaint = outlinePaint,
            isBack = true
        )

        // 2. Back Leg (Left leg)
        drawLeg(
            canvas = canvas,
            unit = unit,
            hipX = 16f * unit,
            hipY = hipY,
            hipDeg = pose.leftHipDeg,
            kneeDeg = pose.leftKneeDeg,
            palette = palette,
            outlinePaint = outlinePaint,
            isBack = true
        )

        // 3. Front Leg (Right leg)
        drawLeg(
            canvas = canvas,
            unit = unit,
            hipX = -15f * unit,
            hipY = hipY,
            hipDeg = pose.rightHipDeg,
            kneeDeg = pose.rightKneeDeg,
            palette = palette,
            outlinePaint = outlinePaint,
            isBack = false
        )

        // 4. Torso + Clothing (rotates around hips)
        canvas.save()
        canvas.translate(0f, hipY)
        canvas.rotate(pose.torsoLeanDeg)
        drawTorso(canvas, unit, template, palette, outlinePaint)

        // 5. Neck & Head (attached to top of torso)
        canvas.save()
        canvas.translate(pose.headTurnX * unit * 0.25f, -92f * unit + pose.headBobY * unit)
        canvas.rotate(pose.headTiltDeg)
        drawHead(canvas, unit, template, palette, pose, outlinePaint)
        canvas.restore()

        // 6. Front Arm (Right arm)
        drawArm(
            canvas = canvas,
            unit = unit,
            shoulderX = -26f * unit,
            shoulderY = -78f * unit,
            shoulderDeg = pose.rightShoulderDeg,
            elbowDeg = pose.rightElbowDeg,
            palette = palette,
            outlinePaint = outlinePaint,
            isBack = false
        )

        canvas.restore() // end torso
        canvas.restore() // end character
    }

    private fun absOffset(v: Float): Float = if (v < 0f) -v else v

    private fun drawCustomCharacterImage(
        canvas: Canvas,
        unit: Float,
        character: SceneCharacter,
        pose: CharacterPose,
        bitmapLoader: (String) -> Bitmap?
    ) {
        val bmp = character.customImagePath?.let { bitmapLoader(it) }
        val maxW = 190f * unit
        val maxH = 310f * unit
        canvas.save()
        canvas.translate(pose.bodyOffsetX * unit, pose.bodyOffsetY * unit * 0.6f)
        if (bmp != null && !bmp.isRecycled) {
            val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
            var drawW = maxH * aspect
            var drawH = maxH
            if (drawW > maxW) {
                drawW = maxW
                drawH = maxW / aspect
            }
            val dst = RectF(-drawW * 0.5f, -drawH, drawW * 0.5f, 0f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(bmp, null, dst, p)
        } else {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#334155") }
            canvas.drawRoundRect(RectF(-65f * unit, -260f * unit, 65f * unit, 0f), 16f * unit, 16f * unit, p)
        }
        canvas.restore()
    }

    private fun drawLeg(
        canvas: Canvas,
        unit: Float,
        hipX: Float,
        hipY: Float,
        hipDeg: Float,
        kneeDeg: Float,
        palette: CharacterPalette,
        outlinePaint: Paint,
        isBack: Boolean
    ) {
        val pantColor = if (isBack) darken(palette.pants, 0.85f) else palette.pants
        val pantPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pantColor }
        val shoePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.shoes }
        val solePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1") }

        canvas.save()
        canvas.translate(hipX, hipY)
        canvas.rotate(hipDeg)

        // Thigh
        val thighLen = 52f * unit
        val legW = 14.5f * unit
        val thighRect = RectF(-legW, -6f * unit, legW, thighLen + 6f * unit)
        canvas.drawRoundRect(thighRect, legW, legW, pantPaint)
        canvas.drawRoundRect(thighRect, legW, legW, outlinePaint)

        // Shin + Shoe at knee
        canvas.translate(0f, thighLen)
        canvas.rotate(kneeDeg)
        val shinLen = 50f * unit
        val shinRect = RectF(-legW * 0.88f, -4f * unit, legW * 0.88f, shinLen)
        canvas.drawRoundRect(shinRect, legW * 0.88f, legW * 0.88f, pantPaint)
        canvas.drawRoundRect(shinRect, legW * 0.88f, legW * 0.88f, outlinePaint)

        // Sneaker / Shoe
        val shoeTop = shinLen - 4f * unit
        val shoeRect = RectF(-14f * unit, shoeTop, 28f * unit, shoeTop + 20f * unit)
        canvas.drawRoundRect(shoeRect, 10f * unit, 10f * unit, shoePaint)
        canvas.drawRoundRect(shoeRect, 10f * unit, 10f * unit, outlinePaint)
        val soleRect = RectF(-14f * unit, shoeTop + 13f * unit, 28f * unit, shoeTop + 20f * unit)
        canvas.drawRoundRect(soleRect, 4f * unit, 4f * unit, solePaint)
        canvas.drawRoundRect(soleRect, 4f * unit, 4f * unit, outlinePaint)

        canvas.restore()
    }

    private fun drawArm(
        canvas: Canvas,
        unit: Float,
        shoulderX: Float,
        shoulderY: Float,
        shoulderDeg: Float,
        elbowDeg: Float,
        palette: CharacterPalette,
        outlinePaint: Paint,
        isBack: Boolean
    ) {
        val sleeveColor = if (isBack) darken(palette.shirt, 0.84f) else palette.shirt
        val skinColor = if (isBack) palette.skinShadow else palette.skin
        val sleevePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sleeveColor }
        val skinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = skinColor }

        canvas.save()
        canvas.translate(shoulderX, shoulderY)
        canvas.rotate(shoulderDeg)

        val upperLen = 40f * unit
        val armW = 10.5f * unit
        // Upper sleeve
        val upperRect = RectF(-armW, -5f * unit, armW, upperLen + 4f * unit)
        canvas.drawRoundRect(upperRect, armW, armW, sleevePaint)
        canvas.drawRoundRect(upperRect, armW, armW, outlinePaint)

        // Forearm + Hand
        canvas.translate(0f, upperLen)
        canvas.rotate(elbowDeg)
        val foreLen = 36f * unit
        val foreRect = RectF(-armW * 0.85f, -4f * unit, armW * 0.85f, foreLen)
        canvas.drawRoundRect(foreRect, armW * 0.85f, armW * 0.85f, skinPaint)
        canvas.drawRoundRect(foreRect, armW * 0.85f, armW * 0.85f, outlinePaint)

        // Cartoon Hand (rounded palm + thumb)
        canvas.drawCircle(0f, foreLen + 5f * unit, 11.5f * unit, skinPaint)
        canvas.drawCircle(0f, foreLen + 5f * unit, 11.5f * unit, outlinePaint)
        canvas.drawCircle(9f * unit, foreLen + 2f * unit, 4.8f * unit, skinPaint)
        canvas.drawCircle(9f * unit, foreLen + 2f * unit, 4.8f * unit, outlinePaint)

        canvas.restore()
    }

    private fun drawTorso(
        canvas: Canvas,
        unit: Float,
        template: CharacterTemplate,
        palette: CharacterPalette,
        outlinePaint: Paint
    ) {
        val shirtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.shirt }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.shirtAccent }
        val pantsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.pants }

        // Pelvis / Shorts top
        val hipRect = RectF(-31f * unit, -14f * unit, 31f * unit, 14f * unit)
        canvas.drawRoundRect(hipRect, 12f * unit, 12f * unit, pantsPaint)
        canvas.drawRoundRect(hipRect, 12f * unit, 12f * unit, outlinePaint)

        // Main shirt body
        val torsoPath = Path().apply {
            moveTo(-29f * unit, -4f * unit)
            quadTo(-34f * unit, -48f * unit, -27f * unit, -86f * unit)
            lineTo(27f * unit, -86f * unit)
            quadTo(34f * unit, -48f * unit, 29f * unit, -4f * unit)
            close()
        }
        canvas.drawPath(torsoPath, shirtPaint)
        canvas.drawPath(torsoPath, outlinePaint)

        // Character-specific outfit flair
        when (template) {
            CharacterTemplate.LEO -> {
                // Hoodie front pocket & drawstrings
                val pocket = RectF(-19f * unit, -32f * unit, 19f * unit, -10f * unit)
                canvas.drawRoundRect(pocket, 6f * unit, 6f * unit, accentPaint)
                canvas.drawRoundRect(pocket, 6f * unit, 6f * unit, outlinePaint)
                canvas.drawLine(-8f * unit, -84f * unit, -8f * unit, -62f * unit, outlinePaint)
                canvas.drawLine(8f * unit, -84f * unit, 8f * unit, -62f * unit, outlinePaint)
            }
            CharacterTemplate.MAYA -> {
                // Cardigan lapels & cute badge
                val stripe = RectF(-7f * unit, -85f * unit, 7f * unit, -5f * unit)
                canvas.drawRoundRect(stripe, 4f * unit, 4f * unit, accentPaint)
                canvas.drawRoundRect(stripe, 4f * unit, 4f * unit, outlinePaint)
            }
            CharacterTemplate.BOBO -> {
                // Colorful suspenders + horizontal tee stripe
                val band = RectF(-30f * unit, -56f * unit, 30f * unit, -40f * unit)
                canvas.drawRect(band, accentPaint)
                canvas.drawRect(band, outlinePaint)
                val suspLeft = RectF(-19f * unit, -85f * unit, -11f * unit, -5f * unit)
                val suspRight = RectF(11f * unit, -85f * unit, 19f * unit, -5f * unit)
                canvas.drawRect(suspLeft, pantsPaint)
                canvas.drawRect(suspLeft, outlinePaint)
                canvas.drawRect(suspRight, pantsPaint)
                canvas.drawRect(suspRight, outlinePaint)
            }
            CharacterTemplate.ZARA -> {
                // Star graphic tee emblem
                val starCx = 0f
                val starCy = -48f * unit
                canvas.drawCircle(starCx, starCy, 14f * unit, accentPaint)
                canvas.drawCircle(starCx, starCy, 14f * unit, outlinePaint)
            }
        }
    }

    private fun drawHead(
        canvas: Canvas,
        unit: Float,
        template: CharacterTemplate,
        palette: CharacterPalette,
        pose: CharacterPose,
        outlinePaint: Paint
    ) {
        val skinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.skin }
        val hairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.hair }
        val hairHiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.hairHighlight }

        // Neck
        val neckRect = RectF(-10f * unit, -12f * unit, 10f * unit, 14f * unit)
        canvas.drawRoundRect(neckRect, 6f * unit, 6f * unit, skinPaint)
        canvas.drawRoundRect(neckRect, 6f * unit, 6f * unit, outlinePaint)

        // Back hair for Maya / Zara
        if (template == CharacterTemplate.MAYA) {
            val backHair = RectF(-52f * unit, -110f * unit, 52f * unit, -8f * unit)
            canvas.drawRoundRect(backHair, 38f * unit, 38f * unit, hairPaint)
            canvas.drawRoundRect(backHair, 38f * unit, 38f * unit, outlinePaint)
        } else if (template == CharacterTemplate.ZARA) {
            canvas.drawCircle(-44f * unit, -96f * unit, 22f * unit, hairPaint)
            canvas.drawCircle(-44f * unit, -96f * unit, 22f * unit, outlinePaint)
            canvas.drawCircle(44f * unit, -96f * unit, 22f * unit, hairPaint)
            canvas.drawCircle(44f * unit, -96f * unit, 22f * unit, outlinePaint)
        }

        // Ears
        canvas.drawCircle(-45f * unit, -52f * unit, 10f * unit, skinPaint)
        canvas.drawCircle(-45f * unit, -52f * unit, 10f * unit, outlinePaint)
        canvas.drawCircle(45f * unit, -52f * unit, 10f * unit, skinPaint)
        canvas.drawCircle(45f * unit, -52f * unit, 10f * unit, outlinePaint)

        // Head shape (large expressive storytelling cartoon head)
        val headRect = RectF(-47f * unit, -106f * unit, 47f * unit, -8f * unit)
        canvas.drawRoundRect(headRect, 42f * unit, 42f * unit, skinPaint)
        canvas.drawRoundRect(headRect, 42f * unit, 42f * unit, outlinePaint)

        // Face horizontal shift for look-left / look-right / head-shake
        val faceShiftX = pose.headTurnX * unit * 0.7f

        // Cheek blush
        val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.blush
            alpha = 95
        }
        canvas.drawOval(RectF(-34f * unit + faceShiftX, -42f * unit, -18f * unit + faceShiftX, -32f * unit), blushPaint)
        canvas.drawOval(RectF(18f * unit + faceShiftX, -42f * unit, 34f * unit + faceShiftX, -32f * unit), blushPaint)

        // Eyes (Left & Right)
        drawEye(canvas, unit, -16f * unit + faceShiftX, -58f * unit, pose.eyeOpenLeft, pose.gazeX, palette, outlinePaint)
        drawEye(canvas, unit, 18f * unit + faceShiftX, -58f * unit, pose.eyeOpenRight, pose.gazeX, palette, outlinePaint)

        // Eyebrows
        val browPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.hair
            style = Paint.Style.STROKE
            strokeWidth = max(2.2f, 4.2f * unit)
            strokeCap = Paint.Cap.ROUND
        }
        val browRaise = pose.mouthOpen * 3.5f * unit
        canvas.drawLine(-26f * unit + faceShiftX, -76f * unit - browRaise, -7f * unit + faceShiftX, -78f * unit - browRaise, browPaint)
        canvas.drawLine(9f * unit + faceShiftX, -78f * unit - browRaise, 28f * unit + faceShiftX, -76f * unit - browRaise, browPaint)

        // Cute cartoon nose
        val nosePath = Path().apply {
            moveTo(2f * unit + faceShiftX, -55f * unit)
            quadTo(8f * unit + faceShiftX, -46f * unit, 1f * unit + faceShiftX, -44f * unit)
        }
        canvas.drawPath(nosePath, outlinePaint)

        // Expressive Animated Mouth
        drawMouth(canvas, unit, 1f * unit + faceShiftX, -29f * unit, pose.mouthOpen, pose.mouthSmile, outlinePaint)

        // Front Hairstyles
        drawFrontHair(canvas, unit, template, hairPaint, hairHiPaint, outlinePaint)
    }

    private fun drawEye(
        canvas: Canvas,
        unit: Float,
        cx: Float,
        cy: Float,
        openFraction: Float,
        gazeX: Float,
        palette: CharacterPalette,
        outlinePaint: Paint
    ) {
        val eyeRx = 11.5f * unit
        val eyeRy = 13.5f * unit
        val clampedOpen = openFraction.coerceIn(0f, 1f)

        if (clampedOpen <= 0.12f) {
            // Closed eyelid arc
            val lidPath = Path().apply {
                moveTo(cx - eyeRx, cy + 2f * unit)
                quadTo(cx, cy + 7f * unit, cx + eyeRx, cy + 2f * unit)
            }
            canvas.drawPath(lidPath, outlinePaint)
            return
        }

        val scleraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val irisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.iris }
        val pupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#11101C") }
        val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val lidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.skinShadow }

        val eyeBox = RectF(cx - eyeRx, cy - eyeRy, cx + eyeRx, cy + eyeRy)
        canvas.save()
        val clipPath = Path().apply { addOval(eyeBox, Path.Direction.CW) }
        canvas.clipPath(clipPath)

        canvas.drawOval(eyeBox, scleraPaint)

        // Iris + Pupil shifted by gazeX
        val gx = gazeX.coerceIn(-1f, 1f) * 4.5f * unit
        canvas.drawCircle(cx + gx, cy + 1f * unit, 6.8f * unit, irisPaint)
        canvas.drawCircle(cx + gx, cy + 1f * unit, 3.8f * unit, pupilPaint)
        canvas.drawCircle(cx + gx - 2.2f * unit, cy - 2.2f * unit, 2.2f * unit, specPaint)

        // Animated upper eyelid
        if (clampedOpen < 0.98f) {
            val lidBottom = (cy - eyeRy) + (1f - clampedOpen) * (eyeRy * 2f)
            canvas.drawRect(cx - eyeRx - 2f, cy - eyeRy - 2f, cx + eyeRx + 2f, lidBottom, lidPaint)
            canvas.drawLine(cx - eyeRx, lidBottom, cx + eyeRx, lidBottom, outlinePaint)
        }
        canvas.restore()
        canvas.drawOval(eyeBox, outlinePaint)
    }

    private fun drawMouth(
        canvas: Canvas,
        unit: Float,
        cx: Float,
        cy: Float,
        mouthOpen: Float,
        smile: Float,
        outlinePaint: Paint
    ) {
        val open = mouthOpen.coerceIn(0f, 1f)
        if (open > 0.14f) {
            val mw = 14f * unit
            val mh = (6f + open * 13f) * unit
            val mouthRect = RectF(cx - mw, cy - 3f * unit, cx + mw, cy + mh)
            val interiorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#6B1D2F") }
            val tonguePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF758F") }
            val teethPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

            val mouthPath = Path().apply {
                moveTo(cx - mw, cy)
                lineTo(cx + mw, cy)
                arcTo(mouthRect, 0f, 180f, false)
                close()
            }
            canvas.save()
            canvas.clipPath(mouthPath)
            canvas.drawPath(mouthPath, interiorPaint)
            canvas.drawOval(RectF(cx - mw * 0.65f, cy + mh * 0.45f, cx + mw * 0.65f, cy + mh * 1.15f), tonguePaint)
            canvas.drawRect(cx - mw, cy - 2f * unit, cx + mw, cy + 4.5f * unit, teethPaint)
            canvas.restore()
            canvas.drawPath(mouthPath, outlinePaint)
        } else {
            val smileLift = smile * 7f * unit
            val smilePath = Path().apply {
                moveTo(cx - 13f * unit, cy - 1f * unit)
                quadTo(cx, cy + smileLift + 3f * unit, cx + 13f * unit, cy - 1f * unit)
            }
            canvas.drawPath(smilePath, outlinePaint)
        }
    }

    private fun drawFrontHair(
        canvas: Canvas,
        unit: Float,
        template: CharacterTemplate,
        hairPaint: Paint,
        hairHiPaint: Paint,
        outlinePaint: Paint
    ) {
        when (template) {
            CharacterTemplate.LEO -> {
                // Stylish spiky/swept hair
                val hairPath = Path().apply {
                    moveTo(-47f * unit, -64f * unit)
                    quadTo(-54f * unit, -104f * unit, -22f * unit, -118f * unit)
                    lineTo(-10f * unit, -126f * unit)
                    lineTo(4f * unit, -116f * unit)
                    lineTo(24f * unit, -128f * unit)
                    quadTo(54f * unit, -108f * unit, 48f * unit, -66f * unit)
                    quadTo(36f * unit, -84f * unit, 14f * unit, -82f * unit)
                    lineTo(2f * unit, -72f * unit)
                    lineTo(-8f * unit, -84f * unit)
                    quadTo(-32f * unit, -88f * unit, -47f * unit, -64f * unit)
                    close()
                }
                canvas.drawPath(hairPath, hairPaint)
                canvas.drawPath(hairPath, outlinePaint)
                canvas.drawOval(RectF(-16f * unit, -114f * unit, 16f * unit, -104f * unit), hairHiPaint)
            }
            CharacterTemplate.MAYA -> {
                // Sleek side-swept bangs + cute hair clip
                val bangs = Path().apply {
                    moveTo(-48f * unit, -60f * unit)
                    quadTo(-50f * unit, -114f * unit, 0f, -116f * unit)
                    quadTo(50f * unit, -114f * unit, 48f * unit, -62f * unit)
                    quadTo(26f * unit, -84f * unit, -6f * unit, -74f * unit)
                    quadTo(-30f * unit, -80f * unit, -48f * unit, -60f * unit)
                    close()
                }
                canvas.drawPath(bangs, hairPaint)
                canvas.drawPath(bangs, outlinePaint)
                val clipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF5E8A") }
                canvas.drawRoundRect(RectF(18f * unit, -92f * unit, 36f * unit, -84f * unit), 4f * unit, 4f * unit, clipPaint)
                canvas.drawRoundRect(RectF(18f * unit, -92f * unit, 36f * unit, -84f * unit), 4f * unit, 4f * unit, outlinePaint)
            }
            CharacterTemplate.BOBO -> {
                // Big goofy curly orange pompadour
                val curls = listOf(
                    Triple(-32f, -94f, 18f),
                    Triple(-12f, -110f, 22f),
                    Triple(14f, -112f, 24f),
                    Triple(34f, -95f, 18f)
                )
                curls.forEach { (hx, hy, hr) ->
                    canvas.drawCircle(hx * unit, hy * unit, hr * unit, hairPaint)
                    canvas.drawCircle(hx * unit, hy * unit, hr * unit, outlinePaint)
                }
                canvas.drawCircle(10f * unit, -114f * unit, 9f * unit, hairHiPaint)
            }
            CharacterTemplate.ZARA -> {
                // Parted bangs
                val bangs = Path().apply {
                    moveTo(-47f * unit, -62f * unit)
                    quadTo(-48f * unit, -112f * unit, 0f, -114f * unit)
                    quadTo(48f * unit, -112f * unit, 47f * unit, -62f * unit)
                    quadTo(22f * unit, -88f * unit, 0f, -76f * unit)
                    quadTo(-22f * unit, -88f * unit, -47f * unit, -62f * unit)
                    close()
                }
                canvas.drawPath(bangs, hairPaint)
                canvas.drawPath(bangs, outlinePaint)
            }
        }
    }

    fun drawSpeechBubble(
        canvas: Canvas,
        canvasWidth: Float,
        canvasHeight: Float,
        character: SceneCharacter,
        text: String
    ) {
        if (text.isBlank()) return
        val bounds = getCharacterBoundsPx(character, canvasWidth, canvasHeight)
        val unit = max(1f, canvasHeight / 720f)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181A28")
            textSize = 22f * unit
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val maxBubbleW = min(canvasWidth * 0.42f, 340f * unit)
        val padX = 18f * unit
        val padY = 14f * unit
        val words = text.trim().split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (textPaint.measureText(candidate) <= maxBubbleW - padX * 2) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())

        val lineH = textPaint.fontSpacing
        val contentW = lines.maxOfOrNull { textPaint.measureText(it) } ?: 80f * unit
        val bubbleW = (contentW + padX * 2).coerceAtLeast(110f * unit)
        val bubbleH = lines.size * lineH + padY * 1.8f

        val anchorX = bounds.centerX()
        val left = (anchorX - bubbleW * 0.5f).coerceIn(16f * unit, canvasWidth - bubbleW - 16f * unit)
        val bottom = (bounds.top - 16f * unit).coerceAtLeast(bubbleH + 16f * unit)
        val top = bottom - bubbleH
        val rect = RectF(left, top, left + bubbleW, bottom)

        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = outlineColor
            strokeWidth = 3f * unit
        }

        // Tail pointing toward character head
        val tailTipX = anchorX.coerceIn(left + 20f * unit, left + bubbleW - 20f * unit)
        val tailPath = Path().apply {
            moveTo(tailTipX - 10f * unit, bottom - 2f * unit)
            lineTo(tailTipX, bottom + 15f * unit)
            lineTo(tailTipX + 12f * unit, bottom - 2f * unit)
            close()
        }

        canvas.drawRoundRect(rect, 18f * unit, 18f * unit, fillP)
        canvas.drawPath(tailPath, fillP)
        canvas.drawRoundRect(rect, 18f * unit, 18f * unit, strokeP)
        canvas.drawPath(tailPath, strokeP)

        // Draw lines
        var ty = top + padY + textPaint.textSize
        for (line in lines) {
            canvas.drawText(line, left + padX, ty, textPaint)
            ty += lineH
        }
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
