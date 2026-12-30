package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme =
  lightColorScheme(
    primary = ConsularNavy,
    onPrimary = OnConsularNavy,
    primaryContainer = ConsularNavyContainer,
    onPrimaryContainer = OnConsularNavyContainer,
    secondary = VisaEmerald,
    onSecondary = OnVisaEmerald,
    secondaryContainer = VisaEmeraldContainer,
    onSecondaryContainer = OnVisaEmeraldContainer,
    tertiary = StampAmber,
    onTertiary = OnStampAmber,
    tertiaryContainer = StampAmberContainer,
    onTertiaryContainer = OnStampAmberContainer,
    background = SlateBackground,
    onBackground = OnSlate,
    surface = SlateSurface,
    onSurface = OnSlate,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = OnSlateVariant,
    outline = SlateOutline,
    outlineVariant = SlateOutlineVariant,
    error = ErrorRed,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkNavyPrimary,
    onPrimary = OnDarkNavyPrimary,
    primaryContainer = DarkNavyContainer,
    onPrimaryContainer = OnDarkNavyContainer,
    secondary = DarkEmeraldSecondary,
    onSecondary = OnDarkEmeraldSecondary,
    secondaryContainer = DarkEmeraldContainer,
    onSecondaryContainer = OnDarkEmeraldContainer,
    tertiary = DarkAmberTertiary,
    onTertiary = OnDarkAmberTertiary,
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = OnDarkAmberContainer,
    background = DarkBackground,
    onBackground = OnDarkSlate,
    surface = DarkSurface,
    onSurface = OnDarkSlate,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = OnDarkSlateVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorRedDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
  )

val VisaShapes =
  Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
  )

@Composable
fun VisaAutoFillTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = VisaTypography,
    shapes = VisaShapes,
    content = content,
  )
}
