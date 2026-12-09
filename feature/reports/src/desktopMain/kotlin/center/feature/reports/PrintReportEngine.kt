package center.feature.reports

import center.ui.localization.AppLanguage
import kotlinx.datetime.LocalDate
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.font.LineBreakMeasurer
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.text.AttributedString
import javax.imageio.ImageIO
import kotlin.math.ceil

internal object PrintPalette {
    val NavyHeader = Color(0x1B365D)
    val NavyHeaderBorder = Color(0x33527F)
    val NavyInk = Color(0x172554)
    val BodyInk = Color(0x1E293B)
    val MutedInk = Color(0x475569)
    val LightInk = Color(0x64748B)
    val BannerSubInk = Color(0xDCE4F0)
    val GoldAccent = Color(0xD5A94F)
    val GoldInk = Color(0x92400E)
    val GoldTint = Color(0xFEF3C7)
    val PeriodBg = Color(0xF7F3E8)
    val AltRowBg = Color(0xF4F7FB)
    val SummaryBg = Color(0xF8FAFC)
    val Border = Color(0xCBD5E1)
    val SuccessInk = Color(0x115E59)
    val SuccessTint = Color(0xCCFBF1)
    val DangerInk = Color(0x9F1239)
    val DangerTint = Color(0xFFE4E6)
    val IndigoInk = Color(0x3730A3)
    val IndigoTint = Color(0xE0E7FF)
    val PrivateInk = Color(0x9D174D)
    val PrivateTint = Color(0xFCE7F3)
}

internal enum class CellAlign { START, CENTER, END }

internal data class TableColumnSpec(
    val header: String,
    val weight: Float,
    val align: CellAlign = CellAlign.START,
)

internal data class TableCellSpec(
    val text: String,
    val bold: Boolean = false,
    val color: Color = PrintPalette.BodyInk,
    val align: CellAlign? = null,
    val badgeBg: Color? = null,
    val badgeBorder: Color? = null,
)

internal data class KpiCardSpec(
    val label: String,
    val value: String,
    val accent: Color = PrintPalette.NavyHeader,
    val valueColor: Color = PrintPalette.NavyInk,
    val sublabel: String? = null,
)

/** Shared 300 DPI Java2D + PDFBox print renderer with Almarai RTL shaping and logo support. */
internal object PrintReportEngine {
    const val DPI_SCALE = 300f / 72f
    private const val GLYPH_PAD = 6

    private val frc = FontRenderContext(null, true, true)

    private val almaraiRegular: Font by lazy {
        PrintReportEngine::class.java.getResourceAsStream("/fonts/almarai_regular.ttf")!!.use {
            Font.createFont(Font.TRUETYPE_FONT, it)
        }
    }

    private val almaraiBold: Font by lazy {
        PrintReportEngine::class.java.getResourceAsStream("/fonts/almarai_bold.ttf")!!.use {
            Font.createFont(Font.TRUETYPE_FONT, it)
        }
    }

    private val sansRegular: Font = Font(Font.SANS_SERIF, Font.PLAIN, 12)
    private val sansBold: Font = Font(Font.SANS_SERIF, Font.BOLD, 12)

    private val logoImage: BufferedImage? by lazy {
        PrintReportEngine::class.java.getResourceAsStream("/images/center_one_logo.png")?.use {
            ImageIO.read(it)
        }
    }

    fun loadEmbeddedFont(document: PDDocument): PDType0Font =
        PrintReportEngine::class.java.getResourceAsStream("/fonts/almarai_regular.ttf")!!.use {
            PDType0Font.load(document, it, true)
        }

    fun createLogoXObject(document: PDDocument): PDImageXObject? = logoImage?.let { LosslessFactory.createFromImage(document, it) }

    fun embedSearchableMarker(
        stream: PDPageContentStream,
        embeddedFont: PDType0Font,
    ) {
        stream.beginText()
        stream.setFont(embeddedFont, 1f)
        stream.setRenderingMode(RenderingMode.NEITHER)
        stream.newLineAtOffset(0f, 0f)
        stream.showText("Center One")
        stream.endText()
    }

    private fun cleanForShaping(text: String): String =
        text
            .replace("\u2066", "")
            .replace("\u2069", "")
            .replace("\u200E", "")
            .replace("\u200F", "")

