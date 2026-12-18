package id.mangodoy.invoice

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

val Blue: Color
    @Composable get() = MaterialTheme.colorScheme.primary
val Ink = Color(0xff18283a)
val Mist: Color
    @Composable get() = MaterialTheme.colorScheme.background
val Muted: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

fun displayDate(s: String) = LocalDate.parse(s).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))

fun displayDateTime(timestamp: Long): String {
    val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    return displayDate(date) + " " +
        java.text.DateFormat.getTimeInstance().format(java.util.Date(timestamp))
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val ledger = (application as InvoiceApp).ledger
        setContent {
            MaterialTheme(
                colorScheme =
                    if (isSystemInDarkTheme())
                        darkColorScheme(
                            primary = Color(0xffa5c8ff),
                            background = Color(0xff121923),
                            surface = Color(0xff1e2835),
                            onSurface = Color(0xfff1f5fb),
                            onSurfaceVariant = Color(0xffbecbda),
                        )
                    else
                        lightColorScheme(
                            primary = Color(0xff2459b0),
                            onSurface = Ink,
                            background = Color(0xffeff3f6),
                            surface = Color.White,
                        )
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onSurface
                ) {
                    WithAppLock { lockControl ->
                        App(ledger, intent.data?.lastPathSegment, lockControl)
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidGlassPill(
    backdrop: GraphicsLayer,
    listOrigin: Offset,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    contentPadding: PaddingValues = PaddingValues(4.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val hasBlur = Build.VERSION.SDK_INT >= 31
    var dockOrigin by remember { mutableStateOf(Offset.Zero) }
    val glassFill =
        when {
            isDark && hasBlur ->
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF283546).copy(alpha = 0.66f),
                        Color(0xFF17202B).copy(alpha = 0.56f),
                    )
                )
            isDark ->
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF253141).copy(alpha = 0.94f),
                        Color(0xFF1A2330).copy(alpha = 0.92f),
                    )
                )
            hasBlur ->
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.68f),
                        Color(0xFFEAF0F7).copy(alpha = 0.54f),
                    )
                )
            else ->
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.93f),
                        Color(0xFFE8EEF5).copy(alpha = 0.90f),
                    )
                )
        }
    val glassBorder =
        if (isDark)
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.36f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.22f),
                )
            )
        else
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color.White.copy(alpha = 0.40f),
                    Color(0xFFCBD5E1).copy(alpha = 0.60f),
                )
            )
    Box(
        modifier
            .shadow(10.dp, shape, ambientColor = Ink.copy(alpha = 0.16f))
            .clip(shape)
            .onGloballyPositioned { dockOrigin = it.positionInRoot() }
    ) {
        if (hasBlur) {
            Box(
                Modifier.matchParentSize()
                    .blur(16.dp, BlurredEdgeTreatment.Rectangle)
                    .drawBehind {
                        translate(listOrigin.x - dockOrigin.x, listOrigin.y - dockOrigin.y) {
                            drawLayer(backdrop)
                        }
                    }
            )
        }
        Row(
            Modifier.background(glassFill)
                .border(1.dp, glassBorder, shape)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
fun BrandLogoMark(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .shadow(10.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF171C24), Color(0xFF07090C)),
                    )
                ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = "Logo MyInvoice",
            modifier = Modifier.fillMaxSize().scale(1.38f),
        )
    }
}

@Composable
fun LaunchLoadingScreen() {
    Box(
        Modifier.fillMaxSize().background(Mist).safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            BrandLogoMark(Modifier.size(92.dp))
            Text(
                "MyInvoice",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            LinearProgressIndicator(
                modifier = Modifier.width(180.dp).height(5.dp).clip(CircleShape),
                color = Blue,
                trackColor = Blue.copy(alpha = 0.16f),
            )
        }
    }
}

@Composable
fun BusinessSetupScreen(onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    Box(
        Modifier.fillMaxSize().background(Mist).safeDrawingPadding().imePadding().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BrandLogoMark(Modifier.size(72.dp))
                Text(
                    "MyInvoice",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Masukkan nama usaha Anda untuk ditampilkan di aplikasi dan hasil cetak invoice.",
                    color = Muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Field("Nama usaha", name, { name = it; if (error.isNotEmpty()) error = "" })
                if (error.isNotEmpty()) {
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.align(Alignment.Start),
                    )
                }
                Button(
                    onClick = {
                        if (name.isBlank()) error = "Isi nama usaha terlebih dahulu."
                        else onSave(name.trim())
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Mulai")
                }
            }
        }
    }
}

