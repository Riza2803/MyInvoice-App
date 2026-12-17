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
    businessName: String = "MyInvoice",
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
        line(businessName.ifBlank { "MyInvoice" }, true)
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
        lines.chunked(((842 - 2 * margin - signatureHeight) / step).toInt() - 1)
    }
    val pageCount
        get() = pages.size

    fun writePdf(output: java.io.OutputStream, include: (Int) -> Boolean = { true }) {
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
