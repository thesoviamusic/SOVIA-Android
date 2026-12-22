package com.sovia.music.playback

import android.content.Context
import android.provider.MediaStore
import androidx.annotation.StringRes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import com.sovia.music.R
import com.sovia.music.importer.DeviceMusicScanner
import java.io.FileNotFoundException
import java.util.Collections
import java.util.IdentityHashMap

enum class LocalFileProblem(@StringRes val message:Int) {
    Gone(R.string.local_error_file_gone),
    AccessLost(R.string.local_error_access_lost),
    NoPermission(R.string.local_error_permission),
    Format(R.string.local_error_format),
    Damaged(R.string.local_error_damaged);
    companion object {
        fun of(context:Context,item:MediaItem?,error:PlaybackException):LocalFileProblem? {
            val uri=item?.localConfiguration?.uri
            if(item?.mediaId?.startsWith("LOCAL_")!=true &&
                (uri==null||!LocalBypassDataSource.isOnPhone(uri))) return null
            var missing=false
            var denied=false
            val seen=Collections.newSetFromMap(IdentityHashMap<Throwable,Boolean>())
            var cause:Throwable?=error
            while(cause!=null&&seen.size<64&&seen.add(cause)) {
                if(cause is FileNotFoundException) missing=true
                if(cause is SecurityException) denied=true
                cause=cause.cause
            }
            return when {
                error.errorCode==PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND||missing->Gone
                error.errorCode==PlaybackException.ERROR_CODE_IO_NO_PERMISSION||denied->
                    if(uri?.authority==MediaStore.AUTHORITY&&!DeviceMusicScanner.hasAccess(context)) NoPermission else AccessLost
                error.errorCode==PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED->Format
                error.errorCode==PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED->Damaged
                else->null
            }
        }
    }
}
