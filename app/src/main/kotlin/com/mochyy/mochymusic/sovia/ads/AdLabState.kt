package com.mochyy.mochymusic.sovia.ads

/** Offline-only QA model; never grants entitlements, requests ads or calculates revenue. */
internal enum class AdPlacement(val title: String) {
    AUDIO("Audio break (2 × 15 s)"), NOW_PLAYING("Now Playing artwork"), SEARCH("Search"),
    HOME("Home feed"), PROMOTIONAL_POPUP("Promotional popup"), FULL_SCREEN("Full-screen promotion"),
    SPONSORED_PLAYLIST("Sponsored playlist"), SPONSORED_SESSION("Sponsored session"),
    ARTIST_ALBUM("Artist / album promotion"), CONCERT_EVENT("Concert / event"),
    BRAND_TAKEOVER("Brand takeover"), CAROUSEL("Carousel"), MUTED_VIDEO("Muted video"),
    PLAYLIST_DISPLAY("Playlist display")
}
internal enum class AdCategory { MUSIC, CULTURE, EDUCATION, OTHER, ADULT, GAMBLING, UNKNOWN }
internal data class AdLabState(
    val premium: Boolean = false,
    val completed: Int = 0,
    val active: AdPlacement? = null,
    val impressions: Int = 0,
    val dismissed: Int = 0,
    val audioCompleted: Int = 0,
) {
    companion object {
        const val SONG_INTERVAL = 4
        const val AUDIO_SECONDS = 30
        private val permitted = setOf(AdCategory.MUSIC, AdCategory.CULTURE, AdCategory.EDUCATION)
        fun categoryAllowed(category: AdCategory) = category in permitted
    }
    val ready: Boolean get() = !premium && active == null && completed >= SONG_INTERVAL
    fun setPremium(enabled: Boolean) =
        if (enabled == premium) this else copy(premium = enabled, completed = 0, active = null)
    fun songCompleted() = if (premium || active != null) this
        else copy(completed = (completed + 1).coerceAtMost(SONG_INTERVAL))
    fun show(placement: AdPlacement, category: AdCategory) =
        if (!ready || !categoryAllowed(category)) this
        else copy(active = placement, completed = 0, impressions = impressions + 1)
    fun dismiss() = if (active == null) this else copy(active = null, dismissed = dismissed + 1)
    fun finishAudio() = if (active != AdPlacement.AUDIO) this
        else copy(active = null, audioCompleted = audioCompleted + 1)
}
