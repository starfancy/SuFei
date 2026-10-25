package dev.wceng.sufei.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AppWidgetId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.android.EntryPointAccessors
import dev.wceng.sufei.R
import dev.wceng.sufei.MainActivity
import dev.wceng.sufei.widget.LocalFeihongColor
import dev.wceng.sufei.data.model.UserPoem
import dev.wceng.sufei.di.PoemRepositoryEntryPoint
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext

class BedsidePoemWidget : GlanceAppWidget() {

    // 尺寸变化（含桌面图标列数切换导致的缩放）时按实际像素重绘位图
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val feihongColor = Color(ContextCompat.getColor(context, R.color.feihong))
        val emptyText = context.getString(R.string.widget_bedside_poem_empty)
        val appWidgetId = (id as? AppWidgetId)?.appWidgetId ?: return

        val poemRepository = EntryPointAccessors.fromApplication(
            context.applicationContext,
            PoemRepositoryEntryPoint::class.java
        ).poemRepository

        val poemId = withContext(Dispatchers.IO) {
            poemRepository.resolveWidgetPoemId(appWidgetId)
        }

        if (poemId == null) {
            provideContent {
                CompositionLocalProvider(LocalFeihongColor provides feihongColor) {
                    GlanceTheme {
                        EmptyPlaceholder(emptyText)
                    }
                }
            }
            return
        }

        val userPoem = withContext(Dispatchers.IO) {
            poemRepository.getUserPoemById(poemId).firstOrNull()
        }

        provideContent {
            CompositionLocalProvider(LocalFeihongColor provides feihongColor) {
                GlanceTheme {
                    if (userPoem != null) {
                        PoemCard(userPoem)
                    } else {
                        EmptyPlaceholder(emptyText)
                    }
                }
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val feihongColor = Color(ContextCompat.getColor(context, R.color.feihong))
        val samplePoem = sampleUserPoem()

        provideContent {
            CompositionLocalProvider(LocalFeihongColor provides feihongColor) {
                GlanceTheme {
                    PoemCard(samplePoem, fixedSize = DpSize(250.dp, 180.dp))
                }
            }
        }
    }
}

private val extraPoemId = ActionParameters.Key<String>("poem_id")

@Composable
private fun PoemCard(userPoem: UserPoem, fixedSize: DpSize? = null) {
    val poem = userPoem.poem
    val context = LocalContext.current
    val size = fixedSize ?: LocalSize.current
    // 跟随系统深色模式：浅色=米黄底黑字，深色=深灰底白字
    val textColor = widgetTextColor()
    val backgroundColor = widgetBackgroundColor()
    val accentColor = LocalFeihongColor.current

    // 内容或尺寸变化时重新生成位图
    val bitmap = remember(userPoem, size, textColor, backgroundColor, accentColor) {
        val metrics = context.resources.displayMetrics
        val widthPx = (size.width.value * metrics.density).roundToInt().coerceAtLeast(1)
        val heightPx = (size.height.value * metrics.density).roundToInt().coerceAtLeast(1)
        PoemBitmapRenderer.render(
            poem = poem,
            widthPx = widthPx,
            heightPx = heightPx,
            metrics = metrics,
            textColor = textColor.toArgb(),
            accentColor = accentColor.toArgb(),
            backgroundColor = backgroundColor.toArgb()
        )
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(
                onClick = actionStartActivity<MainActivity>(
                    actionParametersOf(extraPoemId to poem.id)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = poem.title,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize()
        )
    }
}

@Composable
private fun EmptyPlaceholder(text: String) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .then(widgetBackgroundModifier())
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontSize = 12.sp,
                color = ColorProvider(widgetTextColor())
            )
        )
    }
}