private fun screenDepth(screen: String): Int =
    when (screen) {
        "list" -> 0
        "detail",
        "catalog" -> 1
        "edit" -> 2
        else -> 0
    }

@Composable
fun App(ledger: Ledger, launchId: String?, lockControl: @Composable () -> Unit) {
    val ctx = LocalContext.current
    var businessName by rememberSaveable { mutableStateOf(getBusinessName(ctx)) }
    var screen by rememberSaveable { mutableStateOf(if (launchId == null) "list" else "detail") }
    var id by rememberSaveable { mutableStateOf(launchId.orEmpty()) }
    var pendingCreatedId by remember { mutableStateOf<String?>(null) }
    var reminderTab by rememberSaveable { mutableStateOf(false) }
    var splashReady by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!splashReady) {
            delay(700)
            splashReady = true
        }
    }
    val scope = rememberCoroutineScope()
    var problem by remember { mutableStateOf("") }
    val entries by
        remember(ledger) {
                ledger
                    .observe()
                    .map { rows -> rows.map { it.number to Vault.open(it.encrypted) } }
                    .flowOn(Dispatchers.IO)
                    .catch {
                        problem = "Gagal membaca invoice di perangkat."
                        emit(emptyList())
                    }
            }
            .collectAsState(initial = null)
    val products by remember(ledger) { ledger.products() }.collectAsState(initial = emptyList())
    val bill = entries?.firstOrNull { it.first == id }?.second
    LaunchedEffect(bill, id) {
        if (bill != null && pendingCreatedId == id) pendingCreatedId = null
    }
    fun back() {
        screen = if (screen == "edit" && id.isNotEmpty()) "detail" else "list"
    }
    BackHandler(screen != "list") { back() }
    var busy by remember { mutableStateOf(false) }
    val launchStage =
        when {
            !splashReady || entries == null -> 0
            businessName.isBlank() -> 1
            else -> 2
        }
    AnimatedContent(
        targetState = launchStage,
        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(220)) },
        label = "app-launch",
    ) { stage ->
        when (stage) {
            0 -> LaunchLoadingScreen()
            1 ->
                BusinessSetupScreen { chosen ->
                    saveBusinessName(ctx, chosen)
                    businessName = chosen
                }
            else -> {
            Box(Modifier.fillMaxSize().background(Mist).safeDrawingPadding()) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        val forward = screenDepth(targetState) >= screenDepth(initialState)
                        val enterOffset = { w: Int -> if (forward) w / 5 else -w / 5 }
                        val exitOffset = { w: Int -> if (forward) -w / 6 else w / 5 }
                        (slideInHorizontally(tween(260), enterOffset) + fadeIn(tween(240)))
                            .togetherWith(
                                slideOutHorizontally(tween(220), exitOffset) + fadeOut(tween(180))
                            )
                    },
                    label = "screen-nav",
                ) { activeScreen ->
                    when {
                        activeScreen == "catalog" -> Catalog(ledger, products, { back() })
                        activeScreen == "edit" ->
                            key(id) {
                                Editor(
                                    ledger,
                                    bill,
                                    entries.orEmpty().map { it.second },
                                    products,
                                    busy,
                                    { back() },
                                ) { next ->
                                    if (!busy) {
                                        busy = true
                                        scope.launch {
                                            try {
                                                val saved =
                                                    withContext(Dispatchers.IO) {
                                                        if (id.isBlank()) ledger.create(next)
                                                        else {
                                                            ledger.change(id) {
                                                                it.copy(
                                                                    client = next.client,
                                                                    order = next.order,
                                                                    received = next.received,
                                                                    items = next.items,
                                                                    discount = next.discount,
                                                                    draft = next.draft,
                                                                )
                                                            }
                                                            id
                                                        }
                                                    }
                                                pendingCreatedId = saved
                                                id = saved
                                                screen = "detail"
                                            } catch (e: Exception) {
                                                problem =
                                                    "Gagal menyimpan. Periksa data dan coba lagi."
                                            } finally {
                                                busy = false
                                            }
                                        }
                                    }
                                }
                            }
                        activeScreen == "detail" && bill != null ->
                            key(id) {
                                Detail(
                                    id,
                                    bill,
                                    ledger,
                                    { back() },
                                    { screen = "edit" },
                                    { problem = it },
                                )
                            }
                        activeScreen == "detail" && bill == null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (busy || pendingCreatedId == id) {
                                        CircularProgressIndicator()
                                    } else {
                                        Text("Invoice belum tersedia.")
                                        TextButton(onClick = { screen = "list" }) {
                                            Text("Kembali ke daftar")
                                        }
                                    }
                                }
                            }
                        }
                        else ->
                            InvoiceList(
                                businessName,
                                entries.orEmpty(),
                                ledger,
                                reminderTab,
                                lockControl,
                                { screen = "catalog" },
                                { reminderTab = it },
                                {
                                    id = it
                                    screen = "detail"
                                },
                                {
                                    id = ""
                                    screen = "edit"
                                },
                                { updated ->
                                    saveBusinessName(ctx, updated)
                                    businessName = updated.trim()
                                },
                                { problem = it },
                            )
                    }
                }
                if (problem.isNotEmpty())
                    AlertDialog(
                        onDismissRequest = { problem = "" },
                        text = { Text(problem) },
                        confirmButton = {
                            TextButton(onClick = { problem = "" }) { Text("Tutup") }
                        },
                    )
            }
            }
        }
    }
}

