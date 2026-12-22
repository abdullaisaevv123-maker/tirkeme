package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookChapter
import com.example.data.FsSharedBook
import com.example.data.LocalAppStrings
import com.example.data.ReadingProgressItem
import com.example.data.UserPdfEntity
import com.example.ui.MainUiState
import com.example.ui.components.PillBadge
import com.example.ui.components.SectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun BookLibraryScreen(
    uiState: MainUiState,
    isGuest: Boolean = false,
    thumbFileProvider: (String) -> File?,
    onImportPdf: (Uri) -> Unit,
    onOpenPdf: (String) -> Unit,
    onDeletePdf: (UserPdfEntity) -> Unit,
    onAddSharedBook: (String, String, String) -> Unit = { _, _, _ -> },
    onDeleteSharedBook: (String) -> Unit = {},
    onSearchChange: (String) -> Unit,
    onFilterChange: (Boolean) -> Unit,
    onOpenChapter: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var pdfPendingDelete by remember { mutableStateOf<UserPdfEntity?>(null) }
    var sharedPendingDelete by remember { mutableStateOf<FsSharedBook?>(null) }
    var showAddSharedDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Storage Access Framework document picker for PDFs
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportPdf(uri)
        }
    }

    val isSearching = uiState.searchQuery.isNotBlank()
    val filteredChapters = if (uiState.showBookmarksOnly) {
        uiState.chapters.filter { uiState.bookmarkedChapterIds.contains(it.id) }
    } else {
        uiState.chapters
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                s.bookTitle,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Shared PDF Books Section (visible to everyone; add/delete ONLY for verified admin)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            s.sharedBooksTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (uiState.isAdmin) {
                            PillBadge(text = s.adminBadge)
                        }
                    }
                    Text(
                        s.sharedBooksSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (uiState.isAdmin) {
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { showAddSharedDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("shared_pdf_add_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.addSharedBookBtn, maxLines = 1)
                    }
                }
            }
        }

        if (isGuest) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.PictureAsPdf,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            s.sharedBooksGuestHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (uiState.sharedBooks.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        s.sharedBooksEmpty,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(uiState.sharedBooks, key = { "shared_${it.id}" }) { book ->
                SharedBookCard(
                    book = book,
                    isAdmin = uiState.isAdmin,
                    onOpen = {
                        val trimmed = book.pdfUrl.trim()
                        val uri = runCatching { Uri.parse(trimmed) }.getOrNull()
                        if (uri != null && uri.scheme?.lowercase() == "https") {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        }
                    },
                    onDeleteRequest = { sharedPendingDelete = book }
                )
            }
        }

        // Private on-device PDF section (upload/delete strictly visible ONLY to verified admin)
        if (uiState.isAdmin) {
            item {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            s.pdfSectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            s.pdfSectionSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        enabled = !uiState.isImportingPdf,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pdf_upload_button")
                    ) {
                        if (uiState.isImportingPdf) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (uiState.isImportingPdf) s.pdfImporting else s.pdfUploadBtn,
                            maxLines = 1
                        )
                    }
                }
            }

            if (uiState.userPdfs.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.PictureAsPdf,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                s.pdfEmptyHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(uiState.userPdfs, key = { "pdf_${it.id}" }) { pdf ->
                    val thumbFile = remember(pdf.id, pdf.thumbFileName) { thumbFileProvider(pdf.thumbFileName) }
                    PdfBookCard(
                        pdf = pdf,
                        thumbFile = thumbFile,
                        onOpen = { onOpenPdf(pdf.id) },
                        onDeleteRequest = { pdfPendingDelete = pdf }
                    )
                }
            }
        }

        // Built-in Book Section Header
        item {
            Spacer(Modifier.height(6.dp))
            SectionHeader(title = s.builtInBookTitle)
        }

        // Book hero banner
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(164.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_book_banner),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF0E3D35).copy(alpha = 0.25f),
                                        Color(0xFF0B2E28).copy(alpha = 0.86f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        PillBadge(
                            text = s.builtInBannerMeta,
                            containerColor = Color.White.copy(alpha = 0.22f),
                            contentColor = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            s.builtInBannerTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Full-text Search Box
        item {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(s.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (isSearching) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = s.clearSearch)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("book_search_input")
            )
        }

        if (!isSearching) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !uiState.showBookmarksOnly,
                        onClick = { onFilterChange(false) },
                        label = { Text(s.filterAll(uiState.chapters.size)) },
                        modifier = Modifier.testTag("book_filter_all")
                    )
                    FilterChip(
                        selected = uiState.showBookmarksOnly,
                        onClick = { onFilterChange(true) },
                        label = { Text(s.filterBookmarks(uiState.bookmarkedChapterIds.size)) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Bookmark,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("book_filter_bookmarks")
                    )
                }
            }
        }

        if (uiState.isLoadingBook) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (isSearching) {
            if (uiState.searchResults.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            s.searchNoResults(uiState.searchQuery),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            } else {
                items(uiState.searchResults, key = { it.chapter.id }) { res ->
                    Card(
                        onClick = { onOpenChapter(res.chapter.id) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${res.chapter.title} • ${res.chapter.subtitle}",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                PillBadge(text = s.searchMatches(res.matchCount))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                res.snippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else if (filteredChapters.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            s.noBookmarksTitle,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            s.noBookmarksSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredChapters, key = { it.id }) { chapter ->
                ChapterCard(
                    chapter = chapter,
                    isBookmarked = uiState.bookmarkedChapterIds.contains(chapter.id),
                    progress = uiState.readingProgress[chapter.id],
                    onOpen = { onOpenChapter(chapter.id) },
                    onToggleBookmark = { onToggleBookmark(chapter.id) }
                )
            }
        }
    }

    pdfPendingDelete?.let { pdf ->
        AlertDialog(
            onDismissRequest = { pdfPendingDelete = null },
            title = { Text(s.pdfDeleteTitle) },
            text = { Text(s.pdfDeleteBody(pdf.title)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePdf(pdf)
                        pdfPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("pdf_confirm_delete_button")
                ) {
                    Text(s.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { pdfPendingDelete = null }) {
                    Text(s.cancel)
                }
            }
        )
    }

    sharedPendingDelete?.let { book ->
        AlertDialog(
            onDismissRequest = { sharedPendingDelete = null },
            title = { Text(s.sharedBookDeleteTitle) },
            text = { Text(s.sharedBookDeleteBody(book.title)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSharedBook(book.id)
                        sharedPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("shared_pdf_confirm_delete_button")
                ) {
                    Text(s.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { sharedPendingDelete = null }) {
                    Text(s.cancel)
                }
            }
        )
    }

    if (showAddSharedDialog && uiState.isAdmin) {
        AddSharedBookDialog(
            onDismiss = { showAddSharedDialog = false },
            onSave = { title, url, desc ->
                onAddSharedBook(title, url, desc)
                showAddSharedDialog = false
            }
        )
    }
}

@Composable
private fun SharedBookCard(
    book: FsSharedBook,
    isAdmin: Boolean,
    onOpen: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val s = LocalAppStrings.current
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shared_book_card_${book.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (book.description.isNotBlank()) {
                    Text(
                        book.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onOpen,
                modifier = Modifier.testTag("shared_book_open_${book.id}")
            ) {
                Icon(
                    Icons.Outlined.OpenInBrowser,
                    contentDescription = s.open,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (isAdmin) {
                IconButton(
                    onClick = onDeleteRequest,
                    modifier = Modifier.testTag("shared_book_delete_${book.id}")
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = s.delete,
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddSharedBookDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val s = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var titleError by remember { mutableStateOf(false) }
    var urlError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.addSharedBookTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    s.sharedBookUrlHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        titleError = false
                    },
                    label = { Text(s.sharedBookTitleLabel) },
                    singleLine = true,
                    isError = titleError,
                    supportingText = if (titleError) ({ Text(s.sharedBookTitleError) }) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shared_book_title_input")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        urlError = false
                    },
                    label = { Text(s.sharedBookUrlLabel) },
                    singleLine = true,
                    isError = urlError,
                    supportingText = if (urlError) ({ Text(s.sharedBookUrlError) }) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shared_book_url_input")
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it.take(300) },
                    label = { Text(s.sharedBookDescLabel) },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shared_book_desc_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanUrl = url.trim()
                    val badTitle = cleanTitle.isEmpty()
                    val parsed = runCatching { Uri.parse(cleanUrl) }.getOrNull()
                    val badUrl = parsed == null ||
                        parsed.scheme?.lowercase() != "https" ||
                        parsed.host.isNullOrBlank()
                    titleError = badTitle
                    urlError = badUrl
                    if (!badTitle && !badUrl) {
                        onSave(cleanTitle, cleanUrl, desc.trim())
                    }
                },
                modifier = Modifier.testTag("shared_book_save_button")
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel)
            }
        }
    )
}

@Composable
private fun PdfBookCard(
    pdf: UserPdfEntity,
    thumbFile: File?,
    onOpen: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val s = LocalAppStrings.current
    val thumbBitmap by produceState<Bitmap?>(initialValue = null, key1 = thumbFile?.absolutePath) {
        value = if (thumbFile != null && thumbFile.exists()) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(thumbFile.absolutePath) }.getOrNull()
            }
        } else null
    }
    val safeTotal = pdf.pageCount.coerceAtLeast(1)
    val readFraction = ((pdf.currentPage + 1).toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val bookmarkCount = remember(pdf.bookmarkedPagesCsv) { pdf.bookmarkedPages.size }

    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pdf_card_${pdf.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .width(56.dp)
                    .height(74.dp)
            ) {
                val bmp = thumbBitmap
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = pdf.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    pdf.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PillBadge(
                        text = s.pdfPagesProgress(pdf.currentPage, safeTotal),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "${(readFraction * 100).toInt()}%" + if (bookmarkCount > 0) " • ★$bookmarkCount" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { readFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    strokeCap = StrokeCap.Round
                )
            }
            IconButton(
                onClick = onDeleteRequest,
                modifier = Modifier.testTag("pdf_delete_${pdf.id}")
            ) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = s.delete,
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun ChapterCard(
    chapter: BookChapter,
    isBookmarked: Boolean,
    progress: ReadingProgressItem?,
    onOpen: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val s = LocalAppStrings.current
    val readFraction = if (progress != null && progress.totalBlocks > 0) {
        (progress.lastBlockIndex.toFloat() / progress.totalBlocks.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chapter_card_${chapter.id}")
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (chapter.id == "intro") "✦" else "${chapter.order - 1}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(chapter.title, style = MaterialTheme.typography.titleMedium)
                        PillBadge(
                            text = chapter.pageRange,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        chapter.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        s.readMinutesLabel(chapter.readMinutes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("bookmark_button_${chapter.id}")
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isBookmarked) s.bookmarkRemove else s.bookmarkAdd,
                        tint = if (isBookmarked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (readFraction > 0.04f) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { readFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}
