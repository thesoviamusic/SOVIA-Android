package com.sovia.music.car.screens

import androidx.car.app.Screen
import androidx.car.app.model.*
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import com.sovia.music.R
import com.sovia.music.car.CarApp
import com.sovia.music.car.CarShelf
import kotlinx.coroutines.*

@UnstableApi
class CarShelfScreen(private val app:CarApp,private val shelf:CarShelf):Screen(app.carContext) {
    private val songs=shelf.songs.take(app.listLimit.coerceAtLeast(0))
    private val lists=shelf.collections.take(app.gridLimit.coerceAtLeast(0))
    private data class Covers(val songs:List<CarIcon>,val lists:List<CarIcon>)
    private var covers:Covers?=null
    init {
        lifecycleScope.launch {
            covers=try {
                coroutineScope {
                    val a=async{app.images.covers(songs.map{it.thumbnail})}
                    val b=async{app.images.covers(lists.map{it.thumbnail})}
                    Covers(a.await(),b.await())
                }
            } catch(e:CancellationException){throw e}
            catch(_:Exception){Covers(List(songs.size){app.images.placeholder},List(lists.size){app.images.placeholder})}
            invalidate()
        }
    }
    override fun onGetTemplate():Template {
        val header=Header.Builder().setStartHeaderAction(Action.BACK).setTitle(shelf.title.ifBlank{"–"}).build()
        val template=SectionedItemTemplate.Builder().setHeader(header)
        val images=covers ?: return template.setLoading(true).build()
        if(lists.isNotEmpty()) template.addSection(coverGrid().setItems(lists.mapIndexed{index,item->
            collectionTile(item.title,item.subtitle,images.lists[index]){app.push(CarSongsScreen(app,item.title,item.songs))}
        }).build())
        if(songs.isNotEmpty()) template.addSection(RowSection.Builder().setItems(songs.mapIndexed{index,song->
            songRow(song,images.songs[index]){app.play(app.catalog.radio(song))}
        }).build())
        if(songs.isEmpty()&&lists.isEmpty())
            template.addSection(RowSection.Builder().setNoItemsMessage(app.string(R.string.car_list_empty)).build())
        return template.addAction(app.playerButton()).build()
    }
}
