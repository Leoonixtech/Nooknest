package com.nooknest.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme
import com.nooknest.app.data.AppSettings
import com.nooknest.app.data.ThemeMode
import com.nooknest.app.ui.i18n.LocalStrings
import com.nooknest.app.ui.i18n.stringsFor

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val NooknestShapes = Shapes(
  extraSmall = RoundedCornerShape(10.dp),
  small = RoundedCornerShape(16.dp),
  medium = RoundedCornerShape(22.dp),
  large = RoundedCornerShape(28.dp),
  extraLarge = RoundedCornerShape(34.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NooknestTheme(
  settings: AppSettings,
  content: @Composable () -> Unit,
) {
  val isDark = when (settings.themeMode) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
  }

  val seed = Palettes.seedAt(settings.palette).color
  val generated = rememberDynamicColorScheme(
    seedColor = seed,
    isDark = isDark,
    isAmoled = isDark && settings.amoled,
    secondary = seed,
    tertiary = seed,
    style = PaletteStyle.TonalSpot,
  )

  val rawScheme: ColorScheme =
    if (settings.palette == Palettes.DYNAMIC_INDEX && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val context = LocalContext.current
      if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
      generated
    }

  val colorScheme = if (isDark && settings.amoled) {
    rawScheme.copy(
      background = Color.Black,
      surface = Color.Black,
      surfaceContainerLowest = Color.Black,
      surfaceContainerLow = Color(0xFF0E0E11),
      surfaceContainer = Color(0xFF151519),
      surfaceContainerHigh = Color(0xFF1E1E24),
      surfaceContainerHighest = Color(0xFF282830),
    )
  } else {
    rawScheme
  }

  val strings = stringsFor(settings.language)

  CompositionLocalProvider(
    LocalIsDarkTheme provides isDark,
    LocalStrings provides strings,
  ) {
    MaterialExpressiveTheme(
      colorScheme = colorScheme,
      motionScheme = MotionScheme.expressive(),
      shapes = NooknestShapes,
      typography = NooknestTypography,
      content = content,
    )
  }
}
