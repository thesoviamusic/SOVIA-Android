package com.sovia.music.module.api

import com.mochyy.mochymusic.module.AccountState as LegacyAccountState
import com.mochyy.mochymusic.module.LookSetting as LegacyLookSetting
import com.mochyy.mochymusic.module.MochyModule as LegacyModule
import com.mochyy.mochymusic.module.ModuleInfo as LegacyModuleInfo
import com.mochyy.mochymusic.module.SourceModule as LegacySourceModule
import com.mochyy.mochymusic.module.TrackQuery as LegacyTrackQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoviaModuleApiCompatibilityTest {
    private class ExampleSource : SourceModule {
        override val info = ModuleInfo(
            id = "compat-test",
            name = "Compatibility test",
            version = "1",
            description = "Checks the legacy source aliases.",
        )
        override fun attach(host: ModuleHost) = Unit
        override suspend fun resolve(track: TrackQuery, picks: Map<String, String>) =
            ResolveResult.NotFound(track.title)
        override suspend fun diagnose(
            track: TrackQuery,
            picks: Map<String, String>,
            report: (DiagnosticStep) -> Unit,
        ) = ResolveResult.NotFound(track.title)
    }

    @Test
    fun legacyModuleNamesResolveToSoviaContractTypes() {
        val source: LegacySourceModule = ExampleSource()
        val module: LegacyModule = source
        val legacyInfo: LegacyModuleInfo = module.info
        val legacyTrack = LegacyTrackQuery("Test", listOf("SOVIA"))
        val state: LegacyAccountState = LegacyAccountState.SignedOut

        assertEquals("compat-test", legacyInfo.id)
        assertEquals("Test", legacyTrack.title)
        assertTrue(module is SoviaModule)
        assertTrue(state is AccountState)
        assertEquals("playerStyle", LegacyLookSetting.PLAYER_STYLE)
    }
}