    private fun containsArabic(text: String): Boolean = text.any { ch -> Character.UnicodeBlock.of(ch) == Character.UnicodeBlock.ARABIC }

    private fun selectFont(
        text: String,
        bold: Boolean,
        language: AppLanguage,
    ): Font {
        val base =
            if (language == AppLanguage.Arabic || containsArabic(text)) {
                if (bold) almaraiBold else almaraiRegular
            } else {
                val candidate = if (bold) sansBold else sansRegular
                if (candidate.canDisplayUpTo(text) == -1) {
                    candidate
                } else if (bold) {
                    almaraiBold
                } else {
                    almaraiRegular
                }
            }
        return base
    }

    private fun attributed(
        text: String,
        sizePt: Float,
        bold: Boolean,
        language: AppLanguage,
    ): AttributedString {
        val font = selectFont(text, bold, language).deriveFont(sizePt * DPI_SCALE)
        return AttributedString(text).apply {
            addAttribute(TextAttribute.FONT, font)
            if (language == AppLanguage.Arabic || containsArabic(text)) {
                addAttribute(TextAttribute.RUN_DIRECTION, TextAttribute.RUN_DIRECTION_RTL)
            }
        }
    }

    fun wrappedLines(
        rawText: String,
        sizePt: Float,
        maxWidthPt: Float,
        language: AppLanguage,
        bold: Boolean = false,
    ): List<String> {
        val cleaned = cleanForShaping(rawText)
        if (cleaned.isEmpty()) return listOf("")
        val safeWidth = maxWidthPt.coerceAtLeast(8f) * DPI_SCALE
        return cleaned.split('\n').flatMap { paragraph ->
            if (paragraph.isEmpty()) {
                listOf("")
            } else {
                val iterator = attributed(paragraph, sizePt, bold, language).iterator
                val measurer = LineBreakMeasurer(iterator, frc)
                val lines = mutableListOf<String>()
                while (measurer.position < iterator.endIndex) {
                    val start = measurer.position
                    measurer.nextLayout(safeWidth, iterator.endIndex, false) ?: break
                    val end = measurer.position
                    val slice = paragraph.substring(start, end).trim()
                    if (slice.isNotEmpty()) lines += slice
                    if (end <= start) break
                }
                lines.ifEmpty { listOf(paragraph) }
            }
        }
    }

    fun measureText(
        rawText: String,
        sizePt: Float,
        bold: Boolean,
        language: AppLanguage,
    ): Pair<Float, Float> {
        val cleaned = cleanForShaping(rawText)
        if (cleaned.isEmpty()) return 0f to sizePt * 1.2f
        val layout = TextLayout(attributed(cleaned, sizePt, bold, language).iterator, frc)
        val widthPt = layout.advance / DPI_SCALE
        val heightPt = (layout.ascent + layout.descent + layout.leading) / DPI_SCALE
        return widthPt to heightPt
    }

