/*
 * Stateless chrome pieces: TopBar, BottomToolbar, and the four sheets (Display, TOC, Search,
 * Marks). All Tamil labels and the layout follow the FTE mockup. These are intentionally simple
 * Material3 compositions — they receive a ReaderColors snapshot and emit intent callbacks.
 */
package com.jskaleel.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jskaleel.reader.api.ReaderFeatures
import com.jskaleel.reader.api.ReaderFontFamily
import com.jskaleel.reader.api.ReaderTextAlign
import com.jskaleel.reader.api.ReaderTheme
import com.jskaleel.reader.engine.DisplaySettings
import com.jskaleel.reader.engine.ReaderUiState
import com.jskaleel.reader.engine.SearchResult
import com.jskaleel.reader.engine.TocEntry

@Composable
internal fun TopBar(
    title: String,
    chapter: String,
    bookmarked: Boolean,
    colors: ReaderColors,
    features: ReaderFeatures,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onBookmark: () -> Unit,
) {
    Surface(color = colors.chrome, tonalElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = colors.onChrome) }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(title, color = colors.onChrome, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (chapter.isNotEmpty()) {
                    Text(chapter, color = colors.subtle, fontSize = 12.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
            if (features.search) IconButton(onSearch) { Icon(Icons.Filled.Search, null, tint = colors.onChrome) }
            if (features.bookmarks) IconButton(onBookmark) {
                Icon(
                    if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, null,
                    tint = if (bookmarked) colors.accent else colors.onChrome,
                )
            }
        }
    }
}

@Composable
internal fun BottomToolbar(
    colors: ReaderColors,
    features: ReaderFeatures,
    onToc: () -> Unit,
    onDisplay: () -> Unit,
    onTts: () -> Unit,
    onMarks: () -> Unit,
) {
    Surface(color = colors.chrome, tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().height(64.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (features.tableOfContents) ToolbarItem("உள்ளடக்கம்", colors, onToc) {
                Icon(Icons.AutoMirrored.Filled.List, null, tint = colors.onChrome)
            }
            ToolbarItem("காட்சி", colors, onDisplay) {
                Text("Aa", color = colors.onChrome, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            if (features.tts) ToolbarItem("வாசி", colors, onTts) {
                Icon(Icons.Filled.Headphones, null, tint = colors.onChrome)
            }
            ToolbarItem("குறிப்புகள்", colors, onMarks) {
                Icon(Icons.Filled.Bookmarks, null, tint = colors.onChrome)
            }
        }
    }
}

@Composable
private fun ToolbarItem(label: String, colors: ReaderColors, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Spacer(Modifier.height(4.dp))
        Text(label, color = colors.subtle, fontSize = 11.sp)
    }
}

// ---------- Display sheet (காட்சி அமைப்பு) ----------

@Composable
internal fun DisplaySheet(current: DisplaySettings, colors: ReaderColors, onChange: (DisplaySettings) -> Unit) {
    Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 8.dp)) {
        SheetTitle("காட்சி அமைப்பு", colors)

        Label("தீம்", colors)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ReaderTheme.entries.forEach { th ->
                ThemeDot(th, th == current.theme, colors) { onChange(current.copy(theme = th)) }
            }
        }
        Spacer(Modifier.height(18.dp))

        Label("எழுத்து அளவு", colors)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton("அ", 15.sp, colors) {
                onChange(current.copy(fontSizePt = (current.fontSizePt - 1).coerceAtLeast(DisplaySettings.FONT_MIN)))
            }
            Slider(
                value = current.fontSizePt.toFloat(),
                onValueChange = { onChange(current.copy(fontSizePt = it.toInt())) },
                valueRange = DisplaySettings.FONT_MIN.toFloat()..DisplaySettings.FONT_MAX.toFloat(),
                colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            StepButton("அ", 24.sp, colors) {
                onChange(current.copy(fontSizePt = (current.fontSizePt + 1).coerceAtMost(DisplaySettings.FONT_MAX)))
            }
        }
        Spacer(Modifier.height(18.dp))

        Label("எழுத்துரு", colors)
        SegmentedRow(
            options = ReaderFontFamily.entries.map { it to it.displayName() },
            selected = current.fontFamily,
            colors = colors,
        ) { onChange(current.copy(fontFamily = it)) }
        Spacer(Modifier.height(18.dp))

        Label("வரி இடைவெளி", colors)
        SegmentedRow(
            options = listOf(1.2 to "சுருக்கம்", 1.5 to "இயல்பு", 1.9 to "தளர்வு"),
            selected = current.lineHeight,
            colors = colors,
        ) { onChange(current.copy(lineHeight = it)) }
        Spacer(Modifier.height(18.dp))

        Label("சீரமைப்பு", colors)
        SegmentedRow(
            options = listOf(
                ReaderTextAlign.START to "↤", ReaderTextAlign.JUSTIFY to "≣",
                ReaderTextAlign.CENTER to "↔", ReaderTextAlign.END to "↦",
            ),
            selected = current.textAlign,
            colors = colors,
        ) { onChange(current.copy(textAlign = it)) }
        Spacer(Modifier.height(18.dp))

        Label("ஓரம்", colors)
        SegmentedRow(
            options = listOf(0.2 to "சிறியது", 0.5 to "நடுத்தரம்", 0.9 to "பெரியது"),
            selected = current.margin,
            colors = colors,
        ) { onChange(current.copy(margin = it)) }
    }
}

private fun ReaderFontFamily.displayName() = when (this) {
    ReaderFontFamily.ORIGINAL -> "இயல்பு"
    ReaderFontFamily.SANS -> "Sans"
    ReaderFontFamily.SERIF -> "Serif"
    ReaderFontFamily.DYSLEXIC -> "Dys"
}

