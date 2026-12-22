package com.sovia.music.ui.utils

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.UriHandler
import com.sovia.music.R

fun UriHandler.safeOpenUri(context:Context,uri:String) {
    val value=uri.trim()
    if(value.isEmpty()) return
    try {
        val scheme=Uri.parse(value).scheme?.lowercase(java.util.Locale.ROOT)
        // Do not dispatch executable or local file schemes from an external link.
        if(scheme==null||scheme in setOf("javascript","data","file","content","intent"))
            throw IllegalArgumentException("Unsupported link")
        openUri(value)
    } catch(_:Exception) {
        Toast.makeText(context,context.getString(R.string.pc_error_no_app),Toast.LENGTH_SHORT).show()
    }
}
