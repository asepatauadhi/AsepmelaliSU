package me.weishu.kernelsu.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val ExpressiveDarkColorScheme = darkColorScheme(
    primary = ExpressiveMint,
    onPrimary = OnExpressiveMint,
    primaryContainer = ExpressiveMintContainer,
    onPrimaryContainer = OnExpressiveMintContainer,
    secondary = ExpressiveSlate,
    onSecondary = OnExpressiveSlate,
    secondaryContainer = ExpressiveSlateContainer,
    onSecondaryContainer = OnExpressiveSlateContainer,
    tertiary = ExpressiveAmber,
    onTertiary = OnExpressiveAmber,
    tertiaryContainer = ExpressiveAmberContainer,
    onTertiaryContainer = OnExpressiveAmberContainer,
    error = ExpressiveCoral,
    onError = OnExpressiveCoral,
    errorContainer = ExpressiveCoralContainer,
    onErrorContainer = OnExpressiveCoralContainer,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianBg,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = SurfaceLowest,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceBase,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHighest,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
)

val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun KernelSUTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor ?: context
        .getSharedPreferences("settings", Context.MODE_PRIVATE)
        .getBoolean("use_dynamic_color", false)

    val colorScheme = if (useDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context).copy(
            background = ObsidianBg,
            surface = ObsidianBg,
            surfaceContainerLowest = SurfaceLowest,
            surfaceContainerLow = SurfaceLow,
            surfaceContainer = SurfaceBase,
            surfaceContainerHigh = SurfaceHigh,
            surfaceContainerHighest = SurfaceHighest,
        )
    } else {
        ExpressiveDarkColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ExpressiveShapes,
        content = content
    )
}