@Composable
fun InvoiceList(
    businessName: String,
    entries: List<Pair<String, Bill>>,
    ledger: Ledger,
    reminder: Boolean,
    lockControl: @Composable () -> Unit,
    catalog: () -> Unit,
    tab: (Boolean) -> Unit,
    open: (String) -> Unit,
    add: () -> Unit,
    onUpdateBusinessName: (String) -> Unit,
    onProblem: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Semua") }
    var showClearDialog by remember { mutableStateOf(false) }
    var showBusinessDialog by remember { mutableStateOf(false) }
    var profileDraft by remember { mutableStateOf(BusinessProfile()) }
    val logoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null)
                scope.launch {
                    val saved =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                    val file = File(ctx.filesDir, "business_logo")
                                    val input = ctx.contentResolver.openInputStream(uri)
                                        ?: error("Logo tidak dapat dibaca.")
                                    input.use { source ->
                                        file.outputStream().use { target -> source.copyTo(target) }
                                    }
                                    file.absolutePath
                                }
                                .getOrNull()
                        }
                    if (saved != null) profileDraft = profileDraft.copy(logoPath = saved)
                    else onProblem("Logo gagal disimpan. Coba gambar lain.")
                }
        }
    var clearMode by remember { mutableStateOf("Selesai") }
    var clearing by remember { mutableStateOf(false) }
    val doneEntries = entries.filter { it.second.status == "Selesai" }
    val draftEntries = entries.filter { it.second.status == "Draf" }
    val listState = rememberLazyListState()
    val isDark = isSystemInDarkTheme()
    val mistColor = Mist
    val hasBlur = Build.VERSION.SDK_INT >= 31
    val backdrop = rememberGraphicsLayer()
    var listOrigin by remember { mutableStateOf(Offset.Zero) }
    val shown =
        remember(entries, reminder, filter, query) {
            entries
                .filter { (id, b) ->
                    (!reminder || b.reminder > 0) &&
                        (reminder || filter == "Semua" || b.status == filter) &&
                        (b.client.contains(query, true) || id.contains(query, true))
                }
                .let { if (reminder) it.sortedBy { p -> p.second.reminder } else it }
        }
    LaunchedEffect(reminder) { listState.scrollToItem(0) }
    Box(Modifier.fillMaxSize()) {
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
            contentPadding =
                PaddingValues(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier =
                        Modifier.clip(RoundedCornerShape(10.dp))
                            .clickable {
                                profileDraft =
                                    getBusinessProfile(ctx).let {
                                        if (it.name.isBlank()) it.copy(name = businessName) else it
                                    }
                                showBusinessDialog = true
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        businessName,
                        color = Muted,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Ubah profil usaha",
                        tint = Muted,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedContent(
                        targetState = reminder,
                        transitionSpec = {
                            val toRight = targetState
                            (slideInHorizontally(tween(200)) { if (toRight) it / 3 else -it / 3 } +
                                    fadeIn(tween(180)))
                                .togetherWith(
                                    slideOutHorizontally(tween(160)) {
                                        if (toRight) -it / 3 else it / 3
                                    } + fadeOut(tween(140))
                                )
                        },
                        label = "header-tab-title",
                    ) { isReminder ->
                        Text(
                            if (isReminder) "Pengingat" else "Invoice",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(shown.size.toString(), color = Muted)
                    Spacer(Modifier.weight(1f))
                    if (entries.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                clearMode =
                                    when {
                                        doneEntries.isNotEmpty() -> "Selesai"
                                        draftEntries.isNotEmpty() -> "Draf"
                                        else -> "Semua"
                                    }
                                showClearDialog = true
                            }
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, "Bersihkan invoice")
                        }
                    }
                    lockControl()
                    IconButton(onClick = catalog) {
                        Icon(Icons.Outlined.Inventory2, "Katalog barang")
                    }
                }
            }
            item {
                OutlinedTextField(
                    query,
                    { query = it },
                    Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Cari pelanggan atau nomor invoice") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    shape = RoundedCornerShape(18.dp),
                )
            }
            if (reminder) item(key = "daily-control") { DailyControl() }
            if (!reminder)
                item(key = "filter-chips") {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                                "Semua",
                                "Draf",
                                "Belum dikirim",
                                "Ditandatangani",
                                "Diterima",
                                "Terkirim",
                                "Selesai",
                            )
                            .forEach {
                                FilterChip(
                                    selected = filter == it,
                                    onClick = { filter = it },
                                    label = { Text(it) },
                                    shape = CircleShape,
                                )
                            }
                    }
                }
            if (shown.isEmpty())
                item(key = "empty-state") {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 36.dp).animateItem(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            if (reminder) Icons.Outlined.Schedule
                            else Icons.AutoMirrored.Outlined.ReceiptLong,
                            null,
                            tint = Blue,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (reminder) "Belum ada pengingat yang cocok"
                            else if (entries.isEmpty()) "Belum ada invoice"
                            else "Invoice tidak ditemukan",
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (entries.isEmpty())
                            TextButton(onClick = add) { Text("Buat invoice pertama") }
                        else if (query.isNotBlank() || filter != "Semua")
                            TextButton(
                                onClick = {
                                    query = ""
                                    filter = "Semua"
                                }
                            ) {
                                Text("Reset pencarian")
                            }
                        else if (reminder)
                            TextButton(onClick = { tab(false) }) {
                                Text("Pilih invoice untuk diingatkan")
                            }
                    }
                }
            items(shown, key = { it.first }) { (id, b) ->
                Surface(
                    onClick = { open(id) },
                    modifier = Modifier.animateItem(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row {
                            Text(b.client, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text(rupiah(b.total()), fontWeight = FontWeight.Bold)
                        }
                        Text(b.items.take(2).joinToString(", ") { it.name }, color = Muted)
                        HorizontalDivider(color = Mist)
                        Text(
                            id + "  ·  " + displayDate(b.order),
                            color = Muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            if (reminder) b.kind + " · " + displayDateTime(b.reminder)
                            else b.status,
                            color = Blue,
                        )
                    }
                }
            }
        }
        val segmentWidth = 114.dp
        val density = LocalDensity.current
        val indicatorOffset by
            animateDpAsState(
                targetValue = if (reminder) segmentWidth else 0.dp,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 460f),
                label = "nav-capsule-offset",
            )
        Row(
            Modifier.align(Alignment.BottomCenter).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiquidGlassPill(backdrop = backdrop, listOrigin = listOrigin) {
                Box {
                    val activeBg =
                        if (isDark) Color.White.copy(alpha = 0.18f)
                        else Color.White.copy(alpha = 0.96f)
                    Box(
                        Modifier.width(segmentWidth)
                            .height(42.dp)
                            .graphicsLayer {
                                translationX = with(density) { indicatorOffset.toPx() }
                            }
                            .then(
                                if (!isDark) Modifier.shadow(2.dp, CircleShape) else Modifier
                            )
                            .background(activeBg, CircleShape)
                    )
                    Row {
                        listOf(false, true).forEach { r ->
                            val active = r == reminder
                            val targetTint =
                                when {
                                    active && isDark -> Color.White
                                    active -> Ink
                                    isDark -> Color(0xFFCBD5E1)
                                    else -> Ink.copy(alpha = 0.72f)
                                }
                            val animatedTint by
                                animateColorAsState(targetTint, tween(180), label = "nav-tint")
                            Box(
                                Modifier.width(segmentWidth)
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .clickable { tab(r) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        if (r) Icons.Outlined.Schedule
                                        else Icons.AutoMirrored.Outlined.ReceiptLong,
                                        null,
                                        tint = animatedTint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        if (r) "Pengingat" else "Invoice",
                                        color = animatedTint,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight =
                                            if (active) FontWeight.SemiBold
                                            else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            FloatingActionButton(
                onClick = add,
                shape = CircleShape,
                containerColor = Blue,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier =
                    Modifier.border(
                        1.dp,
                        Color.White.copy(alpha = if (isDark) 0.28f else 0.55f),
                        CircleShape,
                    ),
            ) {
                Icon(Icons.Outlined.Add, "Buat invoice")
            }
        }
        if (showBusinessDialog) {
            AlertDialog(
                onDismissRequest = { showBusinessDialog = false },
                title = { Text("Ubah profil usaha") },
                text = {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Field("Nama usaha", profileDraft.name, {
                            profileDraft = profileDraft.copy(name = it)
                        })
                        Field("Alamat", profileDraft.address, {
                            profileDraft = profileDraft.copy(address = it)
                        })
                        Field("No. telepon", profileDraft.phone, {
                            profileDraft = profileDraft.copy(phone = it)
                        })
                        Field("Email", profileDraft.email, {
                            profileDraft = profileDraft.copy(email = it)
                        })
                        OutlinedTextField(
                            profileDraft.payment,
                            { profileDraft = profileDraft.copy(payment = it) },
                            Modifier.fillMaxWidth(),
                            label = { Text("Info pembayaran") },
                            minLines = 3,
                            shape = RoundedCornerShape(18.dp),
                        )
                        Text(
                            "Contoh: Transfer ke Bank BCA 1234567890 a.n Nama Pemilik",
                            color = Muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(onClick = { logoPicker.launch("image/*") }) {
                                Text(
                                    if (profileDraft.logoPath.isBlank()) "Pilih logo"
                                    else "Ganti logo"
                                )
                            }
                            if (profileDraft.logoPath.isNotBlank())
                                TextButton(
                                    onClick = {
                                        profileDraft = profileDraft.copy(logoPath = "")
                                    }
                                ) {
                                    Text("Hapus logo")
                                }
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBusinessDialog = false }) { Text("Batal") }
                },
                confirmButton = {
                    TextButton(
                        enabled = profileDraft.name.isNotBlank(),
                        onClick = {
                            val updated =
                                profileDraft.copy(
                                    name = profileDraft.name.trim(),
                                    address = profileDraft.address.trim(),
                                    phone = profileDraft.phone.trim(),
                                    email = profileDraft.email.trim(),
                                    payment = profileDraft.payment.trim(),
                                )
                            if (updated.logoPath.isBlank()) File(ctx.filesDir, "business_logo").delete()
                            saveBusinessProfile(ctx, updated)
                            onUpdateBusinessName(updated.name)
                            showBusinessDialog = false
                        },
                    ) {
                        Text("Simpan")
                    }
                },
            )
        }
        if (showClearDialog) {
            val targets =
                when (clearMode) {
                    "Selesai" -> doneEntries
                    "Draf" -> draftEntries
                    else -> entries
                }
            AlertDialog(
                onDismissRequest = { if (!clearing) showClearDialog = false },
                title = { Text("Bersihkan invoice") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Pilih kelompok invoice yang ingin dihapus permanen:")
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (doneEntries.isNotEmpty()) {
                                FilterChip(
                                    selected = clearMode == "Selesai",
                                    onClick = { clearMode = "Selesai" },
                                    label = { Text("Selesai (${doneEntries.size})") },
                                    shape = CircleShape,
                                )
                            }
                            if (draftEntries.isNotEmpty()) {
                                FilterChip(
                                    selected = clearMode == "Draf",
                                    onClick = { clearMode = "Draf" },
                                    label = { Text("Draf (${draftEntries.size})") },
                                    shape = CircleShape,
                                )
                            }
                            FilterChip(
                                selected = clearMode == "Semua",
                                onClick = { clearMode = "Semua" },
                                label = { Text("Semua (${entries.size})") },
                                shape = CircleShape,
                            )
                        }
                        Text(
                            "${targets.size} invoice beserta tanda tangan dan pengingatnya akan dihapus permanen.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showClearDialog = false },
                        enabled = !clearing,
                    ) {
                        Text("Batal")
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !clearing && targets.isNotEmpty(),
                        onClick = {
                            clearing = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        targets.forEach { (itemId, bill) ->
                                            Alarms.sync(
                                                ctx,
                                                itemId,
                                                bill.copy(reminder = 0, sent = true),
                                            )
                                        }
                                        ledger.deleteRecords(targets.map { it.first })
                                    }
                                    showClearDialog = false
                                } catch (e: Exception) {
                                    onProblem("Gagal membersihkan invoice.")
                                    showClearDialog = false
                                } finally {
                                    clearing = false
                                }
                            }
                        },
                    ) {
                        Text(
                            "Hapus (${targets.size})",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
            )
        }
    }
}
