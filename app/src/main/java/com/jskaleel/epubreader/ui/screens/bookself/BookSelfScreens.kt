package com.jskaleel.epubreader.ui.screens.bookself

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Divider
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Created by Khaleel Jageer on 27/11/22.
 */
@Composable
fun BookSelfScreen(books: List<Book>, onItemClick: (String) -> Unit) {

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
    ) {
        items(books) { book ->
            BookItem(book.name) {
                onItemClick(book.path)
            }
        }
    }
}

@Composable
fun BookItem(name: String, onItemClick: () -> Unit) {
    Column {
        Text(
            text = name,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onItemClick() }
                .padding(vertical = 16.dp)
        )
        Divider()
    }
}
