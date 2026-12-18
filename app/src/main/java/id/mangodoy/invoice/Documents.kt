package id.mangodoy.invoice

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.*
import android.print.*
import android.util.Base64
import java.io.File
import java.io.FileOutputStream

class InvoiceDocument(
    private val id: String,
    private val bill: Bill,
    paper: String,
    private val profile: BusinessProfile = BusinessProfile(name = "MyInvoice"),
) {
    private val width =
        when (paper) {
            "58 mm" -> 164
            "80 mm" -> 227
            else -> 595
        }
    private val narrow = width < 300
    private val size = if (narrow) 9f else 13f
    private val margin = if (narrow) 9f else 38f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val a4 = if (narrow) null else A4Invoice(id, bill, profile)

    private data class Row(
        val text: String,
        val bold: Boolean = false,
        val right: String = "",
        val rule: Boolean = false,
    )

    private val lines = mutableListOf<Row>()

    private fun line(value: String, bold: Boolean = false) {
        paint.textSize = size
        paint.isFakeBoldText = bold
        var rest = value
        while (rest.isNotEmpty()) {
            val fit = paint.breakText(rest, true, width - 2 * margin, null).coerceAtLeast(1)
            lines += Row(rest.take(fit), bold)
            rest = rest.drop(fit)
        }
    }

    init {
        if (narrow) {
            line(profile.name.ifBlank { "MyInvoice" }, true)
            line(id)
            line("Pelanggan: " + bill.client)
            line("Tanggal pesan: " + displayDate(bill.order))
            line(
                "Tanggal terima: " +
                    bill.received.takeIf { it.isNotBlank() }?.let(::displayDate).orEmpty().ifBlank {
                        "Belum diterima"
                    }
            )
            lines += Row("Barang", true, "Jumlah", true)
            bill.items.forEach {
                line(it.name, true)
                pair(it.qty + " " + it.unit + " × " + rupiah(it.price), rupiah(it.amount()))
            }
            if (bill.discount > 0) pair("Diskon", rupiah(bill.discount))
            pair("Total", rupiah(bill.total()), true)
        }
    }

    private fun pair(label: String, value: String, bold: Boolean = false) {
        paint.isFakeBoldText = bold
        paint.textSize = size
        if (paint.measureText(label + "  " + value) > width - margin * 2) {
            line(label, bold)
            lines += Row("", bold, value)
        } else lines += Row(label, bold, value, bold)
    }

    private val step = size * 1.55f

    private fun draw(c: Canvas, rows: List<Row>, signatures: Boolean) {
        c.drawColor(Color.WHITE)
        var y = margin + size
        rows.forEach { (s, b, right, rule) ->
            if (rule) {
                paint.color = Color.LTGRAY
                c.drawLine(margin, y - size - 2, width - margin, y - size - 2, paint)
            }
            paint.color = Color.BLACK
            paint.textSize = size
            paint.isFakeBoldText = b
            c.drawText(s, margin, y, paint)
            if (right.isNotEmpty())
                c.drawText(right, width - margin - paint.measureText(right), y, paint)
            y += step
        }
        if (signatures)
            bill.signs.forEach {
                val bytes = Base64.decode(it.image, Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    c.drawBitmap(bmp, null, RectF(margin, y, margin + 96, y + 48), null)
                    bmp.recycle()
                }
                y += 60
                paint.textSize = if (narrow) 8f else 11f
                paint.isFakeBoldText = false
                c.drawText(it.role + " · " + it.name, margin, y, paint)
                y += 14
                c.drawText(displayDateTime(it.time), margin, y, paint)
                y += 18
            }
    }

    private val signatureHeight
        get() = 100 * bill.signs.size

    private val pages by lazy {
        if (narrow) lines.chunked(((842 - 2 * margin - signatureHeight) / step).toInt() - 1)
        else emptyList()
    }
    val pageCount
        get() = a4?.pageCount ?: pages.size

    fun writePdf(output: java.io.OutputStream, include: (Int) -> Boolean = { true }) {
        if (a4 != null) {
            a4.writePdf(output, include)
            return
        }
        val doc = PdfDocument()
        try {

            pages.forEachIndexed { i, rows ->
                if (!include(i)) return@forEachIndexed
                val last = i == pages.lastIndex
                val h =
                    if (narrow)
                        (2 * margin + (rows.size + 1) * step + (if (last) signatureHeight else 0))
                            .toInt() + 1
                    else 842
                val page = doc.startPage(PdfDocument.PageInfo.Builder(width, h, i + 1).create())
                draw(page.canvas, rows, last)
                doc.finishPage(page)
            }
            doc.writeTo(output)
        } finally {
            doc.close()
        }
    }

    fun export(ctx: Context, png: Boolean): File {
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 60 * 60 * 1000L
        dir.listFiles()?.forEach { old -> if (old.lastModified() < cutoff) old.delete() }
        val file = File.createTempFile(id + "-", if (png) ".png" else ".pdf", dir)
        val signatureHeight = 100 * bill.signs.size
        try {
            if (png) {
                val scale = 1080f / width
                if (a4 != null) {
                    val height =
                        kotlin.math.ceil(842f * scale * a4.pageCount).toInt()
                    require(height <= 22000) { "Invoice terlalu panjang untuk PNG. Pilih PDF." }
                    val bmp = Bitmap.createBitmap(1080, height, Bitmap.Config.ARGB_8888)
                    try {
                        val c = Canvas(bmp)
                        c.drawColor(Color.WHITE)
                        a4.drawAll(c, scale)
                        file.outputStream().use {
                            check(bmp.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                    } finally {
                        bmp.recycle()
                    }
                } else {
                    val height =
                        kotlin.math
                            .ceil((margin * 2 + (lines.size + 1) * step + signatureHeight) * scale)
                            .toInt()
                    require(height <= 22000) { "Invoice terlalu panjang untuk PNG. Pilih PDF." }
                    val bmp = Bitmap.createBitmap(1080, height, Bitmap.Config.ARGB_8888)
                    try {
                        val c = Canvas(bmp)
                        c.scale(scale, scale)
                        draw(c, lines, true)
                        file.outputStream().use {
                            check(bmp.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                    } finally {
                        bmp.recycle()
                    }
                }
            } else {
                file.outputStream().use { writePdf(it) }
            }
            return file
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }
}

private class A4Invoice(
    private val id: String,
    private val bill: Bill,
    private val profile: BusinessProfile,
) {
    private val pageWidth = 595f
    private val pageHeight = 842f
    private val left = 36f
    private val right = 559f
    private val colQty = 295f
    private val colPrice = 348f
    private val colAmount = 452f
    private val ink = Color.rgb(17, 24, 39)
    private val muted = Color.rgb(75, 85, 99)
    private val blue = Color.rgb(63, 111, 222)
    private val grid = Color.rgb(122, 152, 228)
    private val hairline = Color.rgb(209, 213, 219)
    private val lineHeight = 12.4f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun text(
        c: Canvas,
        value: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int = ink,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT,
    ) {
        paint.reset()
        paint.isAntiAlias = true
        paint.color = color
        paint.textSize = size
        paint.isFakeBoldText = bold
        paint.textAlign = align
        paint.typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        c.drawText(value, x, y, paint)
    }

    private fun measure(value: String, size: Float, bold: Boolean = false): Float {
        paint.reset()
        paint.isAntiAlias = true
        paint.textSize = size
        paint.isFakeBoldText = bold
        paint.typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        return paint.measureText(value)
    }

    private fun wrap(value: String, size: Float, maxWidth: Float, bold: Boolean = false): List<String> {
        if (value.isEmpty()) return listOf("")
        paint.reset()
        paint.isAntiAlias = true
        paint.textSize = size
        paint.isFakeBoldText = bold
        paint.typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        val result = mutableListOf<String>()
        var rest = value
        while (rest.isNotEmpty()) {
            var count = paint.breakText(rest, true, maxWidth, null).coerceAtLeast(1)
            if (count < rest.length) {
                val space = rest.lastIndexOf(' ', count)
                if (space > 0) count = space
            }
            result += rest.take(count).trimEnd()
            rest = rest.drop(count).trimStart()
        }
        return result.ifEmpty { listOf("") }
    }

    private data class ItemCell(
        val nameLines: List<String>,
        val qtyLines: List<String>,
        val price: String,
        val amount: String,
        val height: Float,
    )

    private val items: List<ItemCell> by lazy {
        bill.items.map { item ->
            val nameLines = wrap(item.name, 9.8f, colQty - left - 16f)
            val qtyText = (item.qty + " " + item.unit).trim()
            val qtyLines = wrap(qtyText, 9.8f, colPrice - colQty - 10f)
            val lines = maxOf(nameLines.size, qtyLines.size)
            ItemCell(
                nameLines,
                qtyLines,
                rupiah(item.price),
                rupiah(item.amount()),
                maxOf(32f, lines * lineHeight + 11f),
            )
        }
    }

    private val paymentLines: List<String> by lazy {
        val source = profile.payment.takeIf { it.isNotBlank() } ?: return@lazy emptyList()
        source.lines().flatMap { line -> wrap(line, 9.3f, colQty - left - 16f) }
    }

    private val logoBitmap: Bitmap? by lazy {
        val path = profile.logoPath.takeIf { it.isNotBlank() } ?: return@lazy null
        runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 400 || bounds.outHeight / sample > 400) sample *= 2
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            }
            .getOrNull()
    }

    private val signBitmaps: List<Bitmap?> by lazy {
        bill.signs.map {
            runCatching {
                    val bytes = Base64.decode(it.image, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                .getOrNull()
        }
    }

    private val headerDividerY: Float by lazy {
        var y = 59f
        y += wrap(profile.name.ifBlank { "MyInvoice" }, 13f, 248f, bold = true).size * 15f
        fun advance(value: String) {
            if (value.isBlank()) return
            val count = value.lines().sumOf { wrap(it, 9.6f, 248f).size }
            y += count * 13.5f
        }
        advance(profile.address)
        advance(profile.phone)
        advance(profile.email)
        maxOf(149f, y + 2f)
    }

    private val infoBottom: Float by lazy {
        val divider = headerDividerY
        val first = divider + 26f
        val clientLines = wrap(bill.client, 10.8f, colQty - left - 14f, bold = true)
        var y = first + 16f + (clientLines.size - 1) * 13.5f
        if (bill.received.isNotBlank()) y += 13f
        maxOf(y, first + 16f)
    }

    private val firstTableTop: Float by lazy { maxOf(headerDividerY + 62f, infoBottom + 14f) }
    private val firstRowsTop: Float get() = firstTableTop + 34f

    private val signRows: Int
        get() = if (bill.signs.isEmpty()) 0 else (bill.signs.size + 1) / 2

    private val signBlockHeight: Float
        get() = if (signRows == 0) 0f else signRows * 94f

    private val footerHeight: Float
        get() {
            val discountH = if (bill.discount > 0) 13f else 0f
            val totalBarBottom = 18f + discountH + 27f
            val paymentNeed =
                if (paymentLines.isEmpty()) 0f
                else 18f + discountH + 18f + 14f + (paymentLines.size - 1) * 12.8f + 4f
            val signNeed = if (bill.signs.isEmpty()) 0f else totalBarBottom + 90f + signBlockHeight
            return maxOf(totalBarBottom + 8f, paymentNeed, signNeed)
        }

    private val contTableTop = 56f
    private val contRowsTop = 90f

    private val pages: List<List<ItemCell>> by lazy {
        val packed = mutableListOf<MutableList<ItemCell>>()
        var current = mutableListOf<ItemCell>()
        var y = firstRowsTop
        val limit = pageHeight - left
        items.forEach { cell ->
            val top = if (packed.isEmpty()) firstRowsTop else contRowsTop
            if (current.isEmpty()) y = top
            if (current.isNotEmpty() && y + cell.height > limit) {
                packed.add(current)
                current = mutableListOf()
                y = contRowsTop
            }
            current += cell
            y += cell.height
        }
        if (current.isNotEmpty() || packed.isEmpty()) packed.add(current)
        val last = packed.last()
        val lastTop = if (packed.size == 1) firstRowsTop else contRowsTop
        val lastBottom = lastTop + last.sumOf { it.height.toDouble() }.toFloat()
        if (lastBottom + footerHeight > limit) {
            if (last.size > 1) {
                val moved = last.removeAt(last.lastIndex)
                val newPage = mutableListOf(moved)
                val newBottom = contRowsTop + moved.height
                if (newBottom + footerHeight <= limit) packed.add(newPage)
                else {
                    last.add(moved)
                    packed.add(mutableListOf())
                }
            } else if (last.isNotEmpty()) {
                packed.add(mutableListOf())
            }
        }
        packed
    }

    val pageCount: Int
        get() = pages.size

    private fun drawLogo(c: Canvas, paintBg: Paint) {
        val rect = RectF(left, 46f, left + 72f, 118f)
        val bmp = logoBitmap
        if (bmp != null) {
            paintBg.reset()
            paintBg.isAntiAlias = true
            paintBg.color = Color.rgb(251, 243, 222)
            paintBg.style = Paint.Style.FILL
            c.drawRoundRect(rect, 4f, 4f, paintBg)
            val scale = minOf(rect.width() / bmp.width, rect.height() / bmp.height)
            val w = bmp.width * scale
            val h = bmp.height * scale
            val dst = RectF(rect.centerX() - w / 2, rect.centerY() - h / 2, rect.centerX() + w / 2, rect.centerY() + h / 2)
            c.drawBitmap(bmp, null, dst, null)
        } else {
            paintBg.reset()
            paintBg.isAntiAlias = true
            paintBg.color = Color.rgb(251, 243, 222)
            paintBg.style = Paint.Style.FILL
            c.drawRoundRect(rect, 8f, 8f, paintBg)
            val initials =
                profile.name
                    .ifBlank { "MI" }
                    .split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.take(1).uppercase() }
            text(c, initials.ifBlank { "MI" }, rect.centerX(), rect.centerY() + 7f, 22f, blue, bold = true, align = Paint.Align.CENTER)
        }
    }

    private fun drawFirstHeader(c: Canvas, p: Paint) {
        drawLogo(c, p)
        val infoX = 132f
        val maxWidth = 248f
        var y = 59f
        wrap(profile.name.ifBlank { "MyInvoice" }, 13f, maxWidth, bold = true).forEach {
            text(c, it, infoX, y, 13f, ink, bold = true)
            y += 15f
        }
        fun contact(value: String) {
            if (value.isBlank()) return
            value.lines().flatMap { wrap(it, 9.6f, maxWidth) }.forEach {
                text(c, it, infoX, y, 9.6f, ink)
                y += 13.5f
            }
        }
        contact(profile.address)
        contact(profile.phone)
        contact(profile.email)

        text(c, "FAKTUR", right, 92f, 34f, blue, bold = true, align = Paint.Align.RIGHT)

        p.reset()
        p.isAntiAlias = true
        p.color = hairline
        p.strokeWidth = 0.8f
        p.style = Paint.Style.STROKE
        val divider = headerDividerY
        c.drawLine(left, divider, right, divider, p)

        val first = divider + 26f
        text(c, "KEPADA", left, first, 11.2f, ink, bold = true)
        val clientLines = wrap(bill.client, 10.8f, colQty - left - 14f, bold = true)
        var clientY = first + 16f
        clientLines.forEach {
            text(c, it, left, clientY, 10.8f, ink, bold = true)
            clientY += 13.5f
        }
        if (bill.received.isNotBlank()) {
            text(c, "Tanggal terima: " + displayDate(bill.received), left, clientY + 2f, 8.8f, muted)
        }

        text(c, "NO. FAKTUR", colQty, first, 11.2f, ink, bold = true)
        text(c, id, right, first, 9.8f, ink, align = Paint.Align.RIGHT)
        text(c, "TANGGAL", colQty, first + 16f, 11.2f, ink, bold = true)
        text(c, displayDate(bill.order), right, first + 16f, 9.8f, ink, align = Paint.Align.RIGHT)
    }

    private fun drawContinuationHeader(c: Canvas, p: Paint) {
        text(c, profile.name.ifBlank { "MyInvoice" }, left, 34f, 9.5f, muted, bold = true)
        text(c, "FAKTUR  ·  $id", right, 34f, 8.8f, muted, align = Paint.Align.RIGHT)
        p.reset()
        p.isAntiAlias = true
        p.color = hairline
        p.strokeWidth = 0.7f
        p.style = Paint.Style.STROKE
        c.drawLine(left, 42f, right, 42f, p)
    }

    private fun drawTableHeader(c: Canvas, top: Float, p: Paint) {
        p.reset()
        p.isAntiAlias = true
        p.color = blue
        p.style = Paint.Style.FILL
        c.drawRect(left, top, right, top + 34f, p)
        val baseline = top + 21.5f
        text(c, "Deskripsi", left + 8f, baseline, 10.3f, Color.WHITE, bold = true)
        text(c, "Kuantitas", (colQty + colPrice) / 2f, baseline, 8.8f, Color.WHITE, bold = true, align = Paint.Align.CENTER)
        text(c, "Harga", colAmount - 8f, baseline, 10.3f, Color.WHITE, bold = true, align = Paint.Align.RIGHT)
        text(c, "Jumlah", right - 8f, baseline, 10.3f, Color.WHITE, bold = true, align = Paint.Align.RIGHT)
    }

    private fun drawItemRow(c: Canvas, top: Float, cell: ItemCell, p: Paint) {
        p.reset()
        p.isAntiAlias = true
        p.style = Paint.Style.FILL
        p.color = Color.WHITE
        c.drawRect(left, top, right, top + cell.height, p)

        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.7f
        p.color = grid
        c.drawRect(left, top, right, top + cell.height, p)
        c.drawLine(colQty, top, colQty, top + cell.height, p)
        c.drawLine(colPrice, top, colPrice, top + cell.height, p)
        c.drawLine(colAmount, top, colAmount, top + cell.height, p)

        val maxLines = maxOf(cell.nameLines.size, cell.qtyLines.size)
        val firstBaseline = top + (cell.height - maxLines * lineHeight) / 2f + 9.4f
        cell.nameLines.forEachIndexed { i, s ->
            text(c, s, left + 8f, firstBaseline + i * lineHeight, 9.8f, ink)
        }
        cell.qtyLines.forEachIndexed { i, s ->
            text(c, s, (colQty + colPrice) / 2f, firstBaseline + i * lineHeight, 9.8f, ink, align = Paint.Align.CENTER)
        }
        text(c, cell.price, colAmount - 8f, firstBaseline, 9.6f, ink, align = Paint.Align.RIGHT)
        text(c, cell.amount, right - 8f, firstBaseline, 9.8f, ink, align = Paint.Align.RIGHT)
    }

    private fun drawFooter(c: Canvas, footerTop: Float, p: Paint) {
        val subtotal = bill.items.fold(0L) { acc, item -> Math.addExact(acc, item.amount()) }
        var baseline = footerTop + 11f
        text(c, "Subtotal", colQty, baseline, 10.5f, ink, bold = true)
        text(c, rupiah(subtotal), right, baseline, 10.5f, ink, bold = true, align = Paint.Align.RIGHT)
        if (bill.discount > 0) {
            baseline += 13f
            text(c, "Diskon", colQty, baseline, 9.8f, muted)
            text(c, "-" + rupiah(bill.discount), right, baseline, 9.8f, muted, align = Paint.Align.RIGHT)
        }

        val barTop = baseline + 8f
        p.reset()
        p.isAntiAlias = true
        p.style = Paint.Style.FILL
        p.color = blue
        c.drawRect(colQty, barTop, right, barTop + 27f, p)
        val barBaseline = barTop + 18.5f
        text(c, "TOTAL", colQty + 8f, barBaseline, 11.5f, Color.WHITE, bold = true)
        text(c, rupiah(bill.total()), right - 8f, barBaseline, 11.5f, Color.WHITE, bold = true, align = Paint.Align.RIGHT)

        if (paymentLines.isNotEmpty()) {
            var y = barTop + 16f
            text(c, "Cara Pembayaran", left, y, 11f, ink, bold = true)
            y += 14f
            paymentLines.forEach {
                text(c, it, left, y, 9.3f, ink)
                y += 12.8f
            }
        }

        if (bill.signs.isNotEmpty()) {
            val signTop = barTop + 27f + 90f
            val single = bill.signs.size == 1
            val cellWidth = if (single) right - colQty else (right - colQty) / 2f
            bill.signs.forEachIndexed { i, sign ->
                val col = if (single) 0 else i % 2
                val row = if (single) 0 else i / 2
                val cellLeft = colQty + col * cellWidth
                val top = signTop + row * 94f
                val bmp = signBitmaps.getOrNull(i)
                val maxW = cellWidth - 22f
                val maxH = 66f
                if (bmp != null) {
                    val scale = minOf(maxW / bmp.width, maxH / bmp.height)
                    val w = bmp.width * scale
                    val h = bmp.height * scale
                    val dst =
                        RectF(
                            cellLeft + (cellWidth - w) / 2f,
                            top + maxH - h,
                            cellLeft + (cellWidth + w) / 2f,
                            top + maxH,
                        )
                    c.drawBitmap(bmp, null, dst, null)
                }
                text(c, sign.role + " · " + sign.name, cellLeft + cellWidth / 2f, top + maxH + 12f, 8.2f, muted, align = Paint.Align.CENTER)
                text(c, displayDateTime(sign.time), cellLeft + cellWidth / 2f, top + maxH + 22f, 7.3f, muted, align = Paint.Align.CENTER)
            }
        }
    }

    fun draw(c: Canvas, pageIndex: Int) {
        c.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rows = pages[pageIndex]
        val tableTop: Float
        if (pageIndex == 0) {
            drawFirstHeader(c, p)
            tableTop = firstTableTop
        } else {
            drawContinuationHeader(c, p)
            tableTop = contTableTop
        }
        drawTableHeader(c, tableTop, p)
        var y = tableTop + 34f
        rows.forEach { cell ->
            drawItemRow(c, y, cell, p)
            y += cell.height
        }
        if (pageIndex == pages.lastIndex) {
            drawFooter(c, y + 12f, p)
        }
        if (pages.size > 1) {
            text(c, "Halaman ${pageIndex + 1} dari ${pages.size}", pageWidth / 2f, 822f, 7.5f, muted, align = Paint.Align.CENTER)
        }
    }

    fun drawAll(c: Canvas, scale: Float) {
        pages.indices.forEach { i ->
            c.save()
            c.translate(0f, i * pageHeight * scale)
            c.scale(scale, scale)
            draw(c, i)
            c.restore()
        }
    }

    fun writePdf(output: java.io.OutputStream, include: (Int) -> Boolean) {
        val doc = PdfDocument()
        try {
            pages.indices.forEach { i ->
                if (!include(i)) return@forEach
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth.toInt(), pageHeight.toInt(), i + 1).create())
                draw(page.canvas, i)
                doc.finishPage(page)
            }
            doc.writeTo(output)
        } finally {
            doc.close()
        }
    }
}

class PrintFile(private val id: String, private val document: InvoiceDocument) :
    PrintDocumentAdapter() {
    override fun onLayout(
        old: PrintAttributes?,
        new: PrintAttributes?,
        cancel: CancellationSignal,
        cb: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancel.isCanceled) cb.onLayoutCancelled()
        else
            cb.onLayoutFinished(
                PrintDocumentInfo.Builder(id + ".pdf")
                    .setPageCount(document.pageCount)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build(),
                false,
            )
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        fd: ParcelFileDescriptor,
        cancel: CancellationSignal,
        cb: WriteResultCallback,
    ) {
        Thread {
                try {
                    FileOutputStream(fd.fileDescriptor).use { output ->
                        document.writePdf(output) { index ->
                            !cancel.isCanceled && pages.any { index in it.start..it.end }
                        }
                    }
                    if (cancel.isCanceled) cb.onWriteCancelled() else cb.onWriteFinished(pages)
                } catch (e: Exception) {
                    cb.onWriteFailed("Gagal mencetak invoice.")
                }
            }
            .start()
    }
}
