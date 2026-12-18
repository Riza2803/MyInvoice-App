package id.mangodoy.invoice

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun DocumentPreview(id: String, b: Bill, paper: String, format: String) {
    val ctx = LocalContext.current
    var bitmap by remember(id, b, paper, format) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(id, b, paper, format) { mutableStateOf(false) }
    LaunchedEffect(id, b, paper, format) {
        try {
            bitmap =
                withContext(Dispatchers.IO) {
                    val png = format == "PNG"
                    val file =
                        InvoiceDocument(
                                id,
                                b,
                                if (png) "A4" else paper,
                                getBusinessProfile(ctx),
                            )
                            .export(ctx, png)
                    try {
                        if (png)
                            BitmapFactory.decodeFile(
                                file.path,
                                BitmapFactory.Options().apply { inSampleSize = 4 },
                            )
                        else
                            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                                .use { fd ->
                                    val pdf = PdfRenderer(fd)
                                    try {
                                        val page = pdf.openPage(0)
                                        try {
                                            Bitmap.createBitmap(
                                                    400,
                                                    (400L * page.height / page.width)
                                                        .toInt()
                                                        .coerceAtLeast(1),
                                                    Bitmap.Config.ARGB_8888,
                                                )
                                                .also {
                                                    page.render(
                                                        it,
                                                        null,
                                                        null,
                                                        PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                                                    )
                                                }
                                        } finally {
                                            page.close()
                                        }
                                    } finally {
                                        pdf.close()
                                    }
                                }
                    } finally {
                        file.delete()
                    }
                }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }
    val img = bitmap
    if (img != null)
        Image(
            img.asImageBitmap(),
            "Pratinjau invoice " + id,
            Modifier.fillMaxWidth().height(156.dp),
        )
    else Text(if (failed) "Pratinjau gagal dimuat." else "Memuat pratinjau…")
}
