package com.sovia.music.importer

import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.mochyy.mochymusic.db.entities.SongEntity
import java.io.File

object LocalMissingFiles {
    fun find(songs:List<SongEntity>,scan:FolderScan):List<SongEntity> {
        val present=HashSet<String>()
        for(file in scan.files) LocalFolders.documentKey(file.uri)?.let{present.add(it)}
        return buildList {
            for(song in songs) {
                val uri=song.localUri?.toUri() ?: continue
                val gone=try { missing(uri,scan,present) } catch(_:Exception) { false }
                if(gone) add(song)
            }
        }
    }

    private fun missing(uri:Uri,scan:FolderScan,present:Set<String>):Boolean {
        return when(uri.scheme) {
            "file"->{
                val path=uri.path ?: return false
                val file=File(path)
                val parent=file.parentFile ?: return false
                parent.isDirectory&&parent.canRead()&&!file.exists()
            }
            "content"->{
                val tree=LocalFolders.treeKey(uri) ?: return false
                val document=LocalFolders.documentKey(uri) ?: return false
                if(tree !in scan.readTrees || document in present) return false
                val name=DocumentsContract.getDocumentId(uri).substringAfterLast('/')
                LocalFileNames.canPlay(name)
            }
            else->false
        }
    }
}
