package com.sovia.music.ui.screens.profile

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import com.sovia.music.constants.ProfilePicUriKey
import com.sovia.music.constants.UsernameKey
import com.sovia.music.utils.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.io.File
import java.io.IOException

object ProfileStore {
    private const val PhotoPrefix="profile_pic_"
    private const val MaxPhotoBytes=20L*1024*1024
    private val lock=Mutex()

    fun copyPhoto(context:Context,uri:Uri):String? {
        var temporary:File?=null
        return try {
            val output=File.createTempFile(PhotoPrefix,".jpg",context.filesDir)
            temporary=output
            val source=context.contentResolver.openInputStream(uri) ?: throw IOException("Photo unavailable")
            source.use { input->
                output.outputStream().use { target->
                    val buffer=ByteArray(32*1024)
                    var total=0L
                    while(true) {
                        val count=input.read(buffer)
                        if(count<0) break
                        if(count==0) {
                            val b=input.read()
                            if(b<0) break
                            if(++total>MaxPhotoBytes) throw IOException("Photo too large")
                            target.write(b)
                        } else {
                            total+=count
                            if(total>MaxPhotoBytes) throw IOException("Photo too large")
                            target.write(buffer,0,count)
                        }
                    }
                    if(total==0L) throw IOException("Empty photo")
                    target.fd.sync()
                }
            }
            output.absolutePath
        } catch(e:Exception) {
            temporary?.delete()
            Timber.w(e,"Couldn't copy the profile picture")
            null
        }
    }

    suspend fun save(context:Context,name:String,photo:Uri?) = withContext(NonCancellable+Dispatchers.IO) {
        lock.withLock {
            val app=context.applicationContext
            val fresh=photo?.let{copyPhoto(app,it)}
            var previous:String?=null
            try {
                app.dataStore.edit { prefs->
                    prefs[UsernameKey]=name
                    if(fresh!=null) {
                        previous=prefs[ProfilePicUriKey]
                        prefs[ProfilePicUriKey]=fresh
                    }
                }
            } catch(e:Exception) {
                fresh?.let{deleteOldPhoto(app,it)}
                throw e
            }
            previous?.takeUnless{it==fresh}?.let{deleteOldPhoto(app,it)}
        }
    }

    private fun deleteOldPhoto(context:Context,path:String) {
        runCatching {
            val file=File(path)
            if(file.canonicalFile.parentFile==context.filesDir.canonicalFile &&
                file.name.startsWith(PhotoPrefix)) file.delete()
        }
    }
}
