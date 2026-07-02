package com.jskaleel.reader.presentation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jskaleel.reader.presentation.SearchResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSheet(
    query: String,
    results: List<SearchResult>,
    isSearching: Boolean,
    colors: ChromeColors,
    onQueryChanged: (String) -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.background) {
        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChanged,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("தேடல்…") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.onBackground,
                    unfocusedTextColor = colors.onBackground,
                    focusedBorderColor = colors.accent,
                ),
            )
        }

        SearchStatusRow(query = query, resultCount = results.size, isSearching = isSearching, colors = colors)

        LazyColumn(
            modifier = Modifier.navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            items(results) { result ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(result.locatorJson) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    androidx.compose.foundation.layout.Column {
                        if (result.chapterTitle.isNotBlank()) {
                            Text(text = result.chapterTitle, color = colors.accent, fontSize = 11.sp)
                        }
                        Text(text = result.snippet, color = colors.onBackground, fontSize = 13.sp)
                    }
                }
                HorizontalDivider(color = colors.divider)
            }
        }
    }
}

@Composable
private fun SearchStatusRow(
    query: String,
    resultCount: Int,
    isSearching: Boolean,
    colors: ChromeColors,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val label = when {
            query.isBlank() -> ""
            isSearching && resultCount == 0 -> "தேடுகிறது…"
            resultCount == 0 -> "முடிவுகள் இல்லை"
            else -> "$resultCount முடிவுகள்"
        }
        if (label.isNotEmpty()) {
            Text(text = label, color = colors.onBackgroundMuted, fontSize = 12.sp)
        }
        if (isSearching) {
            Box(modifier = Modifier.padding(start = 8.dp)) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = colors.accent,
                )
            }
        }
    }
}
