@file:Suppress("unused")

package com.mochyy.mochymusic.module

/**
 * Compatibility aliases for source modules that still import the historical API package.
 * New SOVIA modules should import com.sovia.music.module.api directly.
 */

typealias ModuleInfo = com.sovia.music.module.api.ModuleInfo
typealias ModuleFeature = com.sovia.music.module.api.ModuleFeature
typealias ModuleArt = com.sovia.music.module.api.ModuleArt
typealias FieldKind = com.sovia.music.module.api.FieldKind
typealias ModuleField = com.sovia.music.module.api.ModuleField
typealias ModuleFields = com.sovia.music.module.api.ModuleFields
typealias ModuleHost = com.sovia.music.module.api.ModuleHost
typealias ModuleStorage = com.sovia.music.module.api.ModuleStorage
typealias HttpRequest = com.sovia.music.module.api.HttpRequest
typealias HttpResponse = com.sovia.music.module.api.HttpResponse
typealias TrackQuery = com.sovia.music.module.api.TrackQuery
typealias SignInSpec = com.sovia.music.module.api.SignInSpec
typealias AccountState = com.sovia.music.module.api.AccountState
typealias StreamOption = com.sovia.music.module.api.StreamOption
typealias ModuleChoice = com.sovia.music.module.api.ModuleChoice
typealias StreamFormat = com.sovia.music.module.api.StreamFormat
typealias MatchedTrack = com.sovia.music.module.api.MatchedTrack
typealias SourceStream = com.sovia.music.module.api.SourceStream
typealias StreamDrm = com.sovia.music.module.api.StreamDrm
typealias LicenseServer = com.sovia.music.module.api.LicenseServer
typealias ResolveResult = com.sovia.music.module.api.ResolveResult
typealias DiagnosticStep = com.sovia.music.module.api.DiagnosticStep
typealias MochyModule = com.sovia.music.module.api.SoviaModule
typealias SourceModule = com.sovia.music.module.api.SourceModule
typealias ModuleServer = com.sovia.music.module.api.ModuleServer
typealias ServerProblem = com.sovia.music.module.api.ServerProblem
typealias ServerListModule = com.sovia.music.module.api.ServerListModule
typealias ModuleItem = com.sovia.music.module.api.ModuleItem
typealias ItemProblem = com.sovia.music.module.api.ItemProblem
typealias ItemsAdded = com.sovia.music.module.api.ItemsAdded
typealias ItemListModule = com.sovia.music.module.api.ItemListModule
typealias LyricsModule = com.sovia.music.module.api.LyricsModule
typealias TrackMetadata = com.sovia.music.module.api.TrackMetadata
typealias MetadataModule = com.sovia.music.module.api.MetadataModule
typealias LookModule = com.sovia.music.module.api.LookModule
typealias SurfaceModule = com.sovia.music.module.api.SurfaceModule

const val MODULE_API_VERSION = com.sovia.music.module.api.MODULE_API_VERSION
const val NO_ACCOUNT_LABEL = com.sovia.music.module.api.NO_ACCOUNT_LABEL

object LookSetting {
    const val PLAYER_STYLE = com.sovia.music.module.api.LookSetting.PLAYER_STYLE
    const val HOME_STYLE = com.sovia.music.module.api.LookSetting.HOME_STYLE
    const val PLAYLIST_STYLE = com.sovia.music.module.api.LookSetting.PLAYLIST_STYLE
    const val COVER_ROUNDING = com.sovia.music.module.api.LookSetting.COVER_ROUNDING
    const val LYRICS_MOTION = com.sovia.music.module.api.LookSetting.LYRICS_MOTION
    const val BLUR = com.sovia.music.module.api.LookSetting.BLUR
    const val BLUR_QUALITY = com.sovia.music.module.api.LookSetting.BLUR_QUALITY
    const val BLUR_STRENGTH = com.sovia.music.module.api.LookSetting.BLUR_STRENGTH
    const val PROGRESSIVE_BLUR = com.sovia.music.module.api.LookSetting.PROGRESSIVE_BLUR
    const val ELEMENT_BLUR = com.sovia.music.module.api.LookSetting.ELEMENT_BLUR
    const val PURE_BLACK = com.sovia.music.module.api.LookSetting.PURE_BLACK
    const val ACCENT_COLOR = com.sovia.music.module.api.LookSetting.ACCENT_COLOR
    const val DYNAMIC_THEME = com.sovia.music.module.api.LookSetting.DYNAMIC_THEME
    const val PLAYER_BACKGROUND = com.sovia.music.module.api.LookSetting.PLAYER_BACKGROUND
    const val FLAGSHIP_BACKGROUND = com.sovia.music.module.api.LookSetting.FLAGSHIP_BACKGROUND
    const val IPOD_THEME = com.sovia.music.module.api.LookSetting.IPOD_THEME
    const val IPOD_WHEEL = com.sovia.music.module.api.LookSetting.IPOD_WHEEL
    const val BOTTOM_BAR = com.sovia.music.module.api.LookSetting.BOTTOM_BAR
}
