package com.sovia.music.importer

import android.content.Context
import android.net.Uri
import com.sovia.music.importer.LocalFileNames.Kind
import com.sovia.music.lyrics.LyricsUtils
import com.sovia.music.songedit.LyricsFileReader
import java.io.ByteArrayOutputStream

data class LocalFile(val uri:Uri,val name:String?,val lyrics:Uri?=null,val cover:Uri?=null)
class NamedFile(val uri:Uri,val name:String,val kind:Kind)

object LocalSidecars {
    private const val MaxCoverBytes=20*1024*1024
    fun pair(files:List<NamedFile>,picked:Boolean):List<LocalFile> {
        val songs=files.filter{it.kind==Kind.Audio}
        if(songs.isEmpty()) return emptyList()
        val lyrics=files.filter{it.kind==Kind.Lyrics}
        val images=files.filter{it.kind==Kind.Image}
        val lyricsByName=HashMap<String,NamedFile>()
        for(file in lyrics) {
            val key=LocalFileNames.matchKey(file.name)
            val old=lyricsByName[key]
            if(old==null||(old.name.endsWith(".txt",true)&&!file.name.endsWith(".txt",true))) lyricsByName[key]=file
        }
        val imageByName=images.associateBy{LocalFileNames.matchKey(it.name)}
        val own=songs.mapNotNullTo(HashSet()){imageByName[LocalFileNames.matchKey(it.name)]}
        val shared=images.mapNotNull{image->LocalFileNames.folderCoverRank(image.name)?.let{image to it}}
            .minByOrNull{it.second}?.first ?: (images-own).singleOrNull()?.takeIf{picked}
        val lone=lyrics.singleOrNull()?.takeIf{picked&&songs.size==1}
        return songs.map{song->
            val key=LocalFileNames.matchKey(song.name)
            LocalFile(song.uri,song.name,(lyricsByName[key]?:lone)?.uri,(imageByName[key]?:shared)?.uri)
        }
    }
    fun pairPicked(context:Context,uris:List<Uri>):FolderScan {
        var rejected=0
        val named=buildList {
            for(uri in uris.distinct()) {
                val name=LocalFileNames.of(context,uri).orEmpty()
                val mime=runCatching{context.contentResolver.getType(uri)}.getOrNull()
                val kind=LocalFileNames.kind(name,mime)
                if(kind==Kind.Audio&&!LocalFileNames.canPlay(name,mime)){rejected++;continue}
                add(NamedFile(uri,name,kind))
            }
        }
        return FolderScan(pair(named,true),unplayable=rejected)
    }
    fun betterLyrics(embedded:String?,beside:String?):String? {
        if(embedded.isNullOrBlank()) return beside ?: embedded
        if(beside.isNullOrBlank()) return embedded
        return if(LyricsUtils.syncKind(embedded)>LyricsUtils.syncKind(beside)) embedded else beside
    }
    suspend fun readLyrics(context:Context,uri:Uri):String?=LyricsFileReader.read(context,uri)?.text
    fun readCover(context:Context,uri:Uri):ByteArray? = try {
        context.contentResolver.openInputStream(uri)?.use{input->
            val out=ByteArrayOutputStream()
            val buffer=ByteArray(64*1024)
            while(true) {
                val n=input.read(buffer)
                if(n<0) break
                if(n==0) {
                    val single=input.read()
                    if(single<0) break
                    if(out.size()==MaxCoverBytes) return@use null
                    out.write(single)
                } else {
                    if(n>MaxCoverBytes-out.size()) return@use null
                    out.write(buffer,0,n)
                }
            }
            out.toByteArray().takeIf{it.isNotEmpty()}
        }
    } catch(_:Exception){null}
}
