package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BookBlock
import com.example.data.BookChapter
import com.example.data.LocalAppStrings
import com.example.data.ReaderLineSpacing
import com.example.data.ReaderThemeMode
import com.example.data.UserPrefs
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkOnBackground
import com.example.ui.theme.DarkOnSurfaceVariant
import com.example.ui.theme.DarkOutlineVariant
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.LightBackground
import com.example.ui.theme.LightOnBackground
import com.example.ui.theme.LightOnSurfaceVariant
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightSurface
import com.example.ui.theme.LoraFamily
import com.example.ui.theme.ManropeFamily
import com.example.ui.theme.SepiaBackground
import com.example.ui.theme.SepiaDivider
import com.example.ui.theme.SepiaMuted
import com.example.ui.theme.SepiaSurface
import com.example.ui.theme.SepiaText
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter

@Composable
fun BookReaderScreen(
    chapter: BookChapter,
    allChapters: List<BookChapter>,
    prefs: UserPrefs,
    isBookmarked: Boolean,
    initialBlockIndex: Int,
    onBack: () -> Unit,
    onOpenChapter: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onSaveProgress: (lastBlockIndex: Int, totalBlocks: Int) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onReaderThemeChange: (ReaderThemeMode) -> Unit,
    onUseSerifChange: (Boolean) -> Unit,
    onLineSpacingChange: (ReaderLineSpacing) -> Unit
) {
    BackHandler { onBack() }
    val s = LocalAppStrings.current

    val chapterIndex = remember(chapter.id, allChapters) {
        allChapters.indexOfFirst { it.id == chapter.id }
    }
    val prevChapter = if (chapterIndex > 0) allChapters[chapterIndex - 1] else null
    val nextChapter = if (chapterIndex >= 0 && chapterIndex < allChapters.lastIndex) allChapters[chapterIndex + 1] else null

    var showReaderSettings by remember { mutableStateOf(false) }
    val totalBlocks = chapter.blocks.size.coerceAtLeast(1)
    val safeInitialIndex = initialBlockIndex.coerceIn(0, (chapter.blocks.size - 1).coerceAtLeast(0))

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = safeInitialIndex
    )

    val latestSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestChapterSize by rememberUpdatedState(chapter.blocks.size)

    // Persist reading position only when scrolling settles (avoids spamming DB during fling)
    LaunchedEffect(chapter.id, chapter.blocks.size) {
        snapshotFlow { listState.isScrollInProgress }
            .filter { !it }
            .drop(1)
            .collect {
                val visible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: safeInitialIndex
                latestSaveProgress(visible.coerceAtMost(latestChapterSize), totalBlocks)
            }
    }

    // Save once when leaving the chapter
    DisposableEffect(chapter.id) {
        onDispose {
            val visible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: listState.firstVisibleItemIndex
            latestSaveProgress(visible.coerceAtMost(latestChapterSize), totalBlocks)
        }
    }

    val readProgress by remember(chapter.blocks.size) {
        derivedStateOf {
            if (chapter.blocks.isEmpty()) 0f
            else {
                val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                ((last + 1).toFloat() / chapter.blocks.size.toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    val paperBg: Color
    val barBg: Color
    val textColor: Color
    val mutedColor: Color
    val dividerColor: Color
    when (prefs.readerTheme) {
        ReaderThemeMode.LIGHT -> {
            paperBg = LightBackground
            barBg = LightSurface
            textColor = LightOnBackground
            mutedColor = LightOnSurfaceVariant
            dividerColor = LightOutlineVariant
        }
        ReaderThemeMode.SEPIA -> {
            paperBg = SepiaBackground
            barBg = SepiaSurface
            textColor = SepiaText
            mutedColor = SepiaMuted
            dividerColor = SepiaDivider
        }
        ReaderThemeMode.DARK -> {
            paperBg = DarkBackground
            barBg = DarkSurface
            textColor = DarkOnBackground
            mutedColor = DarkOnSurfaceVariant
            dividerColor = DarkOutlineVariant
        }
    }

    val activeFontFamily = if (prefs.readerUseSerif) LoraFamily else ManropeFamily
    val accentColor = MaterialTheme.colorScheme.primary

    Surface(
        color = paperBg,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Reader Bar
            Surface(color = barBg, shadowElevation = 1.dp) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("reader_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = s.back,
                                tint = textColor
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chapter.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${chapter.pageRange} • ${(readProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedColor
                            )
                        }
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier.testTag("reader_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = s.bookmark,
                                tint = if (isBookmarked) MaterialTheme.colorScheme.secondary else textColor
                            )
                        }
                        IconButton(
                            onClick = { showReaderSettings = true },
                            modifier = Modifier.testTag("reader_settings_button")
                        ) {
                            Icon(
                                Icons.Outlined.TextFields,
                                contentDescription = s.readerComfortTitle,
                                tint = textColor
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { readFractionSafe(readProgress) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = accentColor,
                        trackColor = dividerColor.copy(alpha = 0.5f)
                    )
                }
            }

            // Reading Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 700.dp),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(
                        items = chapter.blocks,
                        key = { idx, _ -> "${chapter.id}_$idx" },
                        contentType = { _, block -> block::class.simpleName }
                    ) { _, block ->
                        when (block) {
                            is BookBlock.Heading -> {
                                Column {
                                    Text(
                                        text = block.text,
                                        fontFamily = activeFontFamily,
                                        fontSize = (prefs.readerFontSizeSp + 5f).sp,
                                        lineHeight = ((prefs.readerFontSizeSp + 5f) * 1.32f).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    HorizontalDivider(color = accentColor.copy(alpha = 0.4f), thickness = 1.5.dp)
                                }
                            }
                            is BookBlock.Page -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    HorizontalDivider(
                                        color = dividerColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = barBg,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.dp, dividerColor),
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    ) {
                                        Text(
                                            text = block.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = mutedColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                    HorizontalDivider(
                                        color = dividerColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            is BookBlock.Paragraph -> {
                                Text(
                                    text = block.text,
                                    fontFamily = activeFontFamily,
                                    fontSize = prefs.readerFontSizeSp.sp,
                                    lineHeight = (prefs.readerFontSizeSp * prefs.readerLineSpacing.multiplier).sp,
                                    color = textColor
                                )
                            }
                        }
                    }

                    // Bottom Chapter Navigation
                    item(key = "chapter_nav_footer") {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = dividerColor)
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { prevChapter?.let { onOpenChapter(it.id) } },
                                enabled = prevChapter != null,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("reader_prev_chapter")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(prevChapter?.title ?: s.readerStartLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = { nextChapter?.let { onOpenChapter(it.id) } },
                                enabled = nextChapter != null,
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("reader_next_chapter")
                            ) {
                                Text(nextChapter?.title ?: s.readerEndLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (showReaderSettings) {
        ReaderSettingsSheet(
            prefs = prefs,
            onFontSizeChange = onFontSizeChange,
            onThemeChange = onReaderThemeChange,
            onUseSerifChange = onUseSerifChange,
            onLineSpacingChange = onLineSpacingChange,
            onDismiss = { showReaderSettings = false }
        )
    }
}

private fun readFractionSafe(v: Float): Float = if (v.isNaN()) 0f else v.coerceIn(0f, 1f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSettingsSheet(
    prefs: UserPrefs,
    onFontSizeChange: (Float) -> Unit,
    onThemeChange: (ReaderThemeMode) -> Unit,
    onUseSerifChange: (Boolean) -> Unit,
    onLineSpacingChange: (ReaderLineSpacing) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(s.readerComfortTitle, style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = s.close)
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(s.readerPaperBg, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReaderThemeMode.entries.forEach { mode ->
                    val swatchBg = when (mode) {
                        ReaderThemeMode.LIGHT -> LightBackground
                        ReaderThemeMode.SEPIA -> SepiaBackground
                        ReaderThemeMode.DARK -> DarkBackground
                    }
                    val swatchFg = when (mode) {
                        ReaderThemeMode.LIGHT -> LightOnBackground
                        ReaderThemeMode.SEPIA -> SepiaText
                        ReaderThemeMode.DARK -> DarkOnBackground
                    }
                    val selected = prefs.readerTheme == mode
                    Surface(
                        color = swatchBg,
                        contentColor = swatchFg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clickable { onThemeChange(mode) }
                            .testTag("reader_theme_${mode.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(s.readerThemeLabel(mode), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(s.readerFontSize, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${prefs.readerFontSizeSp.toInt()} pt", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = prefs.readerFontSizeSp,
                onValueChange = onFontSizeChange,
                valueRange = 13f..24f,
                steps = 10,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Text(s.readerFontType, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.readerUseSerif,
                    onClick = { onUseSerifChange(true) },
                    label = { Text(s.readerSerifLabel, fontFamily = LoraFamily) }
                )
                FilterChip(
                    selected = !prefs.readerUseSerif,
                    onClick = { onUseSerifChange(false) },
                    label = { Text(s.readerSansLabel, fontFamily = ManropeFamily) }
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(s.readerLineSpacing, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderLineSpacing.entries.forEach { sp ->
                    FilterChip(
                        selected = prefs.readerLineSpacing == sp,
                        onClick = { onLineSpacingChange(sp) },
                        label = { Text(s.readerSpacingLabel(sp)) }
                    )
                }
            }
        }
    }
}
