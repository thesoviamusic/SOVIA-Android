package com.mochyy.mochymusic.sovia.ads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Debug-only visual QA; no actual playback or Premium state access. */
@Composable
internal fun SoviaAdLab(modifier: Modifier = Modifier) {
    if (!SoviaAdRuntime.enabled) return
    val runtime by SoviaAdRuntime.snapshot.collectAsState()
    var now by remember { mutableStateOf(SoviaAdRuntime.now()) }
    LaunchedEffect(Unit) {
        while (true) { now = SoviaAdRuntime.now(); delay(1000) }
    }
    var state by remember { mutableStateOf(AdLabState()) }
    var placement by remember { mutableStateOf(AdPlacement.HOME) }
    var category by remember { mutableStateOf(AdCategory.MUSIC) }
    var remaining by remember { mutableStateOf(0) }
    LaunchedEffect(state.active) {
        if (state.active == AdPlacement.AUDIO) {
            remaining = AdLabState.AUDIO_SECONDS
            while (remaining > 0) { delay(1000); remaining-- }
            state = state.finishAudio()
        } else remaining = 0
    }
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("SOVIA Ad Lab · PRIVATE QA ONLY", style = MaterialTheme.typography.titleMedium)
        Text("Private QA. No real ads, advertiser requests, revenue or playback interruption.",
            style = MaterialTheme.typography.bodySmall)
        Text("Actual playback completions: ${runtime.completed} / ${AdLabState.SONG_INTERVAL}")
        Text("Firebase plan: ${runtime.effectivePlan(now).name}")
        Text(if (runtime.eligible(now)) "Local policy threshold reached; delivery remains OFF."
             else "Local delivery eligibility blocked or threshold not reached.")
        val blockers = DisconnectedSoviaProvider.readiness.blockers(placement.requiredFormat(), runtime, now)
        Text("Live provider: disconnected", style = MaterialTheme.typography.titleSmall)
        Text("Delivery blockers: " + blockers.joinToString { it.name.replace('_', ' ').lowercase() },
            style = MaterialTheme.typography.bodySmall)
        Text("Simulation controls below are separate from the real account and playback state.",
            style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Simulated Premium", modifier = Modifier.weight(1f))
            Switch(checked = state.premium, onCheckedChange = { state = state.setPremium(it) })
        }
        Text("Completed songs: ${state.completed} / ${AdLabState.SONG_INTERVAL}")
        OutlinedButton(enabled = !state.premium && !state.ready && state.active == null,
            onClick = { state = state.songCompleted() }) { Text("Simulate completed song") }
        Text("Placement · ${AdPlacement.entries.size} formats", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(AdPlacement.entries.toList(), key = { it.name }) { candidate ->
                FilterChip(selected = placement == candidate, onClick = { placement = candidate },
                    label = { Text(candidate.title) })
            }
        }
        Text("Test category", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(AdCategory.entries.toList(), key = { it.name }) { candidate ->
                FilterChip(selected = category == candidate, onClick = { category = candidate },
                    label = { Text(candidate.name) })
            }
        }
        val allowed = AdLabState.categoryAllowed(category)
        Text(if (allowed) "Category allowed in local test" else "Category blocked")
        Button(enabled = state.ready && allowed, onClick = {
            state = state.show(placement, category)
            if (state.active == AdPlacement.AUDIO) remaining = AdLabState.AUDIO_SECONDS
        }) { Text("Preview test placement") }
        state.active?.let { active ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("TEST AD · NOT SPONSORED", style = MaterialTheme.typography.labelSmall)
                    Text(active.title, style = MaterialTheme.typography.titleLarge)
                    when (active) {
                        AdPlacement.AUDIO -> {
                            Text(if (remaining > 15) "Break 1 of 2" else "Break 2 of 2")
                            Text("Silent timer preview · ${remaining}s remaining")
                        }
                        AdPlacement.CAROUSEL -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Sample A", "Sample B", "Sample C")) { label ->
                                Surface(shape = RoundedCornerShape(12.dp)) {
                                    Text(label, modifier = Modifier.padding(24.dp))
                                }
                            }
                        }
                        AdPlacement.MUTED_VIDEO -> Text("Static video placeholder · no media loaded")
                        else -> Text("Local placement card · no advertiser content")
                    }
                    TextButton(onClick = { state = state.dismiss() }) { Text("Dismiss preview") }
                }
            }
        }
        Text("Local QA metrics", style = MaterialTheme.typography.titleSmall)
        Text("Previews: ${state.impressions} · Dismissed: ${state.dismissed} · Audio timers completed: ${state.audioCompleted}")
        TextButton(onClick = { state = AdLabState(); remaining = 0 }) { Text("Reset local test") }
    }
}
