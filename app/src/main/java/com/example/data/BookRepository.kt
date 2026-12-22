package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

class BookRepository(private val context: Context) {
    private data class IndexedBlock(val original: String, val lower: String)
    private data class IndexedChapter(
        val metaLower: String,
        val blocks: List<IndexedBlock>
    )

    @Volatile
    private var cachedChapters: List<BookChapter>? = null
    @Volatile
    private var searchIndex: Map<String, IndexedChapter> = emptyMap()

    suspend fun loadChapters(): List<BookChapter> = withContext(Dispatchers.IO) {
        cachedChapters?.let { return@withContext it }

        val jsonText = context.assets.open("book_chapters.json").bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        val array = JSONArray(jsonText)
        val result = ArrayList<BookChapter>(array.length())
        val indexMap = HashMap<String, IndexedChapter>(array.length())

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val blocksJson = obj.getJSONArray("blocks")
            val blocks = ArrayList<BookBlock>(blocksJson.length())
            val indexedBlocks = ArrayList<IndexedBlock>(blocksJson.length())
            for (j in 0 until blocksJson.length()) {
                val b = blocksJson.getJSONObject(j)
                val text = b.getString("text")
                when (b.getString("type")) {
                    "heading" -> {
                        blocks.add(BookBlock.Heading(text))
                        indexedBlocks.add(IndexedBlock(text, text.lowercase()))
                    }
                    "page" -> blocks.add(BookBlock.Page(text))
                    else -> {
                        blocks.add(BookBlock.Paragraph(text))
                        indexedBlocks.add(IndexedBlock(text, text.lowercase()))
                    }
                }
            }
            val id = obj.getString("id")
            val title = obj.getString("title")
            val subtitle = obj.getString("subtitle")
            val pageRange = obj.getString("pageRange")
            result.add(
                BookChapter(
                    id = id,
                    order = obj.getInt("order"),
                    title = title,
                    subtitle = subtitle,
                    pageRange = pageRange,
                    readMinutes = obj.getInt("readMinutes"),
                    blocks = blocks
                )
            )
            indexMap[id] = IndexedChapter(
                metaLower = "$title\n$subtitle\n$pageRange".lowercase(),
                blocks = indexedBlocks
            )
        }
        searchIndex = indexMap
        cachedChapters = result
        result
    }

    fun searchChapters(chapters: List<BookChapter>, rawQuery: String): List<ChapterSearchResult> {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return emptyList()

        val index = searchIndex
        return chapters.mapNotNull { ch ->
            var matches = 0
            var snippet = ""
            val indexed = index[ch.id]

            if (indexed != null) {
                if (indexed.metaLower.contains(q)) {
                    matches++
                    snippet = ch.subtitle
                }
                for (block in indexed.blocks) {
                    val lower = block.lower
                    var idx = lower.indexOf(q)
                    while (idx >= 0) {
                        matches++
                        if (snippet.isEmpty()) {
                            snippet = buildSnippet(block.original, idx, q.length)
                        }
                        idx = lower.indexOf(q, idx + q.length)
                    }
                }
            } else {
                if (ch.title.lowercase().contains(q) || ch.subtitle.lowercase().contains(q) || ch.pageRange.lowercase().contains(q)) {
                    matches++
                    snippet = ch.subtitle
                }
                for (block in ch.blocks) {
                    val text = when (block) {
                        is BookBlock.Heading -> block.text
                        is BookBlock.Paragraph -> block.text
                        is BookBlock.Page -> continue
                    }
                    val lower = text.lowercase()
                    var idx = lower.indexOf(q)
                    while (idx >= 0) {
                        matches++
                        if (snippet.isEmpty()) {
                            snippet = buildSnippet(text, idx, q.length)
                        }
                        idx = lower.indexOf(q, idx + q.length)
                    }
                }
            }

            if (matches > 0) ChapterSearchResult(ch, matches, snippet) else null
        }
    }

    private fun buildSnippet(text: String, idx: Int, queryLen: Int): String {
        val start = (idx - 36).coerceAtLeast(0)
        val end = (idx + queryLen + 72).coerceAtMost(text.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < text.length) "…" else ""
        return prefix + text.substring(start, end).trim() + suffix
    }
}
