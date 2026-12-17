package id.mangodoy.invoice

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun WithAppLock(content: @Composable (@Composable () -> Unit) -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("access", Context.MODE_PRIVATE) }
    var enabled by rememberSaveable { mutableStateOf(prefs.getBoolean("requireUnlock", false)) }
    var unlocked by rememberSaveable { mutableStateOf(!enabled) }
    var message by remember { mutableStateOf("") }
    var configuring by remember { mutableStateOf(false) }
    val verify =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result
            ->
            if (result.resultCode == Activity.RESULT_OK) {
                if (configuring) {
                    enabled = !enabled
                    prefs.edit().putBoolean("requireUnlock", enabled).apply()
                }
                unlocked = true
            }
            configuring = false
        }
    fun authenticate(configure: Boolean) {
        val intent =
            ctx.getSystemService(KeyguardManager::class.java)
                .createConfirmDeviceCredentialIntent("MyInvoice", "Verifikasi akses perangkat")
        if (intent == null) message = "Aktifkan PIN atau pola kunci layar di pengaturan Android."
        else {
            configuring = configure
            verify.launch(intent)
        }
    }
    if (unlocked)
        content {
            IconButton(onClick = { authenticate(true) }) {
                Icon(
                    Icons.Outlined.Lock,
                    if (enabled) "Matikan kunci saat membuka aplikasi"
                    else "Aktifkan kunci saat membuka aplikasi",
                )
            }
        }
    else
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BrandLogoMark(Modifier.size(80.dp))
                Text(
                    "MyInvoice",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Button(onClick = { authenticate(false) }) { Text("Buka MyInvoice") }
            }
        }
    if (message.isNotEmpty())
        AlertDialog(
            onDismissRequest = { message = "" },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { message = "" }) { Text("Tutup") } },
        )
}
