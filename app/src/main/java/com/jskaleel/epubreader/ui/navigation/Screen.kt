package com.jskaleel.epubreader.ui.navigation

/**
 * Created by Khaleel Jageer on 28/11/22.
 */
sealed class Screen(val route: String) {
    object BookSelf : Screen("book_self")
}