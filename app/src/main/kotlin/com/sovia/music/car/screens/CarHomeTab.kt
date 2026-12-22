// CarHomeTab.kt

package com.sovia.music.car.screens

import androidx.car.app.model.CarIcon
import androidx.car.app.model.RowSection
import androidx.car.app.model.SectionedItemTemplate
import androidx.car.app.model.Template
import androidx.media3.common.util.UnstableApi
import com.sovia.music.R
import com.sovia.music.car.CarApp
import com.sovia.music.car.CarShelf
import com.sovia.music.car.CarSong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

// the phone's home on the car: quick picks to play straight away, then the categories to open
@UnstableApi
internal class CarHomeTab(app: CarApp) : CarDataTab<CarHomeTab.Data>(app, "home", R.string.car_tab_home, R.drawable.home) {
    class Data(
        val picks: List<CarSong>,
        val pickCovers: List<CarIcon>,
        val shelves: List<CarShelf>,
        val shelfCovers: List<CarIcon>,
    )

    override suspend fun fetch(): Data = coroutineScope {
        val picks = async { app.catalog.quickPicks().take(app.gridLimit) }
        // youtube may be out of reach in a tunnel, the quick picks still come from the phone itself
        val shelves = async {
            try { app.catalog.shelves().take(app.gridLimit.coerceAtLeast(0)) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { emptyList() }
        }
        val songs = picks.await()
        val rows = shelves.await()
        val songCovers = async { app.images.covers(songs.map { it.thumbnail }) }
        val shelfCovers = async { app.images.covers(rows.map { it.thumbnail }) }
        Data(songs, songCovers.await(), rows, shelfCovers.await())
    }

    override fun empty() = Data(emptyList(), emptyList(), emptyList(), emptyList())

    override fun build(data: Data): Template {
        val template = SectionedItemTemplate.Builder()
        if (data.picks.isNotEmpty()) {
            val tiles = data.picks.mapIndexed { index, song -> songTile(song, data.pickCovers[index]) { app.play(app.catalog.radio(song)) } }
            template.addSection(coverGrid().setTitle(app.string(R.string.car_quick_picks)).setItems(tiles).build())
        }
        if (data.shelves.isNotEmpty()) {
            val tiles = data.shelves.mapIndexed { index, shelf ->
                collectionTile(shelf.title, null, data.shelfCovers[index]) { app.push(CarShelfScreen(app, shelf)) }
            }
            template.addSection(coverGrid().setTitle(app.string(R.string.car_categories)).setItems(tiles).build())
        }
        if (data.picks.isEmpty() && data.shelves.isEmpty()) {
            template.addSection(RowSection.Builder().setNoItemsMessage(app.string(R.string.car_home_empty)).build())
        }
        return template.addAction(app.playerButton()).build()
    }

    override fun loadingTemplate(): Template = SectionedItemTemplate.Builder().setLoading(true).build()
}
