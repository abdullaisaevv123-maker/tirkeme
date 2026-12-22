package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LocalAppStrings
import com.example.data.ReaderThemeMode
import com.example.data.UserPdfEntity
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LightBackground
import com.example.ui.theme.SepiaBackground
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    pdf: UserPdfEntity,
    readerTheme: ReaderThemeMode,
    renderPage: suspend (pageIndex: Int, targetWidthPx: Int) -> Bitmap?,
    onPageChanged: (Int) -> Unit,
    onToggleBookmark: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var bookMode by remember { mutableStateOf(true) }
    var showChrome by remember { mutableStateOf(true) }
    var showBookmarksSheet by remember { mutableStateOf(false) }

    val safeTotal = pdf.pageCount.coerceAtLeast(1)
    val initialPage = pdf.currentPage.coerceIn(0, safeTotal - 1)
    var currentPageIndex by remember(pdf.id) { mutableIntStateOf(initialPage) }

    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { safeTotal })
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)

    val latestOnPageChanged by rememberUpdatedState(onPageChanged)

    val bgColor = when (readerTheme) {
        ReaderThemeMode.LIGHT -> Color(0xFFE7E5DF)
        ReaderThemeMode.SEPIA -> SepiaBackground
        ReaderThemeMode.DARK -> DarkBackground
    }
    val chromeBg = when (readerTheme) {
        ReaderThemeMode.LIGHT -> LightBackground.copy(alpha = 0.96f)
        ReaderThemeMode.SEPIA -> Color(0xFFEDE2CC).copy(alpha = 0.96f)
        ReaderThemeMode.DARK -> Color(0xFF1A1F1E).copy(alpha = 0.96f)
    }
    val chromeFg = when (readerTheme) {
        ReaderThemeMode.DARK -> Color(0xFFECEFE9)
        else -> Color(0xFF1A2421)
    }

    // Track horizontal book pager page changes
    LaunchedEffect(bookMode, pagerState) {
        if (bookMode) {
            snapshotFlow { pagerState.currentPage }
                .distinctUntilChanged()
                .collect { page ->
                    currentPageIndex = page
                }
        }
    }
    LaunchedEffect(bookMode, pagerState) {
        if (bookMode) {
            snapshotFlow { pagerState.isScrollInProgress }
                .filter { !it }
                .drop(1)
                .collect {
                    latestOnPageChanged(pagerState.currentPage)
                }
        }
    }

    // Track vertical scroll mode page changes
    LaunchedEffect(bookMode, listState) {
        if (!bookMode) {
            snapshotFlow { listState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .collect { page ->
                    currentPageIndex = page
                }
        }
    }
    LaunchedEffect(bookMode, listState) {
        if (!bookMode) {
            snapshotFlow { listState.isScrollInProgress }
                .filter { !it }
                .drop(1)
                .collect {
                    latestOnPageChanged(listState.firstVisibleItemIndex)
                }
        }
    }

    DisposableEffect(pdf.id) {
        onDispose {
            latestOnPageChanged(currentPageIndex)
        }
    }

    val isCurrentBookmarked = pdf.bookmarkedPages.contains(currentPageIndex)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val targetWidthPx = with(density) {
            maxWidth.toPx().toInt().coerceIn(720, 1440)
        }

        if (bookMode) {
            // Horizontal physical-book page-flip pager
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val pageOffset = (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
                val absOffset = abs(pageOffset).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            // Subtle physical book page-turn rotation & depth
                            cameraDistance = 14f * density.density
                            val rot = (-pageOffset * 28f).coerceIn(-45f, 45f)
                            rotationY = rot
                            transformOrigin = TransformOrigin(
                                pivotFractionX = if (pageOffset < 0f) 0f else 1f,
                                pivotFractionY = 0.5f
                            )
                            val scale = 1f - absOffset * 0.06f
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - absOffset * 0.25f
                        }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp),
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PdfPageView(
                                pdfId = pdf.id,
                                pageIndex = pageIndex,
                                targetWidthPx = targetWidthPx,
                                allowHorizontalSwipe = true,
                                renderPage = renderPage,
                                onTap = { showChrome = !showChrome }
                            )
                            // Subtle book-spine inner shadow gradient on left edge
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(18.dp)
                                    .align(Alignment.CenterStart)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.14f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }
            }
        } else {
            // Vertical scroll mode
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(count = safeTotal, key = { "${pdf.id}_v_$it" }) { pageIndex ->
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(maxHeight * 0.84f)
                    ) {
                        PdfPageView(
                            pdfId = pdf.id,
                            pageIndex = pageIndex,
                            targetWidthPx = targetWidthPx,
                            allowHorizontalSwipe = false,
                            renderPage = renderPage,
                            onTap = { showChrome = !showChrome }
                        )
                    }
                }
            }
        }

        // Floating Top Reader Bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = chromeBg,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("pdf_reader_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = s.back,
                            tint = chromeFg
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pdf.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = chromeFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${s.pdfPageIndicator(currentPageIndex + 1, safeTotal)} • ${if (bookMode) s.pdfModeBook else s.pdfModeScroll}",
                            style = MaterialTheme.typography.labelSmall,
                            color = chromeFg.copy(alpha = 0.7f)
                        )
                    }
                    IconButton(
                        onClick = { onToggleBookmark(currentPageIndex) },
                        modifier = Modifier.testTag("pdf_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (isCurrentBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = s.bookmark,
                            tint = if (isCurrentBookmarked) MaterialTheme.colorScheme.secondary else chromeFg
                        )
                    }
                    IconButton(
                        onClick = { showBookmarksSheet = true },
                        modifier = Modifier.testTag("pdf_bookmarks_list_button")
                    ) {
                        Icon(
                            Icons.Outlined.Bookmarks,
                            contentDescription = s.pdfBookmarksTitle,
                            tint = chromeFg
                        )
                    }
                    IconButton(
                        onClick = {
                            val targetPage = currentPageIndex
                            bookMode = !bookMode
                            scope.launch {
                                if (bookMode) pagerState.scrollToPage(targetPage)
                                else listState.scrollToItem(targetPage)
                            }
                        },
                        modifier = Modifier.testTag("pdf_mode_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (bookMode) Icons.Outlined.ViewDay else Icons.AutoMirrored.Outlined.MenuBook,
                            contentDescription = if (bookMode) s.pdfModeScroll else s.pdfModeBook,
                            tint = chromeFg
                        )
                    }
                }
            }
        }

        // Floating Bottom Scrubber Bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = chromeBg,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.pdfPageIndicator(currentPageIndex + 1, safeTotal),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = chromeFg
                        )
                        Text(
                            text = s.pdfZoomHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = chromeFg.copy(alpha = 0.65f)
                        )
                    }
                    if (safeTotal > 1) {
                        Slider(
                            value = currentPageIndex.toFloat(),
                            onValueChange = { v ->
                                val target = v.toInt().coerceIn(0, safeTotal - 1)
                                currentPageIndex = target
                                scope.launch {
                                    if (bookMode) pagerState.scrollToPage(target)
                                    else listState.scrollToItem(target)
                                }
                            },
                            valueRange = 0f..(safeTotal - 1).toFloat(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showBookmarksSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sortedMarks = remember(pdf.bookmarkedPagesCsv) { pdf.bookmarkedPages.sorted() }
        ModalBottomSheet(
            onDismissRequest = { showBookmarksSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.pdfBookmarksTitle, style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = { showBookmarksSheet = false }) {
                        Icon(Icons.Outlined.Close, contentDescription = s.close)
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (sortedMarks.isEmpty()) {
                    Text(
                        s.pdfNoBookmarks,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(sortedMarks, key = { it }) { pageIdx ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBookmarksSheet = false
                                        currentPageIndex = pageIdx
                                        scope.launch {
                                            if (bookMode) pagerState.scrollToPage(pageIdx)
                                            else listState.scrollToItem(pageIdx)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        s.pdfPageIndicator(pageIdx + 1, safeTotal),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    IconButton(onClick = { onToggleBookmark(pageIdx) }) {
                                        Icon(
                                            Icons.Outlined.Bookmark,
                                            contentDescription = s.bookmarkRemove,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun PdfPageView(
    pdfId: String,
    pageIndex: Int,
    targetWidthPx: Int,
    allowHorizontalSwipe: Boolean,
    renderPage: suspend (Int, Int) -> Bitmap?,
    onTap: () -> Unit
) {
    var bitmap by remember(pdfId, pageIndex, targetWidthPx) { mutableStateOf<Bitmap?>(null) }
    var scale by remember(pdfId, pageIndex) { mutableFloatStateOf(1f) }
    var offset by remember(pdfId, pageIndex) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(pdfId, pageIndex, targetWidthPx) {
        bitmap = renderPage(pageIndex, targetWidthPx)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(pdfId, pageIndex) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.4f
                        }
                    }
                )
            }
            .pointerInput(pdfId, pageIndex, allowHorizontalSwipe) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val isZoomed = scale > 1.05f
                        if (pressedCount >= 2 || isZoomed) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 3.5f)
                            if (newScale > 1.05f) {
                                val maxX = (size.width * (newScale - 1f)) / 2f
                                val maxY = (size.height * (newScale - 1f)) / 2f
                                offset = Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY)
                                )
                                event.changes.forEach { it.consume() }
                            } else {
                                offset = Offset.Zero
                            }
                            scale = newScale
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
        } else {
            CircularProgressIndicator(modifier = Modifier.size(28.dp))
        }
    }
}
