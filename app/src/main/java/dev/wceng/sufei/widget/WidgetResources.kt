package dev.wceng.sufei.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.background

val LocalFeihongColor = staticCompositionLocalOf { Color(0xFFE09E87) }

// 米黄色背景，70% 不透明度（0xB3 ≈ 70%）
val WidgetBackgroundLight = Color(0xB3F7F1E3)

// 深灰色背景，70% 不透明度
val WidgetBackgroundDark = Color(0xB32B2B2B)

val WidgetTextLight = Color(0xFF000000)
val WidgetTextDark = Color(0xFFFFFFFF)

/** 当前系统是否处于深色模式 */
fun Context.isSystemNightMode(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES

/** 小部件背景色（跟随系统深色模式，70% 不透明度） */
@Composable
fun widgetBackgroundColor(): Color {
    val context = LocalContext.current
    return if (context.isSystemNightMode()) WidgetBackgroundDark else WidgetBackgroundLight
}

/** 小部件正文字色（跟随系统深色模式） */
@Composable
fun widgetTextColor(): Color {
    val context = LocalContext.current
    return if (context.isSystemNightMode()) WidgetTextDark else WidgetTextLight
}

@Composable
fun widgetBackgroundModifier(): GlanceModifier =
    GlanceModifier.background(widgetBackgroundColor())
