// PlayerLayoutTweaks.kt

package com.sovia.music.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sovia.music.constants.PlayerCardGrowthKey
import com.sovia.music.constants.PlayerControlsShiftKey
import com.sovia.music.ui.player.customize.CoverRegionFraction
import com.sovia.music.ui.player.customize.MaxCoverRegionFraction
import com.sovia.music.ui.player.customize.MinCoverRegionFraction
import com.sovia.music.utils.rememberPreference

/** How much taller than usual the card can be pulled: room for a reading, a translation and the next line. */
internal val CardGrowthMax = 72.dp

/** The play buttons always keep this much room above the bottom bar, and below the seek bar. */
private val MinGapAboveBar = 12.dp

/** The part of the flagship a finger is holding in the editor. */
enum class HeldPart { CONTROLS, CARD }

// what the editor lets you hold and drag: the seek bar up and down (the buttons follow halfway, the cover zooms with it) and the card deck taller; read only while laying out or drawing
@Stable
class PlayerLayoutTweaks internal constructor() {
    /** where the controls were put, px below their usual place (negative is higher) */
    internal var shift by mutableFloatStateOf(0f)

    /** how much taller the card was pulled, px */
    internal var growth by mutableFloatStateOf(0f)

    /** the part a finger is holding right now, if any */
    var held by mutableStateOf<HeldPart?>(null)
        private set

    /** the part held last, so what marks it can fade out after it's let go */
    var lastHeld by mutableStateOf<HeldPart?>(null)
        private set

    private var bounds by mutableStateOf(PlayerLayoutBounds())

    /** the controls are the flagship's own: the Turntable lays out its own */
    var controlsMovable by mutableStateOf(false)
        private set

    /** the bottom bar is the card deck, and the flagship's controls sit on it */
    var cardGrowable by mutableStateOf(false)
        private set

    /** saves both values, in px; set by [rememberPlayerLayoutTweaks] */
    internal var save: (shift: Float, growth: Float) -> Unit = { _, _ -> }

    // where the parts may go: roomAboveBar is the gap either side of the centred play buttons, and the screen's height bounds the cover
    internal fun setLimits(
        roomAboveBar: Dp,
        screenHeightPx: Float,
        density: Density,
        controlsMovable: Boolean,
        cardGrowable: Boolean,
    ) = with(density) {
        bounds = PlayerLayoutBounds.calculate(
            roomPx = roomAboveBar.toPx(),
            minimumGapPx = MinGapAboveBar.toPx(),
            heightPx = screenHeightPx,
            defaultCover = CoverRegionFraction,
            minimumCover = MinCoverRegionFraction,
            maximumCover = MaxCoverRegionFraction,
            growthCapPx = CardGrowthMax.toPx(),
        )
        this@PlayerLayoutTweaks.controlsMovable = controlsMovable
        this@PlayerLayoutTweaks.cardGrowable = cardGrowable
    }

    fun cardGrowth(): Float = bounds.cardGrowth(growth, cardGrowable)

    fun controlsOffset(): Float = bounds.controlOffset(shift, cardGrowth(), controlsMovable)

    internal fun canMoveControls(up: Boolean): Boolean =
        if (up) controlsOffset() > bounds.minimumShift + 0.5f
        else controlsOffset() < bounds.controlLimit(cardGrowth()) - 0.5f

    internal fun canGrowCard(taller: Boolean): Boolean =
        if (taller) cardGrowth() < bounds.growthLimit() - 0.5f else cardGrowth() > 0.5f

    /** picks [part] up, or puts down whatever was held (and saves where it went) */
    internal fun hold(part: HeldPart?) {
        val wasHeld = held != null
        held = part
        if (part != null) lastHeld = part
        if (part == null && wasHeld) save(shift, growth)
    }

    /** moves the controls with the finger; true when they're stopped at an end */
    internal fun dragControls(dy: Float): Boolean {
        if (!dy.isFinite()) return true
        val wanted = controlsOffset() + dy
        val placed = wanted.coerceIn(bounds.minimumShift, bounds.controlLimit(cardGrowth()))
        shift = placed
        return placed != wanted
    }

    /** pulls the card taller (finger up) or shorter (finger down); true when it's stopped at an end */
    internal fun dragCard(dy: Float): Boolean {
        if (!dy.isFinite()) return true
        val wanted = cardGrowth() - dy
        val placed = wanted.coerceIn(0f, bounds.growthLimit())
        growth = placed
        return placed != wanted
    }
}

/** The flagship's held-and-dragged layout, kept in the settings. */
@Composable
fun rememberPlayerLayoutTweaks(): PlayerLayoutTweaks {
    val density = LocalDensity.current
    val (shiftDp, saveShiftDp) = rememberPreference(PlayerControlsShiftKey, 0f)
    val (growthDp, saveGrowthDp) = rememberPreference(PlayerCardGrowthKey, 0f)
    // seeded straight away, so the player opens laid out where it was left
    val tweaks = remember {
        PlayerLayoutTweaks().apply {
            shift = shiftDp * density.density
            growth = growthDp * density.density
        }
    }
    tweaks.save = { shift, growth ->
        saveShiftDp(shift / density.density)
        saveGrowthDp(growth / density.density)
    }
    // the settings arriving later (or changed elsewhere), unless a finger is moving the part
    LaunchedEffect(shiftDp, growthDp, density) {
        if (tweaks.held != null) return@LaunchedEffect
        tweaks.shift = shiftDp * density.density
        tweaks.growth = growthDp * density.density
    }
    return tweaks
}
