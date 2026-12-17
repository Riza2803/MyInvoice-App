package id.mangodoy.invoice

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

class SignaturePad(ctx: Context) : View(ctx) {
    val bitmap = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888)
    private val ink = Canvas(bitmap)
    private val pen =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
        }
    var marked = false
    private var x = 0f
    private var y = 0f
    private val drawBounds = android.graphics.Rect()

    init {
        contentDescription = "Kanvas tanda tangan. Gambar dengan jari atau stylus."
        setBackgroundColor(android.graphics.Color.WHITE)
    }

    override fun onDraw(c: Canvas) {
        drawBounds.set(0, 0, width, height)
        c.drawBitmap(bitmap, null, drawBounds, pen)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (width <= 0 || height <= 0) return false
        val nx = e.x * 800 / width
        val ny = e.y * 400 / height
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                ink.drawPoint(nx, ny, pen)
                marked = true
            }
            MotionEvent.ACTION_MOVE,
            MotionEvent.ACTION_UP -> ink.drawLine(x, y, nx, ny, pen)
        }
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            parent.requestDisallowInterceptTouchEvent(false)
            performClick()
        }
        x = nx
        y = ny
        invalidate()
        return true
    }

    fun clear() {
        bitmap.eraseColor(0)
        marked = false
        invalidate()
    }

    fun bytes() =
        ByteArrayOutputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            it.toByteArray()
        }
}

@Composable
fun SignatureDialog(id: String, b: Bill, close: () -> Unit, save: (Sign) -> Unit) {
    val ctx = LocalContext.current
    val pad = remember { SignaturePad(ctx) }
    val roles = listOf("Penjual", "Penerima").filter { role -> b.signs.none { it.role == role } }
    var role by remember { mutableStateOf(roles.first()) }
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var template by remember { mutableStateOf(false) }
    var reuse by remember { mutableStateOf(false) }
    val pref = remember { ctx.getSharedPreferences("signature", Context.MODE_PRIVATE) }
    val auth =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result
            ->
            if (result.resultCode != Activity.RESULT_OK) error = "Verifikasi dibatalkan."
            else
                try {
                    require(name.isNotBlank() && (pad.marked || (role == "Penjual" && reuse)))
                    val data =
                        if (role == "Penjual" && reuse)
                            Vault.decrypt(
                                Base64.decode(pref.getString("seller", ""), Base64.DEFAULT)
                            )
                        else pad.bytes()
                    if (template && role == "Penjual" && !reuse)
                        pref
                            .edit()
                            .putString(
                                "seller",
                                Base64.encodeToString(Vault.encrypt(data), Base64.NO_WRAP),
                            )
                            .apply()
                    val stamp = System.currentTimeMillis()
                    val digest = MessageDigest.getInstance("SHA-256")
                    digest.update(
                        org.json
                            .JSONArray(
                                listOf(
                                    id,
                                    b.client,
                                    b.order,
                                    b.json().getJSONArray("items"),
                                    b.discount,
                                    role,
                                    name.trim(),
                                    stamp,
                                )
                            )
                            .toString()
                            .toByteArray()
                    )
                    save(
                        Sign(
                            role,
                            name.trim(),
                            Base64.encodeToString(data, Base64.NO_WRAP),
                            stamp,
                            digest.digest(data).joinToString("") { "%02x".format(it) },
                        )
                    )
                } catch (e: Exception) {
                    error = "Gagal membaca tanda tangan. Gambar ulang dan coba lagi."
                }
        }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Tanda tangan") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row {
                    roles.forEach {
                        FilterChip(
                            selected = it == role,
                            onClick = {
                                role = it
                                reuse = false
                            },
                            label = { Text(it) },
                        )
                    }
                }
                Field("Nama penanda tangan", name, { name = it })
                if (role == "Penjual" && pref.contains("seller"))
                    FilterChip(
                        selected = reuse,
                        onClick = { reuse = !reuse },
                        label = { Text("Gunakan tanda tangan tersimpan") },
                    )
                if (!reuse) {
                    AndroidView(
                        factory = { pad },
                        modifier = Modifier.fillMaxWidth().aspectRatio(2f),
                    )
                    TextButton(onClick = { pad.clear() }) { Text("Hapus goresan") }
                    if (role == "Penjual")
                        FilterChip(
                            selected = template,
                            onClick = { template = !template },
                            label = { Text("Simpan sebagai templat") },
                        )
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("Batal") } },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank() || (!pad.marked && !reuse))
                        error = "Isi nama dan bubuhkan tanda tangan."
                    else {
                        val intent =
                            ctx.getSystemService(KeyguardManager::class.java)
                                .createConfirmDeviceCredentialIntent("Sahkan invoice", id)
                        if (intent == null)
                            error = "Aktifkan kunci layar perangkat untuk mengesahkan invoice."
                        else auth.launch(intent)
                    }
                }
            ) {
                Text("Sahkan")
            }
        },
    )
}