    fun drawTextLine(
        document: PDDocument,
        stream: PDPageContentStream,
        rawText: String,
        x: Float,
        topY: Float,
        boxWidth: Float,
        sizePt: Float,
        color: Color,
        bold: Boolean,
        language: AppLanguage,
        align: CellAlign = CellAlign.START,
    ) {
        val cleaned = cleanForShaping(rawText)
        if (cleaned.isBlank()) return
        val layout = TextLayout(attributed(cleaned, sizePt, bold, language).iterator, frc)
        val imgW = ceil(layout.advance).toInt().coerceAtLeast(1) + GLYPH_PAD * 2
        val imgH = ceil(layout.ascent + layout.descent + layout.leading).toInt().coerceAtLeast(1) + GLYPH_PAD * 2
        val image = BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            graphics.color = color
            layout.draw(graphics, GLYPH_PAD.toFloat(), GLYPH_PAD + layout.ascent)
        } finally {
            graphics.dispose()
        }
        val pdImage = LosslessFactory.createFromImage(document, image)
        val visualW = pdImage.width / DPI_SCALE
        val visualH = pdImage.height / DPI_SCALE
        val effectiveLeft =
            when (resolvedHorizontal(align, language)) {
                ResolvedAlign.LEFT -> x
                ResolvedAlign.CENTER -> x + ((boxWidth - visualW) / 2f).coerceAtLeast(0f)
                ResolvedAlign.RIGHT -> x + (boxWidth - visualW).coerceAtLeast(0f)
            }
        stream.drawImage(pdImage, effectiveLeft, topY - visualH + GLYPH_PAD / DPI_SCALE, visualW, visualH)
    }

    fun drawWrappedText(
        document: PDDocument,
        stream: PDPageContentStream,
        rawText: String,
        x: Float,
        topY: Float,
        boxWidth: Float,
        sizePt: Float,
        color: Color,
        bold: Boolean,
        language: AppLanguage,
        align: CellAlign = CellAlign.START,
        lineHeightFactor: Float = 1.32f,
    ): Float {
        val lineHeight = sizePt * lineHeightFactor
        var cursor = topY
        wrappedLines(rawText, sizePt, boxWidth, language, bold).forEach { line ->
            drawTextLine(document, stream, line, x, cursor, boxWidth, sizePt, color, bold, language, align)
            cursor -= lineHeight
        }
        return cursor
    }

    fun drawPillBadge(
        document: PDDocument,
        stream: PDPageContentStream,
        label: String,
        x: Float,
        topY: Float,
        boxWidth: Float,
        fontSizePt: Float,
        bgColor: Color,
        textColor: Color,
        borderColor: Color,
        language: AppLanguage,
        align: CellAlign = CellAlign.START,
    ): Float {
        val (textW, textH) = measureText(label, fontSizePt, bold = true, language)
        val padX = 5.5f
        val padY = 2.2f
        val pillW = (textW + padX * 2f).coerceAtMost(boxWidth)
        val pillH = textH + padY * 2f
        val pillX =
            when (resolvedHorizontal(align, language)) {
                ResolvedAlign.LEFT -> x
                ResolvedAlign.CENTER -> x + ((boxWidth - pillW) / 2f).coerceAtLeast(0f)
                ResolvedAlign.RIGHT -> x + (boxWidth - pillW).coerceAtLeast(0f)
            }
        val pillBottom = topY - pillH
        fillRoundedRect(stream, pillX, pillBottom, pillW, pillH, 3f, bgColor)
        strokeRoundedRect(stream, pillX, pillBottom, pillW, pillH, 3f, borderColor, 0.5f)
        drawTextLine(
            document = document,
            stream = stream,
            rawText = label,
            x = pillX + padX,
            topY = topY - padY + 0.5f,
            boxWidth = pillW - padX * 2f,
            sizePt = fontSizePt,
            color = textColor,
            bold = true,
            language = language,
            align = CellAlign.CENTER,
        )
        return pillBottom
    }

    fun fillRoundedRect(
        stream: PDPageContentStream,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        fill: Color,
    ) {
        roundedRectPath(stream, x, y, width, height, radius)
        stream.setNonStrokingColor(fill)
        stream.fill()
    }

    fun strokeRoundedRect(
        stream: PDPageContentStream,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        stroke: Color,
        lineWidth: Float = 0.7f,
    ) {
        roundedRectPath(stream, x, y, width, height, radius)
        stream.setStrokingColor(stroke)
        stream.setLineWidth(lineWidth)
        stream.stroke()
    }

    private fun roundedRectPath(
        stream: PDPageContentStream,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
    ) {
        val r = radius.coerceAtMost(minOf(width, height) / 2f)
        val k = 0.5522848f * r
        stream.moveTo(x + r, y)
        stream.lineTo(x + width - r, y)
        stream.curveTo(x + width - r + k, y, x + width, y + r - k, x + width, y + r)
        stream.lineTo(x + width, y + height - r)
        stream.curveTo(x + width, y + height - r + k, x + width - r + k, y + height, x + width - r, y + height)
        stream.lineTo(x + r, y + height)
        stream.curveTo(x + r - k, y + height, x, y + height - r + k, x, y + height - r)
        stream.lineTo(x, y + r)
        stream.curveTo(x, y + r - k, x + r - k, y, x + r, y)
        stream.closePath()
    }

    fun drawBox(
        stream: PDPageContentStream,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        fill: Color,
        border: Color = PrintPalette.Border,
        borderWidth: Float = 0.55f,
    ) {
        stream.setNonStrokingColor(fill)
        stream.addRect(x, y, width, height)
        stream.fill()
        stream.setStrokingColor(border)
        stream.setLineWidth(borderWidth)
        stream.addRect(x, y, width, height)
        stream.stroke()
    }

    fun localizedMonthYear(
        month: LocalDate,
        language: AppLanguage,
    ): String {
        val arabic =
            listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
        val english =
            listOf(
                "January",
                "February",
                "March",
                "April",
                "May",
                "June",
                "July",
                "August",
                "September",
                "October",
                "November",
                "December",
            )
        return if (language == AppLanguage.Arabic) {
            "${arabic[month.monthNumber - 1]} ${month.year}"
        } else {
            "${english[month.monthNumber - 1]} ${month.year}"
        }
    }

    private enum class ResolvedAlign { LEFT, CENTER, RIGHT }

    private fun resolvedHorizontal(
        align: CellAlign,
        language: AppLanguage,
    ): ResolvedAlign =
        when (align) {
            CellAlign.CENTER -> ResolvedAlign.CENTER
            CellAlign.START -> if (language == AppLanguage.Arabic) ResolvedAlign.RIGHT else ResolvedAlign.LEFT
            CellAlign.END -> if (language == AppLanguage.Arabic) ResolvedAlign.LEFT else ResolvedAlign.RIGHT
        }
}

