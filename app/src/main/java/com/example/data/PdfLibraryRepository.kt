package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class PdfLibraryRepository(
    private val context: Context,
    private val dao: WellnessDao
) {
    private val pdfDir: File
        get() = File(context.filesDir, "pdfs").apply { if (!exists()) mkdirs() }

    private val renderMutex = Mutex()
    private val pageCache = object : LruCache<String, Bitmap>(28 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    val pdfsFlow: Flow<List<UserPdfEntity>> = dao.observeUserPdfs()

    fun getPdfFile(fileName: String): File = File(pdfDir, fileName)
    fun getThumbFile(thumbFileName: String): File? =
        if (thumbFileName.isBlank()) null else File(pdfDir, thumbFileName).takeIf { it.exists() }

    suspend fun importPdf(uri: Uri): Result<UserPdfEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val id = UUID.randomUUID().toString().replace("-", "").take(16)
            val fileName = "$id.pdf"
            val destFile = File(pdfDir, fileName)

            val rawName = queryDisplayName(uri) ?: "PDF Book"
            val title = rawName
                .removeSuffix(".pdf")
                .removeSuffix(".PDF")
                .replace("_", " ")
                .trim()
                .ifBlank { "PDF" }
                .take(80)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: error("Cannot open selected PDF file")

            if (destFile.length() == 0L) {
                destFile.delete()
                error("Selected file is empty")
            }

            var pageCount = 0
            var thumbName = ""
            ParcelFileDescriptor.open(destFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount
                    if (pageCount <= 0) error("PDF has no pages")
                    thumbName = renderThumbnail(renderer, id)
                }
            }

            val entity = UserPdfEntity(
                id = id,
                title = title,
                fileName = fileName,
                thumbFileName = thumbName,
                pageCount = pageCount,
                currentPage = 0,
                bookmarkedPagesCsv = "",
                addedAtMillis = System.currentTimeMillis(),
                lastReadAtMillis = System.currentTimeMillis()
            )
            dao.upsertUserPdf(entity)
            entity
        }
    }

    private fun renderThumbnail(renderer: PdfRenderer, id: String): String {
        return runCatching {
            renderer.openPage(0).use { page ->
                val targetW = 320
                val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                val targetH = (targetW * ratio).toInt().coerceIn(200, 520)
                val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val thumbFileName = "${id}_thumb.jpg"
                FileOutputStream(File(pdfDir, thumbFileName)).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
                }
                bitmap.recycle()
                thumbFileName
            }
        }.getOrDefault("")
    }

    suspend fun renderPage(pdf: UserPdfEntity, pageIndex: Int, targetWidthPx: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            if (pageIndex < 0 || pageIndex >= pdf.pageCount) return@withContext null
            val safeWidth = targetWidthPx.coerceIn(600, 1440)
            val cacheKey = "${pdf.id}_${pageIndex}_$safeWidth"
            pageCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) return@withContext cached
            }

            val file = getPdfFile(pdf.fileName)
            if (!file.exists()) return@withContext null

            renderMutex.withLock {
                pageCache.get(cacheKey)?.let { cached ->
                    if (!cached.isRecycled) return@withLock cached
                }
                runCatching {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            if (pageIndex >= renderer.pageCount) return@use null
                            renderer.openPage(pageIndex).use { page ->
                                val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                                val w = safeWidth
                                val h = (w * ratio).toInt().coerceIn(300, 2400)
                                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bitmap.eraseColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                pageCache.put(cacheKey, bitmap)
                                bitmap
                            }
                        }
                    }
                }.getOrNull()
            }
        }

    suspend fun updateCurrentPage(id: String, pageIndex: Int) = withContext(Dispatchers.IO) {
        dao.updatePdfPage(id, pageIndex.coerceAtLeast(0))
    }

    suspend fun toggleBookmarkPage(pdf: UserPdfEntity, pageIndex: Int): Set<Int> = withContext(Dispatchers.IO) {
        val updated = pdf.bookmarkedPages.toMutableSet()
        if (!updated.add(pageIndex)) updated.remove(pageIndex)
        val csv = updated.sorted().joinToString(",")
        dao.updatePdfBookmarks(pdf.id, csv)
        updated
    }

    suspend fun deletePdf(pdf: UserPdfEntity) = withContext(Dispatchers.IO) {
        runCatching { getPdfFile(pdf.fileName).delete() }
        if (pdf.thumbFileName.isNotBlank()) {
            runCatching { File(pdfDir, pdf.thumbFileName).delete() }
        }
        dao.deleteUserPdf(pdf.id)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
