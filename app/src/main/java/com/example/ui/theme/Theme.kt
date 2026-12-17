package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisDarkColorScheme = darkColorScheme(
  primary = JarvisCyan,
  onPrimary = JarvisVoid,
  primaryContainer = JarvisSurfaceBright,
  onPrimaryContainer = JarvisCyan,
  secondary = JarvisAzure,
  onSecondary = JarvisVoid,
  secondaryContainer = JarvisSurfaceElevated,
  onSecondaryContainer = JarvisTextPrimary,
  tertiary = JarvisAmber,
  onTertiary = JarvisVoid,
  background = JarvisVoid,
  onBackground = JarvisTextPrimary,
  surface = JarvisNavy,
  onSurface = JarvisTextPrimary,
  surfaceVariant = JarvisSurfaceElevated,
  onSurfaceVariant = JarvisTextSecondary,
  outline = JarvisBorder,
  error = JarvisCrimson,
  onError = JarvisTextPrimary,
)

private val JarvisShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
)

@Composable
fun JarvisAiTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = JarvisDarkColorScheme,
    typography = JarvisTypography,
    shapes = JarvisShapes,
    content = content,
  )
}