/**
 * Multi-page A4 Portrait formal report writer with Center One branding, metadata summary boxes,
 * KPI cards, bordered tables with #1B365D navy headers, and formal Page X of Y footers.
 */
internal class FormalPortraitReportWriter(
    private val title: String,
    private val subtitle: String,
    private val periodOrRef: String,
    private val generatedDateLabel: String,
    private val language: AppLanguage,
) {
    private val document = PDDocument()
    private val embeddedFont = PrintReportEngine.loadEmbeddedFont(document)
    private val logoXObject = PrintReportEngine.createLogoXObject(document)

    private val pageWidth = PDRectangle.A4.width
    private val pageHeight = PDRectangle.A4.height
    private val margin = 32f
    private val contentWidth = pageWidth - margin * 2
    private val footerTop = 44f
    private val bottomSafeY = 52f

    private var currentPage: PDPage? = null
    private var y = 0f

    init {
        startNewPage(firstPage = true)
    }

    fun startNewPage(firstPage: Boolean = false) {
        val page = PDPage(PDRectangle.A4)
        document.addPage(page)
        currentPage = page
        val rtl = language == AppLanguage.Arabic
        PDPageContentStream(document, page).use { stream ->
            if (firstPage) {
                PrintReportEngine.embedSearchableMarker(stream, embeddedFont)
                val bannerH = 66f
                val bannerBottom = pageHeight - margin - bannerH
                PrintReportEngine.fillRoundedRect(stream, margin, bannerBottom, contentWidth, bannerH, 6f, PrintPalette.NavyHeader)
                // Gold accent rule at the bottom of the banner
                stream.setNonStrokingColor(PrintPalette.GoldAccent)
                stream.addRect(margin, bannerBottom - 3f, contentWidth, 3f)
                stream.fill()

                val logoSize = 46f
                val logoX = if (rtl) pageWidth - margin - 12f - logoSize else margin + 12f
                val logoY = bannerBottom + (bannerH - logoSize) / 2f
                logoXObject?.let { stream.drawImage(it, logoX, logoY, logoSize, logoSize) }

                val titleAreaWidth = contentWidth - 220f
                val titleX = if (rtl) pageWidth - margin - 12f - logoSize - 12f - titleAreaWidth else margin + 12f + logoSize + 12f
                val brand = if (rtl) "سنتر ون التعليمي" else "Center One Educational Center"
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    brand,
                    titleX,
                    bannerBottom + bannerH - 11f,
                    titleAreaWidth,
                    9.5f,
                    PrintPalette.GoldAccent,
                    true,
                    language,
                    CellAlign.START,
                )
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    title,
                    titleX,
                    bannerBottom + bannerH - 26f,
                    titleAreaWidth,
                    15f,
                    Color.WHITE,
                    true,
                    language,
                    CellAlign.START,
                )
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    subtitle,
                    titleX,
                    bannerBottom + bannerH - 46f,
                    titleAreaWidth,
                    9.5f,
                    PrintPalette.BannerSubInk,
                    false,
                    language,
                    CellAlign.START,
                )

                val metaBoxW = 148f
                val metaBoxX = if (rtl) margin + 12f else pageWidth - margin - 12f - metaBoxW
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    periodOrRef,
                    metaBoxX,
                    bannerBottom + bannerH - 18f,
                    metaBoxW,
                    10.5f,
                    Color.WHITE,
                    true,
                    language,
                    CellAlign.END,
                )
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    generatedDateLabel,
                    metaBoxX,
                    bannerBottom + bannerH - 38f,
                    metaBoxW,
                    8.5f,
                    PrintPalette.BannerSubInk,
                    false,
                    language,
                    CellAlign.END,
                )
                y = bannerBottom - 16f
            } else {
                val bannerH = 38f
                val bannerBottom = pageHeight - margin - bannerH
                PrintReportEngine.fillRoundedRect(stream, margin, bannerBottom, contentWidth, bannerH, 4f, PrintPalette.NavyHeader)
                stream.setNonStrokingColor(PrintPalette.GoldAccent)
                stream.addRect(margin, bannerBottom - 2f, contentWidth, 2f)
                stream.fill()

                val logoSize = 26f
                val logoX = if (rtl) pageWidth - margin - 10f - logoSize else margin + 10f
                logoXObject?.let { stream.drawImage(it, logoX, bannerBottom + 6f, logoSize, logoSize) }

                val titleX = if (rtl) margin + 150f else margin + 10f + logoSize + 10f
                val titleW = contentWidth - 170f - logoSize
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    title,
                    titleX,
                    bannerBottom + bannerH - 12f,
                    titleW,
                    11.5f,
                    Color.WHITE,
                    true,
                    language,
                    CellAlign.START,
                )
                val refX = if (rtl) margin + 10f else pageWidth - margin - 150f
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    periodOrRef,
                    refX,
                    bannerBottom + bannerH - 13f,
                    140f,
                    9.5f,
                    PrintPalette.BannerSubInk,
                    false,
                    language,
                    CellAlign.END,
                )
                y = bannerBottom - 14f
            }
        }
    }

    fun ensureSpace(neededHeight: Float) {
        if (y - neededHeight < bottomSafeY) startNewPage(firstPage = false)
    }

    fun addSpacer(height: Float) {
        y -= height
    }

    fun drawMetadataBox(
        items: List<Pair<String, String>>,
        columns: Int = 2,
    ) {
        if (items.isEmpty()) return
        val colCount = columns.coerceAtLeast(1)
        val rows = items.chunked(colCount)
        val innerPadX = 12f
        val innerPadY = 10f
        val colGap = 14f
        val colWidth = (contentWidth - innerPadX * 2 - colGap * (colCount - 1)) / colCount
        val rowHeights =
            rows.map { rowItems ->
                rowItems.maxOf { (label, value) ->
                    val labelLines = PrintReportEngine.wrappedLines(label, 8.5f, colWidth, language, bold = true).size
                    val valueLines = PrintReportEngine.wrappedLines(value, 10f, colWidth, language, bold = false).size
                    labelLines * 11f + valueLines * 13.5f + 4f
                }
            }
        val boxHeight = innerPadY * 2 + rowHeights.sum() + (rows.size - 1) * 6f
        ensureSpace(boxHeight + 10f)
        val boxBottom = y - boxHeight
        val rtl = language == AppLanguage.Arabic
        withStream { stream ->
            PrintReportEngine.fillRoundedRect(stream, margin, boxBottom, contentWidth, boxHeight, 5f, PrintPalette.SummaryBg)
            PrintReportEngine.strokeRoundedRect(stream, margin, boxBottom, contentWidth, boxHeight, 5f, PrintPalette.Border, 0.7f)
            var rowTop = y - innerPadY
            rows.forEachIndexed { rIndex, rowItems ->
                val rowH = rowHeights[rIndex]
                rowItems.forEachIndexed { cIndex, (label, value) ->
                    val visualCol = if (rtl) (colCount - 1 - cIndex) else cIndex
                    val x = margin + innerPadX + visualCol * (colWidth + colGap)
                    val afterLabel =
                        PrintReportEngine.drawWrappedText(
                            document,
                            stream,
                            label,
                            x,
                            rowTop,
                            colWidth,
                            8.5f,
                            PrintPalette.MutedInk,
                            true,
                            language,
                            CellAlign.START,
                        )
                    PrintReportEngine.drawWrappedText(
                        document,
                        stream,
                        value,
                        x,
                        afterLabel - 1f,
                        colWidth,
                        10f,
                        PrintPalette.NavyInk,
                        false,
                        language,
                        CellAlign.START,
                    )
                }
                rowTop -= rowH + 6f
            }
        }
        y = boxBottom - 12f
    }

    fun drawKpiRow(cards: List<KpiCardSpec>) {
        if (cards.isEmpty()) return
        val rtl = language == AppLanguage.Arabic
        val gap = 10f
        val cardWidth = (contentWidth - gap * (cards.size - 1)) / cards.size
        val cardHeight =
            cards.maxOf { card ->
                val labelLines = PrintReportEngine.wrappedLines(card.label, 8.5f, cardWidth - 16f, language, bold = true).size
                val valLines = PrintReportEngine.wrappedLines(card.value, 12.5f, cardWidth - 16f, language, bold = true).size
                val subLines = card.sublabel?.let { PrintReportEngine.wrappedLines(it, 8f, cardWidth - 16f, language).size } ?: 0
                16f + labelLines * 11.5f + valLines * 16.5f + (if (subLines > 0) subLines * 10.5f + 2f else 0f)
            }
        ensureSpace(cardHeight + 10f)
        val bottom = y - cardHeight
        withStream { stream ->
            cards.forEachIndexed { idx, card ->
                val visualIdx = if (rtl) (cards.size - 1 - idx) else idx
                val x = margin + visualIdx * (cardWidth + gap)
                PrintReportEngine.fillRoundedRect(stream, x, bottom, cardWidth, cardHeight, 5f, Color.WHITE)
                PrintReportEngine.strokeRoundedRect(stream, x, bottom, cardWidth, cardHeight, 5f, PrintPalette.Border, 0.7f)
                stream.setNonStrokingColor(card.accent)
                stream.addRect(x, y - 3f, cardWidth, 3f)
                stream.fill()
                var cursor = y - 10f
                cursor =
                    PrintReportEngine.drawWrappedText(
                        document,
                        stream,
                        card.label,
                        x + 8f,
                        cursor,
                        cardWidth - 16f,
                        8.5f,
                        PrintPalette.MutedInk,
                        true,
                        language,
                        CellAlign.START,
                    )
                cursor =
                    PrintReportEngine.drawWrappedText(
                        document,
                        stream,
                        card.value,
                        x + 8f,
                        cursor - 2f,
                        cardWidth - 16f,
                        12.5f,
                        card.valueColor,
                        true,
                        language,
                        CellAlign.START,
                    )
                card.sublabel?.let { sub ->
                    PrintReportEngine.drawWrappedText(
                        document,
                        stream,
                        sub,
                        x + 8f,
                        cursor - 1f,
                        cardWidth - 16f,
                        8f,
                        PrintPalette.LightInk,
                        false,
                        language,
                        CellAlign.START,
                    )
                }
            }
        }
        y = bottom - 12f
    }

    fun drawSectionHeader(
        sectionTitle: String,
        badge: String? = null,
    ) {
        ensureSpace(34f)
        val rtl = language == AppLanguage.Arabic
        withStream { stream ->
            val barX = if (rtl) pageWidth - margin - 4f else margin
            stream.setNonStrokingColor(PrintPalette.GoldAccent)
            stream.addRect(barX, y - 16f, 4f, 16f)
            stream.fill()
            val textX = if (rtl) margin + 60f else margin + 10f
            val textW = contentWidth - 70f
            PrintReportEngine.drawTextLine(
                document,
                stream,
                sectionTitle,
                textX,
                y,
                textW,
                12.5f,
                PrintPalette.NavyHeader,
                true,
                language,
                CellAlign.START,
            )
            badge?.let {
                val badgeX = if (rtl) margin else pageWidth - margin - 54f
                PrintReportEngine.drawPillBadge(
                    document,
                    stream,
                    it,
                    badgeX,
                    y - 1f,
                    54f,
                    8.5f,
                    PrintPalette.GoldTint,
                    PrintPalette.GoldInk,
                    PrintPalette.GoldAccent,
                    language,
                    CellAlign.END,
                )
            }
        }
        y -= 24f
    }

    fun drawHighlightBanner(
        label: String,
        value: String,
        bgColor: Color = PrintPalette.GoldTint,
        borderColor: Color = PrintPalette.GoldAccent,
        inkColor: Color = PrintPalette.NavyInk,
    ) {
        val h = 34f
        ensureSpace(h + 10f)
        val bottom = y - h
        val rtl = language == AppLanguage.Arabic
        withStream { stream ->
            PrintReportEngine.fillRoundedRect(stream, margin, bottom, contentWidth, h, 5f, bgColor)
            PrintReportEngine.strokeRoundedRect(stream, margin, bottom, contentWidth, h, 5f, borderColor, 0.9f)
            val leftW = contentWidth * 0.55f
            val rightW = contentWidth * 0.40f
            val startX = if (rtl) pageWidth - margin - 14f - leftW else margin + 14f
            val endX = if (rtl) margin + 14f else pageWidth - margin - 14f - rightW
            PrintReportEngine.drawTextLine(
                document,
                stream,
                label,
                startX,
                y - 10f,
                leftW,
                11f,
                inkColor,
                true,
                language,
                CellAlign.START,
            )
            PrintReportEngine.drawTextLine(
                document,
                stream,
                value,
                endX,
                y - 9f,
                rightW,
                13f,
                inkColor,
                true,
                language,
                CellAlign.END,
            )
        }
        y = bottom - 12f
    }

    fun drawNoteBox(
        noteTitle: String,
        body: String,
    ) {
        val lines = PrintReportEngine.wrappedLines(body, 9.5f, contentWidth - 24f, language)
        val h = 26f + lines.size * 12.5f
        ensureSpace(h + 10f)
        val bottom = y - h
        withStream { stream ->
            PrintReportEngine.fillRoundedRect(stream, margin, bottom, contentWidth, h, 5f, PrintPalette.PeriodBg)
            PrintReportEngine.strokeRoundedRect(stream, margin, bottom, contentWidth, h, 5f, PrintPalette.GoldAccent, 0.7f)
            val afterTitle =
                PrintReportEngine.drawWrappedText(
                    document,
                    stream,
                    noteTitle,
                    margin + 12f,
                    y - 8f,
                    contentWidth - 24f,
                    9.5f,
                    PrintPalette.GoldInk,
                    true,
                    language,
                    CellAlign.START,
                )
            PrintReportEngine.drawWrappedText(
                document,
                stream,
                body,
                margin + 12f,
                afterTitle - 2f,
                contentWidth - 24f,
                9.5f,
                PrintPalette.BodyInk,
                false,
                language,
                CellAlign.START,
            )
        }
        y = bottom - 12f
    }

    fun drawTable(
        columns: List<TableColumnSpec>,
        rows: List<List<TableCellSpec>>,
        emptyMessage: String,
    ) {
        require(columns.isNotEmpty())
        val rtl = language == AppLanguage.Arabic
        val totalWeight = columns.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
        val colWidths = columns.map { contentWidth * (it.weight / totalWeight) }
        val cellPadX = 6f
        val cellPadY = 5.5f
        val headerFontSize = 9.5f
        val bodyFontSize = 9.2f
        val lineHeight = bodyFontSize * 1.32f

        val headerHeight =
            maxOf(
                24f,
                columns.indices.maxOf { idx ->
                    val lines =
                        PrintReportEngine.wrappedLines(
                            columns[idx].header,
                            headerFontSize,
                            colWidths[idx] - cellPadX * 2,
                            language,
                            true,
                        )
                    lines.size * (headerFontSize * 1.32f) + cellPadY * 2
                },
            )

        fun renderHeaderRow() {
            ensureSpace(headerHeight + 24f)
            val rowBottom = y - headerHeight
            withStream { stream ->
                var cursorX = margin
                val order = if (rtl) columns.indices.reversed() else columns.indices.toList()
                order.forEach { idx ->
                    val col = columns[idx]
                    val w = colWidths[idx]
                    PrintReportEngine.drawBox(
                        stream,
                        cursorX,
                        rowBottom,
                        w,
                        headerHeight,
                        PrintPalette.NavyHeader,
                        PrintPalette.NavyHeaderBorder,
                        0.55f,
                    )
                    PrintReportEngine.drawWrappedText(
                        document,
                        stream,
                        col.header,
                        cursorX + cellPadX,
                        y - cellPadY,
                        w - cellPadX * 2,
                        headerFontSize,
                        Color.WHITE,
                        true,
                        language,
                        col.align,
                    )
                    cursorX += w
                }
            }
            y = rowBottom
        }

        renderHeaderRow()

        if (rows.isEmpty()) {
            val emptyH = 28f
            ensureSpace(emptyH)
            val rowBottom = y - emptyH
            withStream { stream ->
                PrintReportEngine.drawBox(stream, margin, rowBottom, contentWidth, emptyH, Color.WHITE, PrintPalette.Border, 0.55f)
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    emptyMessage,
                    margin + 12f,
                    y - 8f,
                    contentWidth - 24f,
                    9.5f,
                    PrintPalette.MutedInk,
                    false,
                    language,
                    CellAlign.CENTER,
                )
            }
            y = rowBottom - 12f
            return
        }

        rows.forEachIndexed { rowIndex, row ->
            val rowH =
                maxOf(
                    22f,
                    columns.indices.maxOf { idx ->
                        val cell = row.getOrNull(idx) ?: TableCellSpec("")
                        if (cell.badgeBg != null) {
                            22f
                        } else {
                            val lines =
                                PrintReportEngine.wrappedLines(
                                    cell.text,
                                    bodyFontSize,
                                    colWidths[idx] - cellPadX * 2,
                                    language,
                                    cell.bold,
                                )
                            lines.size * lineHeight + cellPadY * 2
                        }
                    },
                )
            if (y - rowH < bottomSafeY) {
                startNewPage(firstPage = false)
                renderHeaderRow()
            }
            val rowBottom = y - rowH
            val rowBg = if (rowIndex % 2 == 0) Color.WHITE else PrintPalette.AltRowBg
            withStream { stream ->
                var cursorX = margin
                val order = if (rtl) columns.indices.reversed() else columns.indices.toList()
                order.forEach { idx ->
                    val col = columns[idx]
                    val w = colWidths[idx]
                    val cell = row.getOrNull(idx) ?: TableCellSpec("")
                    val align = cell.align ?: col.align
                    PrintReportEngine.drawBox(stream, cursorX, rowBottom, w, rowH, rowBg, PrintPalette.Border, 0.5f)
                    if (cell.badgeBg != null) {
                        PrintReportEngine.drawPillBadge(
                            document,
                            stream,
                            cell.text,
                            cursorX + cellPadX,
                            y - cellPadY + 0.5f,
                            w - cellPadX * 2,
                            8.5f,
                            cell.badgeBg,
                            cell.color,
                            cell.badgeBorder ?: cell.color,
                            language,
                            align,
                        )
                    } else {
                        PrintReportEngine.drawWrappedText(
                            document,
                            stream,
                            cell.text,
                            cursorX + cellPadX,
                            y - cellPadY,
                            w - cellPadX * 2,
                            bodyFontSize,
                            cell.color,
                            cell.bold,
                            language,
                            align,
                        )
                    }
                    cursorX += w
                }
            }
            y = rowBottom
        }
        y -= 12f
    }

    fun finish(): ByteArray {
        val total = document.numberOfPages
        val rtl = language == AppLanguage.Arabic
        document.pages.forEachIndexed { index, page ->
            PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                stream.setStrokingColor(PrintPalette.Border)
                stream.setLineWidth(0.6f)
                stream.moveTo(margin, footerTop)
                stream.lineTo(pageWidth - margin, footerTop)
                stream.stroke()

                val pageLabel =
                    if (rtl) "صفحة ${index + 1} من $total" else "Page ${index + 1} of $total"
                val orgLabel =
                    if (rtl) "سنتر ون التعليمي · $title" else "Center One Educational Center · $title"
                val leftW = contentWidth * 0.65f
                val rightW = contentWidth * 0.30f
                val startX = if (rtl) pageWidth - margin - leftW else margin
                val endX = if (rtl) margin else pageWidth - margin - rightW
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    orgLabel,
                    startX,
                    footerTop - 7f,
                    leftW,
                    8.5f,
                    PrintPalette.LightInk,
                    false,
                    language,
                    CellAlign.START,
                )
                PrintReportEngine.drawTextLine(
                    document,
                    stream,
                    pageLabel,
                    endX,
                    footerTop - 7f,
                    rightW,
                    8.5f,
                    PrintPalette.MutedInk,
                    true,
                    language,
                    CellAlign.END,
                )
            }
        }
        return ByteArrayOutputStream()
            .use { out ->
                document.save(out)
                out.toByteArray()
            }.also { document.close() }
    }

    private inline fun withStream(block: (PDPageContentStream) -> Unit) {
        val target = requireNotNull(currentPage)
        PDPageContentStream(document, target, PDPageContentStream.AppendMode.APPEND, true, true).use(block)
    }
}
