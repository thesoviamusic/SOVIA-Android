package com.sovia.music.ui.screens.search

/** Hysteresis avoids toggling the header while scrolling within its dead band. */
internal object SearchCollapsePolicy {
    fun next(previous: Boolean,offset: Float,enter: Float,exit: Float,pastFirst: Boolean): Boolean =
        when {
            pastFirst -> true
            !offset.isFinite() -> previous
            offset > enter -> true
            offset < exit -> false
            else -> previous
        }
}
