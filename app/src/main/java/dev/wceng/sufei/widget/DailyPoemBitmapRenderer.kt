package dev.wceng.sufei.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.DisplayMetrics
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 将「每日一言」按 Glance 版 Small/Medium/Large 三种排版绘制到带半透明底色的位图上。
 * 用位图替代原生 View，桌面整体缩放时排版比例保持不变。
 */
object DailyPoemBitmapRenderer {

    // 与原 Composable 一致的排版常量
    private const val PADDING_H_DP = 16f
    private const val PADDING_V_DP = 12f
    private const val LARGE_PADDING_H_DP = 12f
    private const val LARGE_PADDING_V_DP = 16f

    private const val BODY_SIZE_SP = 18f
    private const val CAPTION_SIZE_SP = 12f
    private const val TITLE_SIZE_SP = 16f
    private const val AUTHOR_SIZE_SP = 12f

    private const val DIVIDER_WIDTH_DP = 32f
    private const val DIVIDER_HEIGHT_DP = 1f
    private const val DIVIDER_TOP_GAP_DP = 16f
    private const val DIVIDER_BOTTOM_GAP_DP = 12f

    private const val COLUMN_GAP_DP = 16f
    private const val CHAR_GAP_DP = 2f
    private const val GROUP_GAP_DP = 2f
    private const val TITLE_AUTHOR_GAP_DP = 12f
    private const val AUTHOR_BOX_PAD_H_DP = 6f
    private const val AUTHOR_BOX_PAD_V_DP = 4f

    private const val TITLE_CHUNK = 8
    private const val LINE_CHUNK = 5

    // 尺寸断点（dp），与原 PoemCard 一致
    private const val SMALL_MAX_HEIGHT_DP = 130f
    private const val MEDIUM_MAX_HEIGHT_DP = 200f

