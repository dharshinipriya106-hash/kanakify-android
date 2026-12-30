package com.example.data

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure Kotlin OOXML (.xlsx) SpreadsheetML writer.
 * Produces real Microsoft Excel / Google Sheets / LibreOffice compatible .xlsx archives
 * with zero external dependencies (lightweight, fast, minSdk 24 safe).
 */
object XlsxWorkbookWriter {

    sealed class CellValue {
        data class Text(val value: String) : CellValue()
        data class Number(val value: Double, val isCurrency: Boolean = false) : CellValue()
        data class Integer(val value: Long) : CellValue()
        data object Blank : CellValue()
    }

    data class SheetData(
        val name: String,
        val headers: List<String>,
        val rows: List<List<CellValue>>,
        val columnWidths: List<Double> = emptyList(),
        val bannerLines: List<String> = emptyList()
    )

    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun writeToBytes(sheets: List<SheetData>): ByteArray {
        val out = ByteArrayOutputStream()
        writeToStream(sheets, out)
        return out.toByteArray()
    }

    fun writeToStream(sheets: List<SheetData>, outputStream: OutputStream) {
        val sanitizedSheets = sheets.mapIndexed { idx, s ->
            s.copy(name = uniqueSheetName(s.name, idx, sheets))
        }
        ZipOutputStream(outputStream).use { zip ->
            putEntry(zip, "[Content_Types].xml", buildContentTypes(sanitizedSheets.size))
            putEntry(zip, "_rels/.rels", buildRootRels())
            putEntry(zip, "xl/workbook.xml", buildWorkbookXml(sanitizedSheets))
            putEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRels(sanitizedSheets.size))
            putEntry(zip, "xl/styles.xml", buildStylesXml())
            sanitizedSheets.forEachIndexed { index, sheet ->
                putEntry(zip, "xl/worksheets/sheet${index + 1}.xml", buildWorksheetXml(sheet))
            }
        }
    }

    private fun putEntry(zip: ZipOutputStream, path: String, xml: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(xml.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun uniqueSheetName(raw: String, index: Int, all: List<SheetData>): String {
        val cleaned = raw
            .replace(Regex("""[\\/*?:\[\]]"""), " ")
            .trim()
            .ifBlank { "Sheet${index + 1}" }
            .take(31)
        val earlierSame = all.take(index).count {
            it.name.replace(Regex("""[\\/*?:\[\]]"""), " ").trim().take(31).equals(cleaned, ignoreCase = true)
        }
        return if (earlierSame == 0) cleaned else (cleaned.take(28) + "_${earlierSame + 1}")
    }

    private fun buildContentTypes(sheetCount: Int): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        sb.append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        sb.append("""<Default Extension="xml" ContentType="application/xml"/>""")
        sb.append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        sb.append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            sb.append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        sb.append("""</Types>""")
        return sb.toString()
    }

    private fun buildRootRels(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun buildWorkbookXml(sheets: List<SheetData>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        sb.append("""<sheets>""")
        sheets.forEachIndexed { index, sheet ->
            val rId = index + 1
            sb.append("""<sheet name="${escXml(sheet.name)}" sheetId="$rId" r:id="rId$rId"/>""")
        }
        sb.append("""</sheets>""")
        sb.append("""</workbook>""")
        return sb.toString()
    }

    private fun buildWorkbookRels(sheetCount: Int): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            sb.append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        sb.append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        sb.append("""</Relationships>""")
        return sb.toString()
    }

    /**
     * Cell style indices:
     * 0 = Default body text
     * 1 = Header (Navy #0B2050 fill, bold white font)
     * 2 = Currency INR (#,##0.00)
     * 3 = Banner title (Soft icy blue #EAF3FF fill, bold navy font)
     * 4 = Integer
     */
    private fun buildStylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<numFmts count="1">""" +
            """<numFmt numFmtId="164" formatCode="&quot;₹&quot;#,##0.00"/>""" +
            """</numFmts>""" +
            """<fonts count="3">""" +
            """<font><sz val="11"/><color rgb="FF0F172A"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="12"/><color rgb="FF0B2050"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="4">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FF0B2050"/><bgColor indexed="64"/></patternFill></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FFEAF3FF"/><bgColor indexed="64"/></patternFill></fill>""" +
            """</fills>""" +
            """<borders count="2">""" +
            """<border><left/><right/><top/><bottom/><diagonal/></border>""" +
            """<border>""" +
            """<left style="thin"><color rgb="FFCBD5E1"/></left>""" +
            """<right style="thin"><color rgb="FFCBD5E1"/></right>""" +
            """<top style="thin"><color rgb="FFCBD5E1"/></top>""" +
            """<bottom style="thin"><color rgb="FFCBD5E1"/></bottom>""" +
            """<diagonal/>""" +
            """</border>""" +
            """</borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="5">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>""" +
            """<xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>""" +
            """<xf numFmtId="0" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1"/>""" +
            """<xf numFmtId="1" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>""" +
            """</cellXfs>""" +
            """</styleSheet>"""

    private fun buildWorksheetXml(sheet: SheetData): String {
        val sb = StringBuilder()
        val colCount = maxOf(sheet.headers.size, sheet.rows.maxOfOrNull { it.size } ?: 1, 1)
        val headerRowNum = sheet.bannerLines.size + 1

        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")

        // Frozen header pane
        sb.append("""<sheetViews><sheetView workbookViewId="0">""")
        sb.append("""<pane ySplit="$headerRowNum" topLeftCell="A${headerRowNum + 1}" activePane="bottomLeft" state="frozen"/>""")
        sb.append("""</sheetView></sheetViews>""")

        // Column widths
        sb.append("""<cols>""")
        for (c in 1..colCount) {
            val headerLen = sheet.headers.getOrNull(c - 1)?.length ?: 10
            val width = sheet.columnWidths.getOrNull(c - 1) ?: (headerLen + 6).coerceIn(12, 34).toDouble()
            sb.append("""<col min="$c" max="$c" width="$width" customWidth="1"/>""")
        }
        sb.append("""</cols>""")

        sb.append("""<sheetData>""")
        var rowNum = 1

        // Optional metadata banner rows
        sheet.bannerLines.forEach { line ->
            sb.append("""<row r="$rowNum">""")
            sb.append(inlineStrCell("A$rowNum", line, styleIndex = 3))
            sb.append("""</row>""")
            rowNum++
        }

        // Header row
        sb.append("""<row r="$rowNum" ht="24" customHeight="1">""")
        sheet.headers.forEachIndexed { colIdx, h ->
            sb.append(inlineStrCell("${colRef(colIdx)}$rowNum", h, styleIndex = 1))
        }
        sb.append("""</row>""")
        rowNum++

        // Data rows
        sheet.rows.forEach { row ->
            sb.append("""<row r="$rowNum">""")
            row.forEachIndexed { colIdx, cell ->
                val ref = "${colRef(colIdx)}$rowNum"
                when (cell) {
                    is CellValue.Text -> sb.append(inlineStrCell(ref, cell.value, styleIndex = 0))
                    is CellValue.Number -> {
                        val safeVal = if (cell.value.isFinite()) cell.value else 0.0
                        val sIdx = if (cell.isCurrency) 2 else 0
                        sb.append("""<c r="$ref" s="$sIdx"><v>$safeVal</v></c>""")
                    }
                    is CellValue.Integer -> {
                        sb.append("""<c r="$ref" s="4"><v>${cell.value}</v></c>""")
                    }
                    CellValue.Blank -> sb.append("""<c r="$ref" s="0"/>""")
                }
            }
            sb.append("""</row>""")
            rowNum++
        }

        sb.append("""</sheetData>""")

        // AutoFilter on header row through last column & last data row
        val lastRow = maxOf(headerRowNum, rowNum - 1)
        if (sheet.headers.isNotEmpty()) {
            sb.append("""<autoFilter ref="A$headerRowNum:${colRef(colCount - 1)}$lastRow"/>""")
        }

        sb.append("""</worksheet>""")
        return sb.toString()
    }

    private fun inlineStrCell(ref: String, value: String, styleIndex: Int): String {
        val safe = escXml(stripInvalidXmlChars(value))
        return """<c r="$ref" t="inlineStr" s="$styleIndex"><is><t xml:space="preserve">$safe</t></is></c>"""
    }

    private fun colRef(zeroBased: Int): String {
        var n = zeroBased
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun escXml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun stripInvalidXmlChars(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val code = ch.code
            if (code == 0x9 || code == 0xA || code == 0xD || (code in 0x20..0xD7FF) || (code in 0xE000..0xFFFD)) {
                sb.append(ch)
            }
        }
        return sb.toString()
    }
}
