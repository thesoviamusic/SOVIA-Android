// NavControllerUtils.kt

package com.sovia.music.ui.utils

import androidx.navigation.NavController
import com.sovia.music.ui.screens.Screens

fun NavController.backToMain() {
    val mainRoutes = Screens.MainScreens.mapTo(HashSet()) { it.route }

    while (previousBackStackEntry != null &&
        currentBackStackEntry?.destination?.route !in mainRoutes
    ) {
        if (!popBackStack()) break
    }
}