    fun render(
        title: String,
        author: String,
        displayText: String,
        widthPx: Int,
        heightPx: Int,
        metrics: DisplayMetrics,
        textColor: Int,
        accentColor: Int,
        backgroundColor: Int
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        if (widthPx <= 0 || heightPx <= 0) return bitmap
        val canvas = Canvas(bitmap)
        canvas.drawColor(backgroundColor)

        val density = metrics.density
        val scaledDensity = metrics.scaledDensity
        val heightDp = heightPx / density

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.SERIF
            textSize = BODY_SIZE_SP * scaledDensity
        }
        val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            typeface = Typeface.SERIF
            textSize = CAPTION_SIZE_SP * scaledDensity
        }

        when {
            heightDp <= SMALL_MAX_HEIGHT_DP ->
                drawSmall(canvas, displayText, widthPx, heightPx, density, bodyPaint)

            heightDp <= MEDIUM_MAX_HEIGHT_DP ->
                drawMedium(
                    canvas, displayText, "$title  ·  $author",
                    widthPx, heightPx, density, bodyPaint, captionPaint, accentColor
                )

            else -> drawLarge(
                canvas, title, author, displayText,
                widthPx, heightPx, density, scaledDensity,
                textColor, accentColor
            )
        }
        return bitmap
    }

    /** 小尺寸：居中摘句，最多 3 行 */
    private fun drawSmall(
        canvas: Canvas,
        text: String,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        bodyPaint: TextPaint
    ) {
        val contentWidth = (widthPx - PADDING_H_DP * density * 2).roundToInt()
        val layout = createCenteredLayout(text, bodyPaint, contentWidth, maxLines = 3)
        drawLayoutCentered(canvas, layout, widthPx, (heightPx - layout.height) / 2f)
    }

    /** 中尺寸：摘句 + 妃红分隔线 + 标题作者，整体垂直居中 */
    private fun drawMedium(
        canvas: Canvas,
        text: String,
        caption: String,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        bodyPaint: TextPaint,
        captionPaint: TextPaint,
        accentColor: Int
    ) {
        val contentWidth = (widthPx - PADDING_H_DP * density * 2).roundToInt()
        val textLayout = createCenteredLayout(text, bodyPaint, contentWidth, maxLines = 4)
        val captionLayout = createCenteredLayout(caption, captionPaint, contentWidth, maxLines = 1)

        val topGap = DIVIDER_TOP_GAP_DP * density
        val bottomGap = DIVIDER_BOTTOM_GAP_DP * density
        val dividerH = max(1f, DIVIDER_HEIGHT_DP * density)
        val blockHeight = textLayout.height + topGap + dividerH + bottomGap + captionLayout.height
        var top = (heightPx - blockHeight) / 2f

        drawLayoutCentered(canvas, textLayout, widthPx, top)
        top += textLayout.height + topGap

        val dividerW = DIVIDER_WIDTH_DP * density
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRect(
            (widthPx - dividerW) / 2f, top,
            (widthPx + dividerW) / 2f, top + dividerH, dividerPaint
        )
        top += dividerH + bottomGap

        drawLayoutCentered(canvas, captionLayout, widthPx, top)
    }

    /**
     * 大尺寸：左右两半。
     * 左半：标题按 8 字一列竖排（列从右到左），下方妃红底纹块内竖排作者；
     * 右半：摘句逐字竖排，列从右到左，每列超 5 字分组。
     */
    private fun drawLarge(
        canvas: Canvas,
        title: String,
        author: String,
        displayText: String,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        scaledDensity: Float,
        textColor: Int,
        accentColor: Int
    ) {
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = TITLE_SIZE_SP * scaledDensity
            textAlign = Paint.Align.CENTER
        }
        val versePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.SERIF
            textSize = BODY_SIZE_SP * scaledDensity
            textAlign = Paint.Align.CENTER
        }
        val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            typeface = Typeface.SERIF
            textSize = AUTHOR_SIZE_SP * scaledDensity
            textAlign = Paint.Align.CENTER
        }

        val padH = LARGE_PADDING_H_DP * density
        val padV = LARGE_PADDING_V_DP * density
        val halfWidth = (widthPx - padH * 2) / 2f
        val leftCenterX = padH + halfWidth / 2f
        val rightCenterX = padH + halfWidth * 1.5f

        // ---- 左半：标题竖列 + 作者底纹块 ----
        val titleChunks = title.chunked(TITLE_CHUNK).reversed()
        val colGap = COLUMN_GAP_DP * density
        val titleColWidth = titleChunks.maxOfOrNull { chunk ->
            chunk.maxOf { titlePaint.measureText(it.toString()) }
        } ?: titlePaint.textSize
        val titleCell = titlePaint.fontSpacing
        val titleBlockWidth = titleColWidth * titleChunks.size +
            colGap * (titleChunks.size - 1).coerceAtLeast(0)
        val titleBlockHeight = titleChunks.maxOf { it.length * titleCell }

        val authorCell = authorPaint.fontSpacing
        val authorBoxPadH = AUTHOR_BOX_PAD_H_DP * density
        val authorBoxPadV = AUTHOR_BOX_PAD_V_DP * density
        val authorBoxWidth = max(
            author.maxOfOrNull { authorPaint.measureText(it.toString()) } ?: authorPaint.textSize,
            authorPaint.textSize
        ) + authorBoxPadH * 2
        val authorBoxHeight = author.length * authorCell + authorBoxPadV * 2

        val titleAuthorGap = TITLE_AUTHOR_GAP_DP * density
        val leftBlockHeight = titleBlockHeight + titleAuthorGap + authorBoxHeight
        val leftTop = padV + (((heightPx - padV * 2) - leftBlockHeight) / 2f)
            .coerceAtLeast(0f)

        val titleLeft = leftCenterX - titleBlockWidth / 2f
        titleChunks.forEachIndexed { index, chunk ->
            val cx = titleLeft + titleColWidth * (index + 0.5f) + colGap * index
            chunk.forEachIndexed { charIndex, char ->
                drawVerticalChar(canvas, char.toString(), cx, leftTop + charIndex * titleCell, titlePaint)
            }
        }

        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            // 妃红 15% 不透明度
            this.color = (accentColor and 0x00FFFFFF) or (0x26 shl 24)
        }
        val boxTop = leftTop + titleBlockHeight + titleAuthorGap
        val boxLeft = leftCenterX - authorBoxWidth / 2f
        canvas.drawRect(boxLeft, boxTop, boxLeft + authorBoxWidth, boxTop + authorBoxHeight, boxPaint)
        author.forEachIndexed { i, char ->
            drawVerticalChar(
                canvas, char.toString(), leftCenterX,
                boxTop + authorBoxPadV + i * authorCell, authorPaint
            )
        }

        // ---- 右半：摘句竖列（列序从右到左） ----
        val lines = displayText.split("\n").filter { it.isNotEmpty() }
        val reversedLines = lines.asReversed()
        val groupGap = GROUP_GAP_DP * density
        val verseCell = versePaint.fontSpacing + CHAR_GAP_DP * density

        fun columnHeight(line: String): Float {
            var h = 0f
            line.chunked(LINE_CHUNK).forEachIndexed { groupIndex, group ->
                if (groupIndex > 0) h += groupGap
                h += group.length * verseCell
            }
            return h
        }

        val verseColWidth = versePaint.textSize
        val verseBlockWidth = verseColWidth * reversedLines.size +
            colGap * (reversedLines.size - 1).coerceAtLeast(0)
        val verseBlockHeight = reversedLines.maxOfOrNull { columnHeight(it) } ?: 0f
        val verseTop = padV + (((heightPx - padV * 2) - verseBlockHeight) / 2f)
            .coerceAtLeast(0f)
        val verseLeft = rightCenterX - verseBlockWidth / 2f

        reversedLines.forEachIndexed { colIndex, line ->
            val cx = verseLeft + verseColWidth * (colIndex + 0.5f) + colGap * colIndex
            var y = verseTop
            line.chunked(LINE_CHUNK).forEachIndexed { groupIndex, group ->
                if (groupIndex > 0) y += groupGap
                group.forEach { char ->
                    drawVerticalChar(canvas, char.toString(), cx, y, versePaint)
                    y += verseCell
                }
            }
        }
    }

    /** 在 (centerX, top) 处绘制一个竖排字符，top 为字符格顶部 */
    private fun drawVerticalChar(canvas: Canvas, ch: String, centerX: Float, top: Float, paint: TextPaint) {
        canvas.drawText(ch, centerX, top - paint.ascent(), paint)
    }

    private fun drawLayoutCentered(
        canvas: Canvas,
        layout: StaticLayout,
        widthPx: Int,
        top: Float
    ) {
        canvas.save()
        canvas.translate((widthPx - layout.width) / 2f, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun createCenteredLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        maxLines: Int
    ): StaticLayout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.0f)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    } else {
        StaticLayout(text, paint, width, Layout.Alignment.ALIGN_CENTER, 1.0f, 0f, false)
    }
}
