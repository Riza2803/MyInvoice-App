package id.mangodoy.invoice

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.coroutines.*

@Entity
data class Product(
    @PrimaryKey val name: String,
    val unit: String,
    val price: Long,
    @ColumnInfo(defaultValue = "1") val hasPrice: Boolean = true,
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
)

@Composable
fun Catalog(ledger: Ledger, products: List<Product>, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val activeProducts = products.filter { it.isActive }
    var name by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("pcs") }
    var price by rememberSaveable { mutableStateOf("") }
    var editingName by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Product?>(null) }

    fun clearForm() {
        name = ""
        unit = "pcs"
        price = ""
        editingName = null
        error = ""
    }

    fun submitProduct() {
        val amount = price.toLongOrNull()
        if (
            name.isBlank() ||
                unit.isBlank() ||
                (price.isNotBlank() && (amount == null || amount < 0))
        ) {
            error = "Isi nama dan satuan. Harga harus berupa Rupiah."
        } else {
            val previousName = editingName
            val product =
                Product(
                    name.trim(),
                    unit.trim(),
                    amount ?: 0,
                    hasPrice = amount != null,
                )
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        ledger.saveProduct(previousName, product)
                    }
                    clearForm()
                } catch (e: IllegalArgumentException) {
                    error = e.message ?: "Nama barang tidak dapat digunakan."
                } catch (e: Exception) {
                    error = "Gagal menyimpan harga barang."
                } finally {
                    busy = false
                }
            }
        }
    }

    val mistColor = Mist
    val hasBlur = Build.VERSION.SDK_INT >= 31
    val backdrop = rememberGraphicsLayer()
    var listOrigin by remember { mutableStateOf(Offset.Zero) }

    Box(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            state = listState,
            modifier =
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
                    ),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Katalog barang",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Atur nama dan harga untuk pilihan di invoice berikutnya.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().animateContentSize(),
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AnimatedContent(
                            targetState = editingName != null,
                            transitionSpec = {
                                fadeIn(tween(160)) togetherWith fadeOut(tween(100))
                            },
                            label = "catalog-form-title",
                        ) { editing ->
                            Text(
                                if (editing) "Edit barang" else "Tambah barang",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Field("Nama barang", name, { name = it })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { Field("Satuan", unit, { unit = it }) }
                            Box(Modifier.weight(1.4f)) {
                                Field("Harga satuan (Rp)", price, { price = it }, true)
                            }
                        }
                        if (error.isNotEmpty())
                            Text(error, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            item {
                Text(
                    "Barang tersimpan · ${activeProducts.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (activeProducts.isEmpty()) {
                item {
                    Text(
                        "Belum ada barang. Tambahkan nama dan satuan di atas. Harga bisa diisi nanti.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(activeProducts, key = { it.name }) { p ->
                Surface(
                    modifier = Modifier.fillMaxWidth().animateItem(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            p.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            (if (p.hasPrice) rupiah(p.price) else "Harga belum diatur") +
                                " / " +
                                p.unit,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    name = p.name
                                    unit = p.unit
                                    price = if (p.hasPrice) p.price.toString() else ""
                                    editingName = p.name
                                    error = ""
                                    scope.launch { listState.animateScrollToItem(1) }
                                },
                            ) {
                                Text("Edit")
                            }
                            TextButton(
                                enabled = !busy,
                                onClick = { pendingDelete = p },
                            ) {
                                Text("Hapus", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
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
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Daftar invoice")
            }
            if (editingName != null) {
                TextButton(onClick = ::clearForm, enabled = !busy) { Text("Batal") }
            }
            Button(
                enabled = !busy,
                onClick = ::submitProduct,
                shape = CircleShape,
            ) {
                Text(if (editingName == null) "Tambah barang" else "Simpan perubahan")
            }
        }
    }
    pendingDelete?.let { product ->
        AlertDialog(
            onDismissRequest = { if (!busy) pendingDelete = null },
            title = { Text("Hapus ${product.name}?") },
            text = {
                Text(
                    "Barang dihapus dari katalog. Invoice yang sudah tersimpan tidak berubah."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    ledger.removeProduct(product.name)
                                }
                                if (editingName == product.name) clearForm()
                                pendingDelete = null
                                error = ""
                            } catch (e: Exception) {
                                error = "Gagal menghapus barang."
                                pendingDelete = null
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }, enabled = !busy) {
                    Text("Batal")
                }
            },
        )
    }
}
