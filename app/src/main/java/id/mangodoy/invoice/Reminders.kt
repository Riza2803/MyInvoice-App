package id.mangodoy.invoice

import android.app.*
import android.content.*
import android.net.Uri
import android.os.Build
import androidx.work.*
import java.time.*
import java.util.concurrent.TimeUnit

object Alarms {
    fun intent(c: Context, id: String, action: String) =
        Intent(c, ReminderReceiver::class.java)
            .setAction(action)
            .setData(Uri.Builder().scheme("invoice").authority("local").appendPath(id).build())

    fun token(c: Context, id: String, action: String) =
        PendingIntent.getBroadcast(
            c,
            0,
            intent(c, id, action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun sync(c: Context, id: String, b: Bill) {
        val service = c.getSystemService(AlarmManager::class.java)
        val pi = token(c, id, "remind")
        service.cancel(pi)
        val work = WorkManager.getInstance(c)
        val key = "reminder-" + id
        work.cancelUniqueWork(key)
        if (b.sent || b.reminder <= 0) {
            c.getSystemService(NotificationManager::class.java).cancel(id, 1)
            return
        }
        val at = maxOf(System.currentTimeMillis() + 1000, b.reminder)
        if (Build.VERSION.SDK_INT < 31 || service.canScheduleExactAlarms()) {
            try {
                service.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                return
            } catch (_: SecurityException) {}
        }
        val request =
            OneTimeWorkRequestBuilder<ReminderWork>()
                .setInputData(workDataOf("id" to id))
                .setInitialDelay(at - System.currentTimeMillis(), TimeUnit.MILLISECONDS)
                .build()
        work.enqueueUniqueWork(key, ExistingWorkPolicy.REPLACE, request)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
                try {
                    val ledger = (context.applicationContext as InvoiceApp).ledger
                    val id = intent.data?.lastPathSegment
                    if (id == null) {
                        ledger.all().forEach {
                            Alarms.sync(context, it.number, Vault.open(it.encrypted))
                        }
                        return@Thread
                    }
                    if (intent.action == "sent") {
                        val b =
                            ledger.change(id) { it.copy(sent = true, draft = false, reminder = 0) }
                        Alarms.sync(context, id, b)
                        return@Thread
                    }
                    notifyInvoice(context, id, false)
                } finally {
                    pending.finish()
                }
            }
            .start()
    }
}

private fun notifyInvoice(context: Context, id: String, daily: Boolean) {
    val ledger = (context.applicationContext as InvoiceApp).ledger
    val b = ledger.get(id)?.let { Vault.open(it.encrypted) } ?: return
    if (b.sent || (!daily && (b.reminder == 0L || b.reminder > System.currentTimeMillis() + 1000)))
        return
    val nm = context.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(
        NotificationChannel("invoice", "Pengingat invoice", NotificationManager.IMPORTANCE_DEFAULT)
    )
    val open =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .setData(Alarms.intent(context, id, "open").data),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    val notice =
        Notification.Builder(context, "invoice")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(b.kind + " · " + id)
            .setContentText(b.client + " · " + rupiah(b.total()))
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(android.R.drawable.ic_menu_view, "Buka invoice", open)
            .addAction(
                android.R.drawable.checkbox_on_background,
                "Tandai terkirim",
                Alarms.token(context, id, "sent"),
            )
            .build()
    if (
        Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
    )
        return
    if (nm.areNotificationsEnabled()) {
        nm.notify(id, 1, notice)
        if (!daily)
            ledger.change(id) { if (it.reminder == b.reminder) it.copy(reminder = 0) else it }
    }
}

class ReminderWork(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        return try {
            val id = inputData.getString("id")
            if (id != null) notifyInvoice(applicationContext, id, false)
            else {
                val ledger = (applicationContext as InvoiceApp).ledger
                ledger.all().forEach { row ->
                    if (!Vault.open(row.encrypted).sent)
                        notifyInvoice(applicationContext, row.number, true)
                }
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

fun dailyReminder(ctx: Context, enabled: Boolean, hour: Int, minute: Int) {
    val wm = WorkManager.getInstance(ctx)
    if (enabled) {
        val zone = ZoneId.of("Asia/Jakarta")
        val now = ZonedDateTime.now(zone)
        var next = now.toLocalDate().atTime(hour, minute).atZone(zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val request =
            PeriodicWorkRequestBuilder<ReminderWork>(1, TimeUnit.DAYS)
                .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
                .build()
        wm.enqueueUniquePeriodicWork(
            "daily-invoices",
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request,
        )
    } else wm.cancelUniqueWork("daily-invoices")
    ctx.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        .edit()
        .putBoolean("daily", enabled)
        .putInt("hour", hour)
        .putInt("minute", minute)
        .apply()
}

@androidx.compose.runtime.Composable
fun DailyControl() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = ctx.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    val enabled =
        androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf(prefs.getBoolean("daily", false))
        }
    val hour =
        androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableIntStateOf(prefs.getInt("hour", 17))
        }
    val minute =
        androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableIntStateOf(prefs.getInt("minute", 0))
        }
    val permissionDenied = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
    }
    val request =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (!granted) permissionDenied.value = true
        }
    androidx.compose.foundation.layout.Column {
        androidx.compose.material3.OutlinedButton(
            onClick = {
                TimePickerDialog(
                        ctx,
                        { _, h, m ->
                            hour.intValue = h
                            minute.intValue = m
                            dailyReminder(ctx, true, h, m)
                            enabled.value = true
                            if (Build.VERSION.SDK_INT >= 33)
                                request.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        },
                        hour.intValue,
                        minute.intValue,
                        true,
                    )
                    .show()
            }
        ) {
            androidx.compose.material3.Text(
                if (enabled.value)
                    "Pengingat harian · %02d.%02d WIB".format(hour.intValue, minute.intValue)
                else "Aktifkan pengingat harian"
            )
        }
        if (enabled.value)
            androidx.compose.material3.TextButton(
                onClick = {
                    dailyReminder(ctx, false, hour.intValue, minute.intValue)
                    enabled.value = false
                }
            ) {
                androidx.compose.material3.Text("Matikan pengingat harian")
            }
        if (permissionDenied.value)
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { permissionDenied.value = false },
                text = {
                    androidx.compose.material3.Text(
                        "Izin notifikasi belum diberikan. Aktifkan di Pengaturan aplikasi agar pengingat harian muncul."
                    )
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        onClick = { permissionDenied.value = false }
                    ) {
                        androidx.compose.material3.Text("Tutup")
                    }
                },
            )
    }
}
