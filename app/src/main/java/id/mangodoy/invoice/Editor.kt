package id.mangodoy.invoice

import android.app.DatePickerDialog
import android.content.Context
import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.*
import org.json.JSONArray

fun pickDate(ctx: Context, initial: String, choose: (String) -> Unit) {
    val date = initial.takeIf { it.isNotBlank() }?.let(LocalDate::parse) ?: LocalDate.now()
    DatePickerDialog(
            ctx,
            { _, y, m, d -> choose(LocalDate.of(y, m + 1, d).toString()) },
            date.year,
            date.monthValue - 1,
            date.dayOfMonth,
        )
        .show()
}

@Composable
fun Field(label: String, value: String, change: (String) -> Unit, number: Boolean = false) {
    OutlinedTextField(
        value,
        change,
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            ),
        keyboardOptions =
            KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
    )
}

@Composable
fun Editor(
    ledger: Ledger,
    old: Bill?,
    previous: List<Bill>,
    products: List<Product>,
    busy: Boolean,
    back: () -> Unit,
    save: (Bill) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val availableProducts = products.filter { it.isActive }
    val retiredNames = products.filterNot { it.isActive }.mapTo(mutableSetOf()) { it.name }
    val suggestedNames =
        (
            availableProducts.map { it.name } +
                previous.flatMap { it.items }.map { it.name }.filterNot { it in retiredNames }
        )
            .distinct()
    var client by rememberSaveable { mutableStateOf(old?.client.orEmpty()) }
    var order by rememberSaveable { mutableStateOf(old?.order ?: LocalDate.now().toString()) }
    var received by rememberSaveable { mutableStateOf(old?.received.orEmpty()) }
    var discount by rememberSaveable { mutableStateOf((old?.discount ?: 0).toString()) }
    var encoded by rememberSaveable {
        mutableStateOf(
            JSONArray()
                .apply {
                    old?.items?.forEach {
                        put(JSONArray(listOf(it.name, it.qty, it.unit, it.price)))
                    }
                    if (length() == 0) put(JSONArray(listOf("", "1", "pcs", "")))
                }
                .toString()
        )
    }
    val rows = JSONArray(encoded)
    fun items() =
        List(rows.length()) { i ->
            rows.getJSONArray(i).run {
                Item(getString(0).trim(), getString(1), getString(2).trim(), getString(3).toLong())
            }
        }
    var error by rememberSaveable { mutableStateOf("") }
        var editingSuggestion by rememberSaveable { mutableStateOf<String?>(null) }
        var suggestionName by rememberSaveable { mutableStateOf("") }
        var suggestionError by rememberSaveable { mutableStateOf("") }
        var savingSuggestion by remember { mutableStateOf(false) }
    val total =
        runCatching {
                Bill(client, order, received, items(), discount.ifBlank { "0" }.toLong()).total()
            }
            .getOrNull()
    fun submit(draft: Boolean) {
        if (client.isBlank()) {
            error = "Isi nama pelanggan."
            return
        }
        if (received.isNotEmpty() && received < order) {
            error = "Tanggal terima tidak boleh lebih awal dari tanggal pesan."
            return
        }
        if (total == null) {
            error = "Periksa nama barang, jumlah, satuan, harga, dan diskon."
            return
        }
        save(
            Bill(client.trim(), order, received, items(), discount.ifBlank { "0" }.toLong(), draft)
        )
    }
    fun saveSuggestionName() {
        val originalName = editingSuggestion ?: return
        val newName = suggestionName.trim()
        if (newName.isBlank()) {
            suggestionError = "Nama barang tidak boleh kosong."
            return
        }
        val currentProduct = availableProducts.firstOrNull { it.name == originalName }
        val previousItem =
            previous.asSequence().flatMap { it.items.asSequence() }
                .firstOrNull { it.name == originalName }
        val renamed =
            Product(
                newName,
                currentProduct?.unit ?: previousItem?.unit ?: "pcs",
                currentProduct?.price ?: previousItem?.price ?: 0,
                hasPrice = currentProduct?.hasPrice ?: (previousItem != null),
            )
        savingSuggestion = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { ledger.saveProduct(originalName, renamed) }
                editingSuggestion = null
                suggestionError = ""
            } catch (e: IllegalArgumentException) {
                suggestionError = e.message ?: "Nama barang tidak dapat digunakan."
            } catch (e: Exception) {
                suggestionError = "Gagal mengubah nama barang."
            } finally {
                savingSuggestion = false
            }
        }
    }
    val scrollState = rememberScrollState()
    val mistColor = Mist
    val hasBlur = Build.VERSION.SDK_INT >= 31
    val backdrop = rememberGraphicsLayer()
    var listOrigin by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier.fillMaxSize()
                .then(
                    if (hasBlur) {
                        Modifier.onGloballyPositioned { listOrigin = it.positionInRoot() }
                            .drawWithContent {
                                backdrop.record {
                                    drawRect(mistColor)
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(backdrop)
                            }
                    } else Modifier
                )
                .verticalScroll(scrollState)
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (old == null) "Buat invoice" else "Edit invoice",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Surface(
                modifier = Modifier.fillMaxWidth().animateContentSize(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field("Nama pelanggan", client, { client = it })
                    val matches =
                        previous
                            .map { it.client }
                            .distinct()
                            .filter { it != client && it.contains(client, true) }
                            .take(5)
                    if (matches.isNotEmpty())
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            matches.forEach {
                                FilterChip(
                                    selected = false,
                                    onClick = { client = it },
                                    label = { Text(it) },
                                    shape = CircleShape,
                                )
                            }
                        }
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { pickDate(ctx, order) { order = it } },
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Outlined.CalendarToday, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pesan · " + displayDate(order))
                        }
                        FilledTonalButton(
                            onClick = { pickDate(ctx, received.ifBlank { order }) { received = it } },
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Outlined.CalendarToday, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Terima · " +
                                    received.takeIf { it.isNotBlank() }?.let(::displayDate).orEmpty()
                                        .ifBlank { "Belum" }
                            )
                        }
                    }
                    if (received.isNotEmpty())
                        TextButton(onClick = { received = "" }) { Text("Kosongkan tanggal terima") }
                }
            }
            repeat(rows.length()) { i ->
                val row = rows.getJSONArray(i)
                fun set(k: Int, v: String) {
                    row.put(k, v)
                    encoded = rows.toString()
                }
                Surface(
                    modifier = Modifier.fillMaxWidth().animateContentSize(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Barang " + (i + 1), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            if (rows.length() > 1)
                                TextButton(
                                    onClick = {
                                        rows.remove(i)
                                        encoded = rows.toString()
                                    }
                                ) {
                                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                                }
                        }
                        Field("Nama barang", row.getString(0), { set(0, it) })
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            suggestedNames.forEach { product ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 4.dp, end = 2.dp),
                                    ) {
                                        TextButton(
                                            onClick = {
                                                set(0, product)
                                                val preset =
                                                    availableProducts.find { it.name == product }
                                                if (preset != null) {
                                                    set(2, preset.unit)
                                                    set(
                                                        3,
                                                        if (preset.hasPrice) preset.price.toString()
                                                        else "",
                                                    )
                                                } else
                                                    previous
                                                        .firstNotNullOfOrNull { b ->
                                                            b.items.find { it.name == product }
                                                        }
                                                        ?.let {
                                                            set(2, it.unit)
                                                            set(3, it.price.toString())
                                                        }
                                            }
                                        ) {
                                            Text(product)
                                        }
                                        IconButton(
                                            enabled = !savingSuggestion,
                                            onClick = {
                                                editingSuggestion = product
                                                suggestionName = product
                                                suggestionError = ""
                                            },
                                        ) {
                                            Icon(
                                                Icons.Outlined.Edit,
                                                contentDescription = "Edit nama $product di katalog",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) {
                                Field("Jumlah", row.getString(1), { set(1, it) }, true)
                            }
                            Box(Modifier.weight(1f)) {
                                Field("Satuan", row.getString(2), { set(2, it) })
                            }
                        }
                        Field("Harga satuan (Rp)", row.getString(3), { set(3, it) }, true)
                    }
                }
            }
            FilledTonalButton(
                onClick = {
                    rows.put(JSONArray(listOf("", "1", "pcs", "")))
                    encoded = rows.toString()
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tambah barang")
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Box(Modifier.padding(16.dp)) {
                    Field("Diskon (Rp)", discount, { discount = it }, true)
                }
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        }
        LiquidGlassPill(
            backdrop = backdrop,
            listOrigin = listOrigin,
            modifier =
                Modifier.align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        ) {
            IconButton(onClick = back) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali")
            }
            Column(Modifier.padding(end = 10.dp)) {
                Text("Total", style = MaterialTheme.typography.labelSmall, color = Muted)
                Text(
                    total?.let(::rupiah) ?: "-",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            TextButton(onClick = { submit(true) }, enabled = !busy) { Text("Draf") }
            Button(
                onClick = { submit(false) },
                enabled = !busy,
                shape = CircleShape,
            ) {
                Text("Simpan")
            }
        }
    }
    editingSuggestion?.let { originalName ->
        AlertDialog(
            onDismissRequest = { if (!savingSuggestion) editingSuggestion = null },
            title = { Text("Edit nama barang") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Nama ini diperbarui di katalog dan saran invoice berikutnya. " +
                            "Invoice lama tidak berubah."
                    )
                    Field("Nama barang", suggestionName, { suggestionName = it })
                    if (suggestionError.isNotBlank())
                        Text(suggestionError, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = ::saveSuggestionName, enabled = !savingSuggestion) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingSuggestion = null
                        suggestionError = ""
                    },
                    enabled = !savingSuggestion,
                ) {
                    Text("Batal")
                }
            },
        )
    }
}