@Composable
private fun <T> SegmentedRow(
    options: List<Pair<T, String>>,
    selected: T,
    colors: ReaderColors,
    onPick: (T) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.divider).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                    .background(if (active) colors.chrome else Color.Transparent)
                    .clickable { onPick(value) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (active) colors.accent else colors.onChrome,
                    fontSize = 13.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun ThemeDot(theme: ReaderTheme, active: Boolean, colors: ReaderColors, onClick: () -> Unit) {
    val bg = when (theme) {
        ReaderTheme.LIGHT -> Color(0xFFFBF7EF)
        ReaderTheme.SEPIA -> Color(0xFFF4ECD8)
        ReaderTheme.DARK -> Color(0xFF1C1B1A)
        ReaderTheme.BLACK -> Color(0xFF000000)
    }
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(bg)
            .border(if (active) 2.dp else 1.dp, if (active) colors.accent else colors.divider, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("அ", color = if (theme == ReaderTheme.LIGHT || theme == ReaderTheme.SEPIA) Color(0xFF20201E) else Color(0xFFE6E2D8))
    }
}

@Composable
private fun StepButton(glyph: String, size: androidx.compose.ui.unit.TextUnit, colors: ReaderColors, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(colors.divider).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(glyph, fontSize = size, fontWeight = FontWeight.Bold, color = colors.onChrome) }
}

// ---------- TOC sheet (உள்ளடக்கம்) ----------

@Composable
internal fun TocSheet(toc: List<TocEntry>, colors: ReaderColors, onGo: (TocEntry) -> Unit) {
    SheetTitle("உள்ளடக்கம்", colors)
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
        items(toc) { entry ->
            Text(
                entry.title,
                color = colors.onChrome,
                fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth().clickable { onGo(entry) }
                    .padding(start = (18 + entry.depth * 16).dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            HorizontalDivider(color = colors.divider)
        }
    }
}

// ---------- Search sheet ----------

@Composable
internal fun SearchSheet(
    query: String,
    results: List<SearchResult>,
    colors: ReaderColors,
    onQuery: (String) -> Unit,
    onPick: (String) -> Unit,
) {
    var text by remember(query) { mutableStateOf(query) }
    Column(Modifier.padding(horizontal = 18.dp)) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.divider)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            BasicTextField(
                value = text,
                onValueChange = { text = it; onQuery(it) },
                singleLine = true,
                cursorBrush = SolidColor(colors.accent),
                textStyle = TextStyle(color = colors.onChrome, fontSize = 15.sp),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (text.isEmpty()) Text("புத்தகத்தில் தேடு", color = colors.subtle, fontSize = 15.sp)
                    inner()
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        Text("${results.size} முடிவுகள்", color = colors.subtle, fontSize = 12.sp)
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
            items(results) { r ->
                Column(
                    Modifier.fillMaxWidth().clickable { onPick(r.locatorJson) }.padding(vertical = 12.dp),
                ) {
                    if (r.chapter.isNotEmpty())
                        Text(r.chapter, color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(r.snippet, color = colors.onChrome, fontSize = 14.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = colors.divider)
            }
        }
    }
}

// ---------- Marks sheet (எனது குறிப்புகள்) ----------

@Composable
internal fun MarksSheet(
    state: ReaderUiState,
    colors: ReaderColors,
    onGo: (String) -> Unit,
    onDeleteHighlight: (String) -> Unit,
) {
    var tab by remember { mutableStateOf(0) } // 0 highlights, 1 notes, 2 bookmarks
    SheetTitle("எனது குறிப்புகள்", colors)
    SegmentedRow(
        options = listOf(0 to "சிறப்பு", 1 to "குறிப்பு", 2 to "புத்தகக்குறி"),
        selected = tab, colors = colors,
    ) { tab = it }
    Spacer(Modifier.height(8.dp))

    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp).padding(horizontal = 18.dp)) {
        when (tab) {
            0 -> items(state.highlights) { hl ->
                MarkRow(hl.quote, hl.note, Color(hl.tint), colors, { onGo(hl.locatorJson) }) { onDeleteHighlight(hl.id) }
            }
            1 -> items(state.highlights.filter { it.note != null }) { hl ->
                MarkRow(hl.note ?: "", hl.quote, Color(hl.tint), colors, { onGo(hl.locatorJson) }) { onDeleteHighlight(hl.id) }
            }
            else -> items(state.bookmarks) { bm ->
                MarkRow(bm.label, null, colors.accent, colors, { onGo(bm.locatorJson) }, null)
            }
        }
    }
}

@Composable
private fun MarkRow(
    primary: String,
    secondary: String?,
    bar: Color,
    colors: ReaderColors,
    onGo: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(38.dp).clip(RoundedCornerShape(2.dp)).background(bar))
        Column(Modifier.weight(1f).clickable(onClick = onGo).padding(horizontal = 12.dp)) {
            Text(primary, color = colors.onChrome, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (secondary != null)
                Text(secondary, color = colors.subtle, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onDelete != null) IconButton(onDelete) { Icon(Icons.Filled.DeleteOutline, null, tint = colors.subtle) }
    }
    HorizontalDivider(color = colors.divider)
}

// ---------- shared ----------

@Composable
private fun SheetTitle(text: String, colors: ReaderColors) {
    Text(text, color = colors.onChrome, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp))
}

@Composable
private fun Label(text: String, colors: ReaderColors) {
    Text(text, color = colors.subtle, fontSize = 13.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(bottom = 10.dp))
}
