package id.mangodoy.invoice

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.print.PrintManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.time.*
import kotlinx.coroutines.*

@Composable
fun Detail(
    id: String,
    b: Bill,
    ledger: Ledger,
    back: () -> Unit,
    edit: () -> Unit,
    error: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var sheet by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var paper by rememberSaveable { mutableStateOf("A4") }
    var format by rememberSaveable { mutableStateOf("PDF") }
    var kind by rememberSaveable { mutableStateOf(b.kind) }
    var path by rememberSaveable { mutableStateOf("") }
    fun change(transform: (Bill) -> Bill) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val next = ledger.change(id, transform)
                    if (next.reminder != b.reminder || next.sent != b.sent)
                        Alarms.sync(ctx, id, next)
                }
            } catch (e: Exception) {
                error("Perubahan gagal disimpan. Coba lagi.")
            }
        }
    }
    fun record(action: String) {
        change { it.copy(history = it.history + (System.currentTimeMillis() to action)) }
    }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted)
                error("Notifikasi belum diizinkan. Jadwal tetap terlihat di tab Pengingat.")
        }
    val saveFile =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result
            ->
            val uri = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && uri != null)
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            requireNotNull(ctx.contentResolver.openOutputStream(uri)).use { out ->
                                File(path).inputStream().use { it.copyTo(out) }
                            }
                        }
                        record("Berkas disimpan")
                    } catch (e: Exception) {
                        error("Berkas gagal disimpan.")
                    }
                }
        }
    fun output(action: String) {
        busy = true
        scope.launch {
            try {
                val png = format == "PNG" && action != "Cetak"
                if (action == "Cetak") {
                    val doc =
                        withContext(Dispatchers.IO) {
                            InvoiceDocument(id, b, paper, getBusinessProfile(ctx))
                        }
                    val attrs =
                        android.print.PrintAttributes.Builder()
                            .setMediaSize(
                                if (paper == "A4") android.print.PrintAttributes.MediaSize.ISO_A4
                                else
                                    android.print.PrintAttributes.MediaSize(
                                        "roll",
                                        paper,
                                        if (paper == "58 mm") 2283 else 3150,
                                        11693,
                                    )
                            )
                            .build()
                    (ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager).print(
                        id,
                        PrintFile(id, doc),
                        attrs,
                    )
                    record("Dialog cetak dibuka")
                    return@launch
                }
                val file =
                    withContext(Dispatchers.IO) {
                        InvoiceDocument(
                                id,
                                b,
                                if (png) "A4" else paper,
                                getBusinessProfile(ctx),
                            )
                            .export(ctx, png)
                    }
                val type = if (png) "image/png" else "application/pdf"
                when (action) {
                    "Simpan" -> {
                        path = file.absolutePath
                        saveFile.launch(
                            Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE)
                                .setType(type)
                                .putExtra(Intent.EXTRA_TITLE, id + if (png) ".png" else ".pdf")
                        )
                    }
                    else -> {
                        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
                        ctx.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND)
                                    .setType(type)
                                    .putExtra(Intent.EXTRA_STREAM, uri)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                "Bagikan invoice",
                            )
                        )
                        record("Menu berbagi dibuka")
                    }
                }
            } catch (e: Exception) {
                error("Gagal memproses berkas. Coba PDF atau periksa ruang penyimpanan.")
            } finally {
                busy = false
            }
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TextButton(onClick = back) { Text("Daftar invoice") }
        Text(
            b.client,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(id + "  ·  " + b.status, color = Blue)
        Text("Tanggal pesan · " + displayDate(b.order))
        Text(
            "Tanggal terima · " +
                b.received.takeIf { it.isNotBlank() }?.let(::displayDate).orEmpty().ifBlank {
                    "Belum diterima"
                }
        )
        OutlinedButton(
            onClick = {
                pickDate(ctx, b.received.ifBlank { b.order }) { date ->
                    if (date < b.order) error("Tanggal terima tidak boleh sebelum tanggal pesan.")
                    else change { it.copy(received = date) }
                }
            }
        ) {
            Text("Atur tanggal terima")
        }
        HorizontalDivider()
        b.items.forEach { item ->
            Text(item.name, fontWeight = FontWeight.Bold)
            Text(
                item.qty +
                    " " +
                    item.unit +
                    " × " +
                    rupiah(item.price) +
                    " = " +
                    rupiah(item.amount())
            )
        }
        if (b.discount > 0) Text("Diskon · " + rupiah(b.discount))
        Text("Total  " + rupiah(b.total()), style = MaterialTheme.typography.titleLarge)
        if (b.signs.isEmpty() && !b.sent) TextButton(onClick = edit) { Text("Edit invoice") }
        b.signs.forEach {
            Text(
                it.role +
                    " · " +
                    it.name +
                    " · " +
                    displayDateTime(it.time)
            )
        }
        if (b.signs.size < 2)
            OutlinedButton(onClick = { sheet = "sign" }) { Text("Tambah tanda tangan") }
        Button(onClick = { sheet = "export" }) { Text("Cetak atau ekspor") }
        if (b.history.isNotEmpty()) {
            var show by rememberSaveable { mutableStateOf(false) }
            TextButton(onClick = { show = !show }) {
                Text(if (show) "Tutup riwayat" else "Riwayat invoice")
            }
            if (show)
                b.history.asReversed().forEach { (time, event) ->
                    Text(displayDateTime(time) + " · " + event)
                }
        }
        if (!b.sent) {
            OutlinedButton(onClick = { sheet = "reminder" }) {
                Text(if (b.reminder > 0) "Ubah pengingat" else "Atur pengingat")
            }
            if (b.reminder > 0) {
                Text(b.kind + " · " + displayDateTime(b.reminder))
                TextButton(onClick = { change { it.copy(reminder = 0) } }) {
                    Text("Batalkan pengingat")
                }
            }
            TextButton(onClick = { change { it.copy(sent = true, draft = false, reminder = 0) } }) {
                Text("Tandai sudah dikirim")
            }
        }
        TextButton(onClick = { sheet = "delete" }, enabled = !busy) {
            Text("Hapus invoice", color = MaterialTheme.colorScheme.error)
        }
    }
    when (sheet) {
        "sign" ->
            SignatureDialog(id, b, { sheet = "" }) { s ->
                change { current ->
                    require(current.signs.none { it.role == s.role })
                    require(current.total() == b.total() && current.items == b.items)
                    current.copy(signs = current.signs + s, draft = false)
                }
                sheet = ""
            }
        "export" ->
            AlertDialog(
                onDismissRequest = { if (!busy) sheet = "" },
                title = { Text("Cetak atau ekspor") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        DocumentPreview(id, b, paper, format)
                        if (b.signs.isEmpty()) Text("Invoice ini belum ditandatangani.")
                        Row {
                            listOf("PDF", "PNG").forEach {
                                FilterChip(
                                    selected = it == format,
                                    onClick = { format = it },
                                    label = { Text(it) },
                                )
                            }
                        }
                        if (format == "PDF")
                            Row {
                                listOf("A4", "58 mm", "80 mm").forEach {
                                    FilterChip(
                                        selected = paper == it,
                                        onClick = { paper = it },
                                        label = { Text(it) },
                                    )
                                }
                            }
                        listOf("Simpan", "Bagikan")
                            .plus(if (format == "PDF") listOf("Cetak") else emptyList())
                            .forEach { action ->
                                OutlinedButton(
                                    onClick = { output(action) },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(action)
                                }
                            }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { sheet = "" }, enabled = !busy) { Text("Tutup") }
                },
            )
        "delete" ->
            AlertDialog(
                onDismissRequest = { if (!busy) sheet = "" },
                title = { Text("Hapus $id?") },
                text = { Text("Invoice dan tanda tangan di dalamnya akan dihapus permanen.") },
                dismissButton = {
                    TextButton(onClick = { sheet = "" }, enabled = !busy) { Text("Batal") }
                },
                confirmButton = {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        Alarms.sync(ctx, id, b.copy(reminder = 0, sent = true))
                                        ledger.deleteRecord(id)
                                    }
                                    sheet = ""
                                    back()
                                } catch (e: Exception) {
                                    error("Gagal menghapus invoice.")
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) {
                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                    }
                },
            )
        "reminder" ->
            AlertDialog(
                onDismissRequest = { sheet = "" },
                title = { Text("Atur pengingat") },
                text = {
                    Column {
                        listOf("Cetak", "Kirim", "Cetak dan kirim").forEach {
                            FilterChip(
                                selected = kind == it,
                                onClick = { kind = it },
                                label = { Text(it) },
                            )
                        }
                    }
                },
                dismissButton = { TextButton(onClick = { sheet = "" }) { Text("Batal") } },
                confirmButton = {
                    Button(
                        onClick = {
                            pickDate(ctx, "") { date ->
                                TimePickerDialog(
                                        ctx,
                                        { _, h, m ->
                                            val at =
                                                LocalDate.parse(date)
                                                    .atTime(h, m)
                                                    .atZone(ZoneId.systemDefault())
                                                    .toInstant()
                                                    .toEpochMilli()
                                            if (at <= System.currentTimeMillis())
                                                error("Pilih waktu di masa mendatang.")
                                            else {
                                                change { it.copy(reminder = at, kind = kind) }
                                                sheet = ""
                                                if (
                                                    Build.VERSION.SDK_INT >= 33 &&
                                                        ctx.checkSelfPermission(
                                                            Manifest.permission.POST_NOTIFICATIONS
                                                        ) != PackageManager.PERMISSION_GRANTED
                                                )
                                                    permission.launch(
                                                        Manifest.permission.POST_NOTIFICATIONS
                                                    )
                                            }
                                        },
                                        17,
                                        0,
                                        true,
                                    )
                                    .show()
                            }
                        }
                    ) {
                        Text("Pilih jadwal")
                    }
                },
            )
    }
}
