// UtilExt.kt

package com.sovia.music.extensions

import kotlinx.coroutines.CancellationException

fun <T> tryOrNull(block: () -> T): T? =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
