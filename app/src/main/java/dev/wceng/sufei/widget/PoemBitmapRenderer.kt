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
import dev.wceng.sufei.data.model.Poem
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 将诗词按 Glance 版 PoemCard 的排版参数绘制到透明位图上。
 *
 * 用位图替代原生 View 后，桌面（如 MIUI/HyperOS 在不同图标列数下）对小部件做
 * 整体缩放时，内部排版只会等比拉伸、比例保持不变。
 */
object PoemBitmapRenderer {

    // 与原 PoemCard 一致的排版常量
    private const val PADDING_H_DP = 20f
    private const val PADDING_V_DP = 24f
    private const val TITLE_SIZE_SP = 18f
    private const val AUTHOR_SIZE_SP = 13f
    private const val BODY_SIZE_SP = 16f
    private const val TITLE_GAP_DP = 16f
    private const val AUTHOR_GAP_DP = 12f
    private const val DIVIDER_GAP_DP = 16f
    private const val PARAGRAPH_GAP_DP = 8f
    private const val DIVIDER_WIDTH_DP = 48f
    private const val DIVIDER_HEIGHT_DP = 1f

    /** 内容超高时的最小缩放比例；位图无法滚动，宁可字小也要保证内容完整 */
    private const val MIN_SCALE = 0.45f
    private const val FIT_ITERATIONS = 4

    fun render(
        poem: Poem,
        widthPx: Int,
        heightPx: Int,
        metrics: DisplayMetrics,
        textColor: Int,
        accentColor: Int,
        backgroundColor: Int
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (widthPx <= 0 || heightPx <= 0) return bitmap

        // 70% 不透明背景（颜色自身带 alpha），透出色与壁纸混合
        canvas.drawColor(backgroundColor)

        val density = metrics.density
        val padH = PADDING_H_DP * density
        val padV = PADDING_V_DP * density
        val contentWidth = (widthPx - padH * 2).coerceAtLeast(1f)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.SERIF
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.SERIF
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }

        val paragraphs = poem.content.split("\n").filter { it.isNotBlank() }

        // 位图无法滚动：内容超高时等比缩小字号与竖向间距，迭代到整张卡片放得下
        var scale = 1f
        var pass = buildPass(
            poem, paragraphs, scale, contentWidth, density, metrics.scaledDensity,
            titlePaint, authorPaint, bodyPaint
        )
        repeat(FIT_ITERATIONS) {
            if (pass.totalHeight <= heightPx || scale <= MIN_SCALE) return@repeat
            val fitted = scale * heightPx / pass.totalHeight
            scale = max(fitted, MIN_SCALE)
            pass = buildPass(
                poem, paragraphs, scale, contentWidth, density, metrics.scaledDensity,
                titlePaint, authorPaint, bodyPaint
            )
        }

        var top = padV
        with(pass) {
            drawLayout(canvas, titleLayout, padH, top)
            top += titleLayout.height + TITLE_GAP_DP * density * scale

            drawLayout(canvas, authorLayout, padH, top)
            top += authorLayout.height + AUTHOR_GAP_DP * density * scale

            // 妃红分隔线，水平居中
            val dividerWidth = DIVIDER_WIDTH_DP * density * scale
            val dividerHeight = max(1f, DIVIDER_HEIGHT_DP * density * scale)
            canvas.drawRect(
                (widthPx - dividerWidth) / 2f,
                top,
                (widthPx + dividerWidth) / 2f,
                top + dividerHeight,
                accentPaint
            )
            top += dividerHeight + DIVIDER_GAP_DP * density * scale

            // 每段按 wrapContent 块水平居中，对应原 Box(Center) + Text(wrapContentSize)
            paragraphLayouts.forEach { layout ->
                val left = padH + (contentWidth - layout.width) / 2f
                drawLayout(canvas, layout, left, top)
                top += layout.height + PARAGRAPH_GAP_DP * density * scale
            }
        }

        return bitmap
    }

    private class RenderPass(
        val titleLayout: StaticLayout,
        val authorLayout: StaticLayout,
        val paragraphLayouts: List<StaticLayout>,
        val totalHeight: Float
    )

    private fun buildPass(
        poem: Poem,
        paragraphs: List<String>,
        scale: Float,
        contentWidth: Float,
        density: Float,
        scaledDensity: Float,
        titlePaint: TextPaint,
        authorPaint: TextPaint,
        bodyPaint: TextPaint
    ): RenderPass {
        titlePaint.textSize = TITLE_SIZE_SP * scaledDensity * scale
        authorPaint.textSize = AUTHOR_SIZE_SP * scaledDensity * scale
        bodyPaint.textSize = BODY_SIZE_SP * scaledDensity * scale

        val titleLayout = createCenteredLayout(
            poem.title, titlePaint, contentWidth.roundToInt(), maxLines = 2
        )
        val authorLayout = createCenteredLayout(
            "${poem.dynasty} · ${poem.author}", authorPaint, contentWidth.roundToInt(), maxLines = 1
        )
        val paragraphLayouts = paragraphs.map { paragraph ->
            // 短段落使用实际文字宽度作为布局宽度，从而在父容器中按块居中
            val intrinsicWidth = ceil(bodyPaint.measureText(paragraph)) + 2f
            val blockWidth = intrinsicWidth.coerceAtMost(contentWidth).coerceAtLeast(1f)
            createStartLayout(paragraph, bodyPaint, blockWidth.roundToInt())
        }

        val padV = PADDING_V_DP * density
        val paragraphsHeight = paragraphLayouts.sumOf { it.height.toDouble() }.toFloat()
        val totalHeight = padV +
            titleLayout.height + TITLE_GAP_DP * density * scale +
            authorLayout.height + AUTHOR_GAP_DP * density * scale +
            max(1f, DIVIDER_HEIGHT_DP * density * scale) + DIVIDER_GAP_DP * density * scale +
            paragraphsHeight + PARAGRAPH_GAP_DP * density * scale * paragraphLayouts.size +
            padV

        return RenderPass(titleLayout, authorLayout, paragraphLayouts, totalHeight)
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, left: Float, top: Float) {
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun createCenteredLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        maxLines: Int
    ): StaticLayout = createLayout(text, paint, width, Layout.Alignment.ALIGN_CENTER, maxLines)

    private fun createStartLayout(text: String, paint: TextPaint, width: Int): StaticLayout =
        createLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, Int.MAX_VALUE)

    private fun createLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment,
        maxLines: Int
    ): StaticLayout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(alignment)
            .setLineSpacing(0f, 1.0f)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    } else {
        // API 23-25 无 StaticLayout.Builder；标题极端超长时允许超出（极少出现）
        StaticLayout(text, paint, width, alignment, 1.0f, 0f, false)
    }
}
