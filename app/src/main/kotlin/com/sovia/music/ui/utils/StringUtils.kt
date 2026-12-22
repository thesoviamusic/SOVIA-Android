package com.sovia.music.ui.utils

import java.text.DecimalFormat

private val units=arrayOf("B","KB","MB","GB","TB","PB")

fun formatFileSize(sizeBytes: Long): String {
    // Unsigned magnitude also handles Long.MIN_VALUE exactly.
    var magnitude=if(sizeBytes<0) (0uL-sizeBytes.toULong()) else sizeBytes.toULong()
    var unit=0
    while(magnitude>900uL && unit<units.lastIndex) { magnitude/=1024uL;unit++ }
    return buildString {
        if(sizeBytes<0) append('-')
        append(magnitude);append(' ');append(units[unit])
    }
}

fun numberFormatter(n: Int): String =
    DecimalFormat("#,###").format(n).replace(',','.')
