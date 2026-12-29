package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.GeneratedDocContent
import com.example.model.GeneratedFileArtifact
import com.example.model.GeneratedFileFormat
import com.example.model.GeneratedSlide
import com.example.model.WorldSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object OfficeFileGenerator {

    suspend fun generateFile(
        context: Context,
        content: GeneratedDocContent,
        format: GeneratedFileFormat
    ): GeneratedFileArtifact = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "generated_files").apply { mkdirs() }
        val safeBase = content.title
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "lumina_document" }
        val fileName = "${safeBase}_${System.currentTimeMillis()}.${format.extension}"
        val outFile = File(dir, fileName)

        when (format) {
            GeneratedFileFormat.PDF -> writePdf(outFile, content)
            GeneratedFileFormat.DOCX -> writeDocx(outFile, content)
            GeneratedFileFormat.PPTX -> writePptx(outFile, content)
            GeneratedFileFormat.XLSX -> writeXlsx(outFile, content)
        }

        val summary = buildString {
            append(content.subtitle.ifBlank { content.title })
            when (format) {
                GeneratedFileFormat.PPTX -> append(" · ${effectiveSlides(content).size} slide(s)")
                GeneratedFileFormat.XLSX -> {
                    val rowCount = effectiveRows(content).size
                    append(" · $rowCount row(s)")
                }
                else -> append(" · ${content.sections.size} section(s)")
            }
        }

        GeneratedFileArtifact(
            fileName = fileName,
            format = format,
            filePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            summary = summary
        )
    }

    fun shareGeneratedFile(context: Context, artifact: GeneratedFileArtifact): Boolean = runCatching {
        val file = File(artifact.filePath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = artifact.format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, artifact.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Open or Share ${artifact.fileName}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    private fun writePdf(file: File, doc: GeneratedDocContent) {
        val nativeSuccess = runCatching {
            writeAndroidPdfDocument(file, doc)
        }.isSuccess
        if (!nativeSuccess || !file.exists() || file.length() == 0L) {
            writeFallbackPdf14(file, doc)
        }
    }

    private fun writeAndroidPdfDocument(file: File, doc: GeneratedDocContent) {
        val pageWidth = 595 // A4 points at 72dpi
        val pageHeight = 842
        val margin = 48f
        val maxWidth = pageWidth - margin * 2

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 28, 45)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(80, 96, 120)
            textSize = 12f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 118, 92)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 42, 54)
            textSize = 11f
        }
        val rulePaint = Paint().apply {
            color = Color.rgb(210, 220, 232)
            strokeWidth = 1f
        }

        val pdf = PdfDocument()
        try {
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = margin + 12f

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - margin) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = margin + 12f
                }
            }

            fun drawWrapped(text: String, paint: Paint, lineHeight: Float) {
                wrapText(text, paint, maxWidth).forEach { line ->
                    ensureSpace(lineHeight)
                    canvas.drawText(line, margin, y, paint)
                    y += lineHeight
                }
            }

            drawWrapped(doc.title.ifBlank { "Lumina Document" }, titlePaint, 26f)
            if (doc.subtitle.isNotBlank()) {
                drawWrapped(doc.subtitle, subtitlePaint, 16f)
            }
            ensureSpace(14f)
            canvas.drawLine(margin, y, pageWidth - margin, y, rulePaint)
            y += 18f

            val sections = doc.sections.ifEmpty {
                listOf(WorldSection("Overview", doc.subtitle.ifBlank { doc.title }))
            }
            sections.forEach { section ->
                ensureSpace(24f)
                drawWrapped(section.heading, headingPaint, 18f)
                y += 2f
                drawWrapped(section.body, bodyPaint, 15f)
                y += 10f
            }

            if (doc.tableHeaders.isNotEmpty() || doc.tableRows.isNotEmpty()) {
                ensureSpace(28f)
                drawWrapped("Data Summary", headingPaint, 18f)
                if (doc.tableHeaders.isNotEmpty()) {
                    drawWrapped(doc.tableHeaders.joinToString(" | "), subtitlePaint, 15f)
                }
                doc.tableRows.forEach { row ->
                    drawWrapped(row.joinToString(" | "), bodyPaint, 14f)
                }
            }

            pdf.finishPage(page)
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
        } finally {
            pdf.close()
        }
    }

    private fun writeFallbackPdf14(file: File, doc: GeneratedDocContent) {
        val lines = mutableListOf<String>()
        lines.add(doc.title.ifBlank { "Lumina Document" })
        if (doc.subtitle.isNotBlank()) lines.add(doc.subtitle)
        lines.add("")
        val sections = doc.sections.ifEmpty { listOf(WorldSection("Overview", doc.subtitle.ifBlank { doc.title })) }
        sections.forEach { sec ->
            lines.add(sec.heading)
            sec.body.chunked(82).forEach { lines.add(it) }
            lines.add("")
        }
        if (doc.tableHeaders.isNotEmpty()) {
            lines.add(doc.tableHeaders.joinToString(" | "))
        }
        doc.tableRows.forEach { row ->
            lines.add(row.joinToString(" | "))
        }

        val pageLines = lines.take(48)
        val contentStream = buildString {
            appendLine("BT")
            appendLine("/F1 11 Tf")
            appendLine("50 780 Td")
            appendLine("15 TL")
            pageLines.forEachIndexed { idx, raw ->
                val safe = raw
                    .replace("\\", "\\\\")
                    .replace("(", "\\(")
                    .replace(")", "\\)")
                    .replace(Regex("[^\\x20-\\x7E]"), " ")
                if (idx == 0) appendLine("($safe) Tj") else appendLine("T* ($safe) Tj")
            }
            appendLine("ET")
        }

        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n",
            "4 0 obj\n<< /Length ${contentStream.toByteArray(Charsets.ISO_8859_1).size} >>\nstream\n$contentStream\nendstream\nendobj\n",
            "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n"
        )

        val sb = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf(0)
        objects.forEach { obj ->
            offsets.add(sb.toString().toByteArray(Charsets.ISO_8859_1).size)
            sb.append(obj)
        }
        val xrefOffset = sb.toString().toByteArray(Charsets.ISO_8859_1).size
        sb.append("xref\n0 ${objects.size + 1}\n")
        sb.append("0000000000 65535 f \n")
        offsets.drop(1).forEach { off ->
            sb.append(String.format(java.util.Locale.US, "%010d 00000 n \n", off))
        }
        sb.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        file.writeBytes(sb.toString().toByteArray(Charsets.ISO_8859_1))
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.split('\n').forEach { rawPara ->
            val trimmed = rawPara.trim()
            if (trimmed.isEmpty()) {
                result.add("")
                return@forEach
            }
            val words = trimmed.split(Regex("\\s+"))
            val line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "${line} $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    line.clear()
                    line.append(candidate)
                } else {
                    if (line.isNotEmpty()) result.add(line.toString())
                    line.clear()
                    line.append(word)
                }
            }
            if (line.isNotEmpty()) result.add(line.toString())
        }
        return result
    }

    private fun writeDocx(file: File, doc: GeneratedDocContent) {
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
            </Relationships>
        """.trimIndent()

        val docRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>
        """.trimIndent()

        val bodyXml = buildString {
            append(docxParagraph(doc.title.ifBlank { "Lumina Document" }, bold = true, fontSizeHalfPt = 36))
            if (doc.subtitle.isNotBlank()) {
                append(docxParagraph(doc.subtitle, bold = false, fontSizeHalfPt = 22, colorHex = "4B5563"))
            }
            val sections = doc.sections.ifEmpty {
                listOf(WorldSection("Overview", doc.subtitle.ifBlank { doc.title }))
            }
            sections.forEach { sec ->
                append(docxParagraph(sec.heading, bold = true, fontSizeHalfPt = 28, colorHex = "0D6E5C"))
                sec.body.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                    append(docxParagraph(line, bold = false, fontSizeHalfPt = 22))
                }
            }
            if (doc.tableHeaders.isNotEmpty() || doc.tableRows.isNotEmpty()) {
                append(docxParagraph("Table", bold = true, fontSizeHalfPt = 26, colorHex = "0D6E5C"))
                append("<w:tbl><w:tblPr><w:tblBorders><w:top w:val=\"single\" w:sz=\"4\"/><w:bottom w:val=\"single\" w:sz=\"4\"/><w:insideH w:val=\"single\" w:sz=\"4\"/></w:tblBorders></w:tblPr>")
                if (doc.tableHeaders.isNotEmpty()) {
                    append(docxTableRow(doc.tableHeaders, bold = true))
                }
                doc.tableRows.forEach { row ->
                    append(docxTableRow(row, bold = false))
                }
                append("</w:tbl>")
            }
        }

        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                $bodyXml
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            zos.writeEntry("[Content_Types].xml", contentTypes)
            zos.writeEntry("_rels/.rels", rootRels)
            zos.writeEntry("word/_rels/document.xml.rels", docRels)
            zos.writeEntry("word/document.xml", documentXml)
        }
    }

    private fun docxParagraph(
        text: String,
        bold: Boolean,
        fontSizeHalfPt: Int,
        colorHex: String = "111827"
    ): String {
        val boldXml = if (bold) "<w:b/>" else ""
        return """<w:p><w:r><w:rPr>$boldXml<w:color w:val="$colorHex"/><w:sz w:val="$fontSizeHalfPt"/></w:rPr><w:t xml:space="preserve">${xmlEscape(text)}</w:t></w:r></w:p>"""
    }

    private fun docxTableRow(cells: List<String>, bold: Boolean): String = buildString {
        append("<w:tr>")
        cells.forEach { cell ->
            append("<w:tc>")
            append(docxParagraph(cell, bold = bold, fontSizeHalfPt = 20))
            append("</w:tc>")
        }
        append("</w:tr>")
    }

    private fun writePptx(file: File, doc: GeneratedDocContent) {
        val slides = effectiveSlides(doc)

        val slideOverrides = slides.indices.joinToString("\n") { idx ->
            """  <Override PartName="/ppt/slides/slide${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
        }

        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
              <Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
              <Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
              <Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>
            $slideOverrides
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
            </Relationships>
        """.trimIndent()

        val presRelsList = buildString {
            appendLine("""  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>""")
            appendLine("""  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="theme/theme1.xml"/>""")
            slides.indices.forEach { idx ->
                appendLine("""  <Relationship Id="rId${idx + 3}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${idx + 1}.xml"/>""")
            }
        }
        val presRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            $presRelsList</Relationships>
        """.trimIndent()

        val slideIdList = slides.indices.joinToString("\n") { idx ->
            """    <p:sldId id="${256 + idx}" r:id="rId${idx + 3}"/>"""
        }
        val presentationXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                            xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                            xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>
              <p:sldIdLst>
            $slideIdList
              </p:sldIdLst>
              <p:sldSz cx="9144000" cy="5143500"/>
              <p:notesSz cx="6858000" cy="9144000"/>
            </p:presentation>
        """.trimIndent()

        val slideMasterRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
            </Relationships>
        """.trimIndent()

        val slideMasterXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                         xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                         xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
              <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
              <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
            </p:sldMaster>
        """.trimIndent()

        val slideLayoutRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
            </Relationships>
        """.trimIndent()

        val slideLayoutXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                         xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                         xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank">
              <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
            </p:sldLayout>
        """.trimIndent()

        val themeXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="Lumina Theme">
              <a:themeElements>
                <a:clrScheme name="Lumina">
                  <a:dk1><a:srgbClr val="0F172A"/></a:dk1>
                  <a:lt1><a:srgbClr val="FFFFFF"/></a:lt1>
                  <a:dk2><a:srgbClr val="1E293B"/></a:dk2>
                  <a:lt2><a:srgbClr val="F8FAFC"/></a:lt2>
                  <a:accent1><a:srgbClr val="10B981"/></a:accent1>
                  <a:accent2><a:srgbClr val="6366F1"/></a:accent2>
                  <a:accent3><a:srgbClr val="0EA5E9"/></a:accent3>
                  <a:accent4><a:srgbClr val="F59E0B"/></a:accent4>
                  <a:accent5><a:srgbClr val="EC4899"/></a:accent5>
                  <a:accent6><a:srgbClr val="14B8A6"/></a:accent6>
                  <a:hlink><a:srgbClr val="0EA5E9"/></a:hlink>
                  <a:folHlink><a:srgbClr val="6366F1"/></a:folHlink>
                </a:clrScheme>
                <a:fontScheme name="Lumina"><a:majorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/></a:majorFont><a:minorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/></a:minorFont></a:fontScheme>
                <a:fmtScheme name="Lumina"><a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:fillStyleLst><a:lnStyleLst><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme>
              </a:themeElements>
            </a:theme>
        """.trimIndent()

        val slideRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
            </Relationships>
        """.trimIndent()

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            zos.writeEntry("[Content_Types].xml", contentTypes)
            zos.writeEntry("_rels/.rels", rootRels)
            zos.writeEntry("ppt/_rels/presentation.xml.rels", presRels)
            zos.writeEntry("ppt/presentation.xml", presentationXml)
            zos.writeEntry("ppt/slideMasters/_rels/slideMaster1.xml.rels", slideMasterRels)
            zos.writeEntry("ppt/slideMasters/slideMaster1.xml", slideMasterXml)
            zos.writeEntry("ppt/slideLayouts/_rels/slideLayout1.xml.rels", slideLayoutRels)
            zos.writeEntry("ppt/slideLayouts/slideLayout1.xml", slideLayoutXml)
            zos.writeEntry("ppt/theme/theme1.xml", themeXml)

            slides.forEachIndexed { idx, slide ->
                val num = idx + 1
                zos.writeEntry("ppt/slides/_rels/slide$num.xml.rels", slideRels)
                zos.writeEntry("ppt/slides/slide$num.xml", buildSlideXml(slide))
            }
        }
    }

    private fun buildSlideXml(slide: GeneratedSlide): String {
        val bulletParas = slide.bullets.ifEmpty { listOf(slide.speakerNote.ifBlank { "Key overview" }) }
            .joinToString("\n") { bullet ->
                """        <a:p><a:pPr marL="228600" indent="-228600"/><a:r><a:rPr lang="en-US" sz="2000"><a:solidFill><a:srgbClr val="1E293B"/></a:solidFill></a:rPr><a:t>• ${xmlEscape(bullet)}</a:t></a:r></a:p>"""
            }
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                   xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                   xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:cSld>
                <p:spTree>
                  <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
                  <p:grpSpPr/>
                  <p:sp>
                    <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr><a:spLocks noGrp="1"/></p:cNvSpPr><p:nvPr/></p:nvSpPr>
                    <p:spPr><a:xfrm><a:off x="457200" y="365760"/><a:ext cx="8229600" cy="914400"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
                    <p:txBody><a:bodyPr/><a:lstStyle/>
                      <a:p><a:r><a:rPr lang="en-US" sz="3200" b="1"><a:solidFill><a:srgbClr val="0D6E5C"/></a:solidFill></a:rPr><a:t>${xmlEscape(slide.title)}</a:t></a:r></a:p>
                    </p:txBody>
                  </p:sp>
                  <p:sp>
                    <p:nvSpPr><p:cNvPr id="3" name="Body"/><p:cNvSpPr><a:spLocks noGrp="1"/></p:cNvSpPr><p:nvPr/></p:nvSpPr>
                    <p:spPr><a:xfrm><a:off x="457200" y="1371600"/><a:ext cx="8229600" cy="3291840"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
                    <p:txBody><a:bodyPr/><a:lstStyle/>
            $bulletParas
                    </p:txBody>
                  </p:sp>
                </p:spTree>
              </p:cSld>
            </p:sld>
        """.trimIndent()
    }

    private fun writeXlsx(file: File, doc: GeneratedDocContent) {
        val rows = effectiveRows(doc)
        val strings = linkedMapOf<String, Int>()
        fun intern(value: String): Int = strings.getOrPut(value) { strings.size }

        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-officedocument.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
              <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
              <Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>
              <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
            </Types>
        """.trimIndent().replace("relationships+xml", "package.relationships+xml")

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>
        """.trimIndent()

        val workbookRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>
              <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
            </Relationships>
        """.trimIndent()

        val sheetName = doc.title.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim().take(28).ifBlank { "Lumina Sheet" }
        val workbookXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                      xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets>
                <sheet name="${xmlEscape(sheetName)}" sheetId="1" r:id="rId1"/>
              </sheets>
            </workbook>
        """.trimIndent()

        val stylesXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>
              <fills count="1"><fill><patternFill patternType="none"/></fill></fills>
              <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
              <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
              <cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>
            </styleSheet>
        """.trimIndent()

        val sheetRowsXml = buildString {
            rows.forEachIndexed { rowIdx, rowCells ->
                val rowNum = rowIdx + 1
                append("    <row r=\"$rowNum\">")
                rowCells.forEachIndexed { colIdx, rawVal ->
                    val ref = "${columnRef(colIdx)}$rowNum"
                    val trimmed = rawVal.trim()
                    val numVal = trimmed.toDoubleOrNull()
                    val isSafeNumeric = numVal != null &&
                        numVal.isFinite() &&
                        (trimmed == "0" || trimmed.startsWith("0.") || !trimmed.startsWith("0"))
                    if (isSafeNumeric) {
                        append("<c r=\"$ref\"><v>$trimmed</v></c>")
                    } else {
                        val idx = intern(trimmed)
                        append("<c r=\"$ref\" t=\"s\"><v>$idx</v></c>")
                    }
                }
                appendLine("</row>")
            }
        }

        val worksheetXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
        """.trimIndent() + "\n" + sheetRowsXml + "  </sheetData>\n</worksheet>"

        val sharedStringsXml = buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            appendLine("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${strings.size}" uniqueCount="${strings.size}">""")
            strings.keys.forEach { str ->
                appendLine("""  <si><t xml:space="preserve">${xmlEscape(str)}</t></si>""")
            }
            append("</sst>")
        }

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            zos.writeEntry("[Content_Types].xml", contentTypes)
            zos.writeEntry("_rels/.rels", rootRels)
            zos.writeEntry("xl/_rels/workbook.xml.rels", workbookRels)
            zos.writeEntry("xl/workbook.xml", workbookXml)
            zos.writeEntry("xl/styles.xml", stylesXml)
            zos.writeEntry("xl/sharedStrings.xml", sharedStringsXml)
            zos.writeEntry("xl/worksheets/sheet1.xml", worksheetXml)
        }
    }

    private fun effectiveSlides(doc: GeneratedDocContent): List<GeneratedSlide> {
        if (doc.slides.isNotEmpty()) return doc.slides
        val fromSections = doc.sections.map { sec ->
            val bullets = sec.body.split('\n')
                .map { it.trim().removePrefix("- ").removePrefix("• ") }
                .filter { it.isNotBlank() }
                .ifEmpty { listOf(sec.body) }
            GeneratedSlide(title = sec.heading, bullets = bullets.take(5))
        }
        return if (fromSections.isNotEmpty()) {
            listOf(GeneratedSlide(doc.title, listOf(doc.subtitle.ifBlank { "Overview" }))) + fromSections
        } else {
            listOf(GeneratedSlide(doc.title.ifBlank { "Presentation" }, listOf(doc.subtitle.ifBlank { "Generated by Lumina" })))
        }
    }

    private fun effectiveRows(doc: GeneratedDocContent): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        if (doc.tableHeaders.isNotEmpty()) {
            rows.add(doc.tableHeaders)
        }
        if (doc.tableRows.isNotEmpty()) {
            rows.addAll(doc.tableRows)
        }
        if (rows.isEmpty()) {
            rows.add(listOf("Section", "Details"))
            doc.sections.forEach { sec ->
                rows.add(listOf(sec.heading, sec.body))
            }
        }
        return rows
    }

    private fun columnRef(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun ZipOutputStream.writeEntry(name: String, text: String) {
        putNextEntry(ZipEntry(name))
        write(text.trimStart().toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun xmlEscape(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
