// PlayerSliderColors.kt

package com.sovia.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.sovia.music.constants.PlayerBackgroundStyle

object PlayerSliderColors {

    @Composable
    fun getSliderColors(
        activeColor: Color,
        playerBackground: PlayerBackgroundStyle,
        useDarkTheme: Boolean
    ): SliderColors {
        val inactiveTrackColor = when (playerBackground) {

            PlayerBackgroundStyle.SOLID -> {
                if (useDarkTheme) {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                }
            }
            PlayerBackgroundStyle.COVER_GRADIENT, PlayerBackgroundStyle.DARK_GRADIENT, PlayerBackgroundStyle.APPLE_MUSIC, PlayerBackgroundStyle.AMBIENT -> {
                Color.White.copy(alpha = 0.4f)
            }
        }

        val resolvedActiveColor = if (activeColor == Color.Unspecified) MaterialTheme.colorScheme.primary else activeColor
        return SliderDefaults.colors(
            activeTrackColor = resolvedActiveColor,
            activeTickColor = resolvedActiveColor,
            thumbColor = resolvedActiveColor,
            inactiveTrackColor = inactiveTrackColor,
            disabledActiveTrackColor = resolvedActiveColor,
            disabledInactiveTrackColor = inactiveTrackColor,
            disabledThumbColor = resolvedActiveColor
        )
    }
}
