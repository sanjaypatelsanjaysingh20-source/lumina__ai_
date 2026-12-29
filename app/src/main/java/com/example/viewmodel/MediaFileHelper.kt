package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal const val MAX_INLINE_MEDIA_BYTES = 19L * 1024L * 1024L

internal data class LoadedBinaryFile(
    val displayName: String,
    val mimeType: String,
    val bytes: ByteArray,
    val savedPath: String? = null
)

internal object MediaFileHelper {

    suspend fun loadVideoFromUri(
        context: Context,
        uri: Uri,
        saveCopyDir: String? = "videos"
    ): LoadedBinaryFile = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = "video.mp4"
        var declaredSize = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nIdx >= 0 && !c.isNull(nIdx)) displayName = c.getString(nIdx)
                val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (sIdx >= 0 && !c.isNull(sIdx)) declaredSize = c.getLong(sIdx)
            }
        }
        if (declaredSize > MAX_INLINE_MEDIA_BYTES) {
            throw IllegalArgumentException("Video exceeds the 19 MB inline limit. Choose a shorter clip.")
        }
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Unable to read selected video.")
        if (bytes.isEmpty()) throw IllegalStateException("Selected video is empty.")
        if (bytes.size.toLong() > MAX_INLINE_MEDIA_BYTES) {
            throw IllegalArgumentException("Video exceeds the 19 MB inline limit. Choose a shorter clip.")
        }
        val mime = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: guessVideoMime(displayName)
        val savedPath = saveCopyDir?.let { dirName ->
            val safe = displayName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").take(40)
            val dir = File(context.filesDir, dirName).apply { mkdirs() }
            val out = File(dir, "${System.currentTimeMillis()}_$safe")
            out.writeBytes(bytes)
            out.absolutePath
        }
        LoadedBinaryFile(displayName, mime, bytes, savedPath)
    }

    suspend fun loadDocumentFromUri(
        context: Context,
        uri: Uri,
        saveCopyDir: String? = "knowledge_docs"
    ): LoadedBinaryFile = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = "document.txt"
        var declaredSize = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nIdx >= 0 && !c.isNull(nIdx)) displayName = c.getString(nIdx)
                val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (sIdx >= 0 && !c.isNull(sIdx)) declaredSize = c.getLong(sIdx)
            }
        }
        if (declaredSize > MAX_INLINE_MEDIA_BYTES) {
            throw IllegalArgumentException("Document exceeds the 19 MB limit.")
        }
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Unable to read selected document.")
        if (bytes.isEmpty()) throw IllegalStateException("Selected document is empty.")
        if (bytes.size.toLong() > MAX_INLINE_MEDIA_BYTES) {
            throw IllegalArgumentException("Document exceeds the 19 MB limit.")
        }
        val mime = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: guessDocumentMime(displayName)
        val savedPath = saveCopyDir?.let { dirName ->
            val safe = displayName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").take(48)
            val dir = File(context.filesDir, dirName).apply { mkdirs() }
            val out = File(dir, "${System.currentTimeMillis()}_$safe")
            out.writeBytes(bytes)
            out.absolutePath
        }
        LoadedBinaryFile(displayName, mime, bytes, savedPath)
    }

    fun extractReadableText(
        bytes: ByteArray,
        mimeType: String,
        fileName: String,
        context: Context? = null
    ): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val isPlainText = mimeType.startsWith("text/") ||
            mimeType.contains("json") ||
            mimeType.contains("csv") ||
            ext in setOf("txt", "md", "markdown", "csv", "json", "kt", "java", "py", "js", "ts", "xml", "html", "yaml", "yml", "sql")
        if (isPlainText) {
            return bytes.toString(Charsets.UTF_8).take(24_000)
        }
        val isDocx = mimeType.contains("wordprocessingml") || ext == "docx"
        if (isDocx) {
            return extractDocxText(bytes).take(24_000)
        }
        val isXlsx = mimeType.contains("spreadsheetml") || ext == "xlsx"
        if (isXlsx) {
            return extractXlsxText(bytes).take(24_000)
        }
        val isPdf = mimeType.equals("application/pdf", ignoreCase = true) || ext == "pdf"
        if (isPdf) {
            return PdfIntelligenceExtractor.extractEmbeddedTextOnly(context, bytes, fileName).text
        }
        return ""
    }

    suspend fun extractReadableTextWithOcrFallback(
        bytes: ByteArray,
        mimeType: String,
        fileName: String,
        context: Context? = null
    ): Pair<String, Boolean> {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val isPdf = mimeType.equals("application/pdf", ignoreCase = true) || ext == "pdf"
        if (isPdf) {
            val res = PdfIntelligenceExtractor.extractTextWithOcrFallback(context, bytes, fileName)
            return res.text to res.usedOcr
        }
        return extractReadableText(bytes, mimeType, fileName, context) to false
    }

    internal fun extractDocxText(bytes: ByteArray): String = runCatching {
        val out = StringBuilder()
        java.util.zip.ZipInputStream(bytes.inputStream()).use { zis ->
            var entry = zis.nextEntry
            var totalRead = 0
            while (entry != null && totalRead < 2_000_000 && out.length < 30_000) {
                val name = entry.name
                if (!entry.isDirectory && (
                        name == "word/document.xml" ||
                            (name.startsWith("word/header") && name.endsWith(".xml")) ||
                            (name.startsWith("word/footer") && name.endsWith(".xml"))
                        )
                ) {
                    val xmlBytes = zis.readBytesBounded(512_000)
                    totalRead += xmlBytes.size
                    parseDocxXml(xmlBytes, out)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        out.toString().trim()
    }.getOrDefault("")

    private fun parseDocxXml(xmlBytes: ByteArray, out: StringBuilder) {
        val factory = org.xmlpull.v1.XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val parser = factory.newPullParser()
        parser.setInput(xmlBytes.inputStream(), Charsets.UTF_8.name())
        var event = parser.eventType
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && out.length < 30_000) {
            when (event) {
                org.xmlpull.v1.XmlPullParser.START_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    when (tag) {
                        "t", "delText" -> out.append(parser.nextText())
                        "tab" -> out.append('\t')
                        "br" -> out.append('\n')
                    }
                }
                org.xmlpull.v1.XmlPullParser.END_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    if (tag == "p" || tag == "tr") {
                        if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
                    } else if (tag == "tc") {
                        out.append(" | ")
                    }
                }
            }
            event = parser.next()
        }
    }

    internal fun extractXlsxText(bytes: ByteArray): String = runCatching {
        val sharedStrings = mutableListOf<String>()
        val sheetXmls = mutableListOf<Pair<String, ByteArray>>()
        java.util.zip.ZipInputStream(bytes.inputStream()).use { zis ->
            var entry = zis.nextEntry
            var totalRead = 0
            while (entry != null && totalRead < 2_000_000) {
                val name = entry.name
                if (!entry.isDirectory) {
                    if (name == "xl/sharedStrings.xml") {
                        val xmlBytes = zis.readBytesBounded(512_000)
                        totalRead += xmlBytes.size
                        parseXlsxSharedStrings(xmlBytes, sharedStrings)
                    } else if (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml")) {
                        val xmlBytes = zis.readBytesBounded(512_000)
                        totalRead += xmlBytes.size
                        sheetXmls.add(name to xmlBytes)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val out = StringBuilder()
        sheetXmls.sortedBy { it.first }.forEach { (name, xmlBytes) ->
            if (out.length >= 30_000) return@forEach
            val sheetLabel = name.substringAfterLast('/').removeSuffix(".xml")
            out.appendLine("## $sheetLabel")
            parseXlsxSheet(xmlBytes, sharedStrings, out)
            out.appendLine()
        }
        out.toString().trim()
    }.getOrDefault("")

    private fun parseXlsxSharedStrings(xmlBytes: ByteArray, dest: MutableList<String>) {
        val factory = org.xmlpull.v1.XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(xmlBytes.inputStream(), Charsets.UTF_8.name())
        var event = parser.eventType
        var currentItem: StringBuilder? = null
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && dest.size < 10_000) {
            when (event) {
                org.xmlpull.v1.XmlPullParser.START_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "si" -> currentItem = StringBuilder()
                        "t" -> currentItem?.append(parser.nextText())
                    }
                }
                org.xmlpull.v1.XmlPullParser.END_TAG -> {
                    if (parser.name.substringAfter(':') == "si" && currentItem != null) {
                        dest.add(currentItem.toString())
                        currentItem = null
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun parseXlsxSheet(xmlBytes: ByteArray, sharedStrings: List<String>, out: StringBuilder) {
        val factory = org.xmlpull.v1.XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(xmlBytes.inputStream(), Charsets.UTF_8.name())
        var event = parser.eventType
        var cellType: String? = null
        var inRowHasCells = false
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && out.length < 30_000) {
            when (event) {
                org.xmlpull.v1.XmlPullParser.START_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "row" -> inRowHasCells = false
                        "c" -> cellType = parser.getAttributeValue(null, "t")
                        "v" -> {
                            val raw = parser.nextText().trim()
                            val value = if (cellType == "s") {
                                raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                            } else raw
                            if (inRowHasCells) out.append(" | ")
                            out.append(value)
                            inRowHasCells = true
                        }
                        "t" -> {
                            val raw = parser.nextText().trim()
                            if (inRowHasCells) out.append(" | ")
                            out.append(raw)
                            inRowHasCells = true
                        }
                    }
                }
                org.xmlpull.v1.XmlPullParser.END_TAG -> {
                    if (parser.name.substringAfter(':') == "row" && inRowHasCells) {
                        out.append('\n')
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun java.io.InputStream.readBytesBounded(limitBytes: Int): ByteArray {
        val buffer = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read <= 0) break
            val allowed = minOf(read, limitBytes - total)
            if (allowed > 0) {
                out.write(buffer, 0, allowed)
                total += allowed
            }
            if (total >= limitBytes) break
        }
        return out.toByteArray()
    }

    private fun guessVideoMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "mov" -> "video/quicktime"
        "webm" -> "video/webm"
        "3gp" -> "video/3gpp"
        else -> "video/mp4"
    }

    fun guessDocumentMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "txt" -> "text/plain"
        "csv" -> "text/csv"
        "json" -> "application/json"
        "md", "markdown" -> "text/markdown"
        else -> "application/pdf"
    }
}
