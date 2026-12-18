package ir.alishams.hardwareshenas.ui

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import ir.alishams.hardwareshenas.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class CareSection(val title: String, val icon: ImageVector) {
    BATTERY("باتری", Icons.Rounded.Thermostat),
    MEMORY("RAM", Icons.Rounded.Memory),
    FILES("فایل‌ها", Icons.Rounded.FolderOpen),
    SECURITY("امنیت", Icons.Rounded.Shield)
}
private data class UsageRow(val label: String, val packageName: String, val minutes: Long)
private data class LargeFileRow(val file: DocumentFile, val name: String, val bytes: Long)
private data class ReviewRow(val label: String, val packageName: String, val permissions: Int, val sideloaded: Boolean)

@Composable
fun DeviceCareCenterScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var selected by remember { mutableStateOf(CareSection.BATTERY) }
    Column(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B1725), Midnight, Color(0xFF080D16))))) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            HardwarePageTopBar(onBack)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("DEVICE CARE & SECURITY", color = CyanAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("مرکز بهینه‌سازی و امنیت", color = TextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text("تحلیل وضعیت و مدیریت ایمن دستگاه", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CareSection.entries.forEach { section ->
                    val active = selected == section
                    Surface(Modifier.weight(1f).clickable { selected = section }, shape = RoundedCornerShape(13.dp),
                        color = if (active) CyanAccent.copy(.16f) else SurfaceDark,
                        border = BorderStroke(1.dp, if (active) CyanAccent.copy(.5f) else Color.White.copy(.06f))) {
                        Column(Modifier.padding(vertical = 9.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(section.icon, null, tint = if (active) CyanAccent else TextSecondary, modifier = Modifier.size(20.dp))
                            Text(section.title, color = if (active) CyanAccent else TextSecondary, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                        }
                    }
                }
            }
        }
        when (selected) {
            CareSection.BATTERY -> BatteryCare()
            CareSection.MEMORY -> MemoryCare()
            CareSection.FILES -> LargeFilesCare()
            CareSection.SECURITY -> SecurityCare()
        }
    }
}

@Composable
private fun BatteryCare() {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    var showUsageAccessGuide by remember { mutableStateOf(false) }
    val temp = remember(refresh) { batteryTemp(context) }
    val thermal = remember(refresh) { thermalLabel(context) }
    val allowed = remember(refresh) { usageAccess(context) }
    val apps = remember(refresh, allowed) { if (allowed) recentUsage(context) else emptyList() }
    val battery = remember(refresh) { context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    CareColumn {
        Hero("پایش حرارتی باتری", "دمای گزارش‌شده حسگر و وضعیت حرارتی سیستم", Icons.Rounded.Thermostat, Color(0xFFFFB45E),
            if (temp == null) "نامشخص" else String.format("%.1f °C", temp), "دمای باتری")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("شارژ", if (level >= 0 && scale > 0) (level * 100 / scale).toString() + "٪" else "نامشخص", Icons.Rounded.BatteryFull, Color(0xFF76D7B5), Modifier.weight(1f))
            Metric("وضعیت حرارتی", thermal, Icons.Rounded.Thermostat, Color(0xFFFFB45E), Modifier.weight(1f))
        }
        Action("به‌روزرسانی اطلاعات", Icons.Rounded.Refresh) { refresh++ }
        SectionTitle("برنامه‌های پرمصرف", "APP USAGE INSIGHTS")
        if (!allowed) {
            Info("دسترسی آمار مصرف لازم است", "با فعال‌کردن Usage Access می‌توانیم برنامه‌های پرمصرف ۲۴ ساعت اخیر را نمایش دهیم. این دسترسی اجازه بستن خودکار برنامه‌ها را نمی‌دهد.", Icons.Rounded.Analytics)
            Action("راهنمای فعال‌سازی دسترسی آمار مصرف", Icons.Rounded.OpenInNew) { showUsageAccessGuide = true }
            if (showUsageAccessGuide) {
                AlertDialog(
                    onDismissRequest = { showUsageAccessGuide = false },
                    icon = {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(30.dp))
                    },
                    title = {
                        Text("رفع محدودیت دسترسی آمار مصرف", color = TextPrimary, fontWeight = FontWeight.Bold)
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "اندروید برای محافظت از اطلاعات برنامه‌ها، ممکن است فعال‌سازی این دسترسی را مسدود کند. ابتدا باید محدودیت امنیتی برنامه را از تنظیمات گوشی برداری.",
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            listOf(
                                "۱. دکمه «رفتن به اطلاعات برنامه» را بزن.",
                                "۲. در صفحه اطلاعات سخت‌افزار شناس، منوی سه‌نقطه بالای صفحه را باز کن.",
                                "۳. گزینه Allow restricted settings یا «اجازه تنظیمات محدودشده» را انتخاب و تأیید کن.",
                                "۴. به سخت‌افزار شناس برگرد و دوباره فعال‌سازی دسترسی آمار مصرف را بزن.",
                                "۵. در صفحه App usage data، گزینه Permit access to app usage data را روشن کن."
                            ).forEach { step ->
                                Text(step, color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                "اگر گزینه Allow restricted settings را نمی‌بینی، مطمئن شو از صفحه اطلاعات همان برنامه وارد منوی سه‌نقطه شده‌ای.",
                                color = Color(0xFFFFC46B),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showUsageAccessGuide = false
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                            .setData(Uri.parse("package:" + context.packageName))
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Midnight)
                        ) {
                            Text("رفتن به اطلاعات برنامه", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showUsageAccessGuide = false }) {
                            Text("بعداً", color = CyanAccent)
                        }
                    },
                    containerColor = SurfaceDark,
                    shape = RoundedCornerShape(22.dp)
                )
            }
        } else if (apps.isEmpty()) {
            Info("آمار قابل‌نمایشی پیدا نشد", "پس از استفاده از برنامه‌ها، اطلاعات را دوباره به‌روزرسانی کن.", Icons.Rounded.Info)
        } else {
            apps.take(12).forEach { app ->
                AppRow(app.label, "حدود " + app.minutes + " دقیقه در ۲۴ ساعت اخیر") {
                    appSettings(context, app.packageName)
                }
            }
        }
        SectionTitle("راهکارهای کاهش گرما", "THERMAL CARE")
        Info("کاهش فشار پردازشی", "بازی‌ها و برنامه‌های سنگین را هنگام شارژ یا افزایش دما متوقف کن.", Icons.Rounded.Speed)
        Info("کاهش روشنایی", "روشنایی زیاد نمایشگر و نرخ نوسازی بالا می‌توانند مصرف انرژی را افزایش دهند.", Icons.Rounded.BrightnessMedium)
        Info("حالت ذخیره باتری", "محدودکردن فعالیت پس‌زمینه و همگام‌سازی می‌تواند به کاهش مصرف کمک کند.", Icons.Rounded.BatteryChargingFull)
        Action("تنظیمات ذخیره باتری", Icons.Rounded.Settings) { openSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS) }
        Warning("این بخش دما را پایش و راهکار پیشنهاد می‌کند؛ برنامه نمی‌تواند باتری را مستقیماً خنک کند.")
    }
}

@Composable
private fun MemoryCare() {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager }
    var refresh by remember { mutableIntStateOf(0) }
    var working by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    val info = remember(refresh) { ActivityManager.MemoryInfo().also(manager::getMemoryInfo) }
    val total = info.totalMem.coerceAtLeast(1L)
    val available = info.availMem.coerceAtLeast(0L)
    val used = (total - available).coerceAtLeast(0L)
    val cache = remember(refresh) { folderSize(context.cacheDir) + (context.externalCacheDir?.let(::folderSize) ?: 0L) }
    val scope = rememberCoroutineScope()
    CareColumn {
        Hero("مدیریت حافظه RAM", "وضعیت لحظه‌ای حافظه فیزیکی دستگاه", Icons.Rounded.Memory, VioletAccent, bytes(available), "RAM در دسترس")
        LinearProgressIndicator(progress = { (used.toFloat() / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), color = CyanAccent, trackColor = Color.White.copy(.08f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("کل RAM", bytes(total), Icons.Rounded.DeveloperBoard, BlueAccent, Modifier.weight(1f))
            Metric("مصرف‌شده", bytes(used), Icons.Rounded.Memory, VioletAccent, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("در دسترس", bytes(available), Icons.Rounded.CheckCircle, Color(0xFF76D7B5), Modifier.weight(1f))
            Metric("کش این برنامه", bytes(cache), Icons.Rounded.CleaningServices, Color(0xFFFFC46B), Modifier.weight(1f))
        }
        Action(if (working) "در حال پاک‌سازی..." else "پاک‌سازی کش سخت‌افزار شناس", Icons.Rounded.DeleteSweep, !working) {
            working = true
            report = null
            scope.launch {
                val cleared = withContext(Dispatchers.IO) {
                    val before = folderSize(context.cacheDir) + (context.externalCacheDir?.let(::folderSize) ?: 0L)
                    clearFolder(context.cacheDir)
                    context.externalCacheDir?.let(::clearFolder)
                    before
                }
                working = false
                report = "پاک‌سازی کش برنامه انجام شد. حجم کش پیش از پاک‌سازی: " + bytes(cleared)
                refresh++
            }
        }
        report?.let { Info("گزارش عملیات", it, Icons.Rounded.CheckCircle) }
        SectionTitle("مدیریت تکمیلی", "MEMORY MANAGEMENT")
        Info("مدیریت هوشمند RAM", "اندروید حافظه را به‌صورت پویا مدیریت می‌کند. بستن اجباری برنامه‌های دیگر معمولاً پایدار نیست و ممکن است مصرف باتری را بیشتر کند.", Icons.Rounded.Apps)
        Action("باز کردن تنظیمات حافظه دستگاه", Icons.Rounded.Settings) { openSettings(context, Settings.ACTION_INTERNAL_STORAGE_SETTINGS) }
        Warning("این ابزار فقط کش متعلق به خود سخت‌افزار شناس را پاک می‌کند. کش خصوصی سایر برنامه‌ها بدون دسترسی سیستمی قابل حذف نیست.")
    }
}

@Composable
private fun LargeFilesCare() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf<List<LargeFileRow>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("برای شروع، یک پوشه مانند Download را انتخاب کن.") }
    var pending by remember { mutableStateOf<LargeFileRow?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            scanning = true
            status = "در حال اسکن پوشه..."
            scope.launch {
                files = withContext(Dispatchers.IO) {
                    DocumentFile.fromTreeUri(context, uri)?.let(::findLargeFiles).orEmpty()
                }
                scanning = false
                status = if (files.isEmpty()) "فایل بزرگ‌تر از ۱۰۰ مگابایت پیدا نشد." else files.size.toString() + " فایل حجیم شناسایی شد."
            }
        }
    }
    CareColumn {
        Hero("تحلیل‌گر فایل‌های حجیم", "فایل‌های بزرگ در پوشه انتخابی تو شناسایی می‌شوند.", Icons.Rounded.FolderOpen, BlueAccent, files.size.toString(), "فایل پیدا شده")
        Action(if (scanning) "در حال اسکن..." else "انتخاب پوشه و شروع اسکن", Icons.Rounded.FolderOpen, !scanning) { picker.launch(null) }
        Text(status, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        if (files.isNotEmpty()) {
            SectionTitle("فایل‌های بزرگ‌تر از ۱۰۰ مگابایت", "LARGE FILES")
            files.forEach { row ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = SurfaceDark), border = BorderStroke(1.dp, BlueAccent.copy(.14f))) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Icon(Icons.Rounded.InsertDriveFile, null, tint = BlueAccent)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(row.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(bytes(row.bytes), color = CyanAccent, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = { pending = row }) { Text("حذف", color = Color(0xFFFF8B72)) }
                    }
                }
            }
        }
        Warning("فقط پوشه انتخاب‌شده و زیرپوشه‌های قابل‌دسترسی بررسی می‌شوند. حذف هر فایل نیازمند تأیید جداگانه است.")
    }
    pending?.let { row ->
        AlertDialog(onDismissRequest = { pending = null }, title = { Text("حذف فایل؟", color = TextPrimary) },
            text = { Text("«" + row.name + "» با حجم " + bytes(row.bytes) + " حذف شود؟", color = TextSecondary) },
            confirmButton = { TextButton(onClick = {
                pending = null
                scope.launch {
                    val deleted = withContext(Dispatchers.IO) { runCatching { row.file.delete() }.getOrDefault(false) }
                    files = files.filterNot { it.file.uri == row.file.uri }
                    status = if (deleted) "فایل حذف شد." else "حذف فایل انجام نشد؛ دسترسی پوشه را بررسی کن."
                }
            }) { Text("حذف فایل", color = Color(0xFFFF8B72)) } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("انصراف", color = CyanAccent) } },
            containerColor = SurfaceDark)
    }
}

@Composable
private fun SecurityCare() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var complete by remember { mutableStateOf(false) }
    var findings by remember { mutableStateOf<List<ReviewRow>>(emptyList()) }
    CareColumn {
        Hero("مرکز بررسی امنیت", "ممیزی مجوزهای حساس و منشأ نصب برنامه‌ها", Icons.Rounded.Shield, Color(0xFF76D7B5),
            if (complete) findings.size.toString() else "آماده", if (complete) "مورد نیازمند بازبینی" else "وضعیت بررسی")
        Action(if (running) "در حال بررسی برنامه‌ها..." else "شروع بررسی امنیتی", Icons.Rounded.VerifiedUser, !running) {
            running = true
            complete = false
            scope.launch {
                findings = withContext(Dispatchers.IO) { auditApps(context) }
                running = false
                complete = true
            }
        }
        if (complete) {
            Info(if (findings.isEmpty()) "مورد برجسته‌ای پیدا نشد" else findings.size.toString() + " برنامه برای بازبینی فهرست شدند",
                "این بررسی بر اساس مجوزهای حساس و منشأ نصب است و تشخیص قطعی بدافزار محسوب نمی‌شود.", Icons.Rounded.AssignmentTurnedIn)
            SectionTitle("برنامه‌های نیازمند بازبینی", "PERMISSION AUDIT")
            findings.take(40).forEach { app ->
                Card(Modifier.fillMaxWidth().clickable { appSettings(context, app.packageName) }, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Icon(Icons.Rounded.ReportProblem, null, tint = Color(0xFFFFB45E))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.permissions.toString() + " مجوز حساس" + if (app.sideloaded) " • نصب خارج از فروشگاه شناخته‌شده" else "", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = TextSecondary)
                    }
                }
            }
        }
        SectionTitle("محافظت سیستمی", "SYSTEM PROTECTION")
        Info("Google Play Protect", "برای اسکن ضدبدافزار در سطح سیستم از محافظ داخلی اندروید و گوگل استفاده کن.", Icons.Rounded.VerifiedUser)
        Action("باز کردن تنظیمات امنیت", Icons.Rounded.OpenInNew) { openSettings(context, Settings.ACTION_SECURITY_SETTINGS) }
        Warning("اندروید دسترسی اسکن کامل داده‌های خصوصی همه برنامه‌ها را نمی‌دهد. موارد فهرست‌شده فقط نیازمند بازبینی‌اند و الزاماً آلوده نیستند.")
    }
}

@Composable
private fun CareColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).navigationBarsPadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(11.dp), content = content)
}

@Composable
private fun Hero(title: String, body: String, icon: ImageVector, accent: Color, value: String, label: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = SurfaceDark), border = BorderStroke(1.dp, accent.copy(.22f))) {
        Box {
            Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(accent.copy(.13f), Color(0xFF132437), Color(0xFF111A2A)))))
            Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Box(Modifier.size(45.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(.15f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = accent, modifier = Modifier.size(25.dp)) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, color = TextPrimary, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                    Text(body, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(value, color = accent, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                    Text(label, color = TextSecondary, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, icon: ImageVector, accent: Color, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = SurfaceDark), border = BorderStroke(1.dp, accent.copy(.12f))) {
        Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(19.dp))
            Column(Modifier.weight(1f)) {
                Text(label, color = TextSecondary, fontSize = 10.sp)
                Text(value, color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, eyebrow: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(eyebrow, color = CyanAccent.copy(.8f), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Info(title: String, body: String, icon: ImageVector) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
        Row(Modifier.padding(13.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, null, tint = CyanAccent, modifier = Modifier.size(21.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                Text(body, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Warning(body: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF3A2B1D).copy(.55f)), border = BorderStroke(1.dp, Color(0xFFFFB45E).copy(.2f))) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Info, null, tint = Color(0xFFFFB45E), modifier = Modifier.size(18.dp))
            Text(body, color = Color(0xFFE9D5B8), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Action(text: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 49.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Midnight)) {
        Icon(icon, null, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AppRow(title: String, subtitle: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Rounded.Apps, null, tint = VioletAccent)
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            }
            Icon(Icons.Rounded.Settings, null, tint = TextSecondary)
        }
    }
}

private fun batteryTemp(context: Context): Float? {
    val intent = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
    val raw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
    return if (raw <= 0 || raw == Int.MIN_VALUE) null else raw / 10f
}
private fun thermalLabel(context: Context): String {
    if (Build.VERSION.SDK_INT < 29) return "پشتیبانی نمی‌شود"
    val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return when (power.currentThermalStatus) {
        PowerManager.THERMAL_STATUS_NONE -> "عادی"
        PowerManager.THERMAL_STATUS_LIGHT -> "خفیف"
        PowerManager.THERMAL_STATUS_MODERATE -> "متوسط"
        PowerManager.THERMAL_STATUS_SEVERE -> "شدید"
        PowerManager.THERMAL_STATUS_CRITICAL -> "بحرانی"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "اضطراری"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "خاموشی حفاظتی"
        else -> "نامشخص"
    }
}
private fun usageAccess(context: Context): Boolean {
    val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
}
private fun recentUsage(context: Context): List<UsageRow> {
    val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val now = System.currentTimeMillis()
    return runCatching {
        manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 86_400_000L, now)
            .filter { it.totalTimeInForeground >= 60_000L && it.packageName != context.packageName }
            .groupBy { it.packageName }.map { (pkg, stats) ->
                val label = runCatching { context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                UsageRow(label, pkg, stats.sumOf { it.totalTimeInForeground } / 60_000L)
            }.sortedByDescending { it.minutes }
    }.getOrDefault(emptyList())
}
private fun appSettings(context: Context, pkg: String) {
    runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg))) }
}
private fun openSettings(context: Context, action: String) {
    runCatching { context.startActivity(Intent(action)) }
}
private fun folderSize(file: File): Long {
    if (!file.exists()) return 0L
    if (file.isFile) return file.length()
    return file.listFiles()?.sumOf(::folderSize) ?: 0L
}
private fun clearFolder(folder: File) {
    folder.listFiles()?.forEach { child ->
        if (child.isDirectory) clearFolder(child)
        runCatching { child.delete() }
    }
}
private fun findLargeFiles(root: DocumentFile): List<LargeFileRow> {
    val result = mutableListOf<LargeFileRow>()
    val queue = ArrayDeque<DocumentFile>()
    queue.add(root)
    var visited = 0
    while (queue.isNotEmpty() && visited < 3000) {
        val current = queue.removeFirst()
        visited++
        if (current.isDirectory) runCatching { current.listFiles().forEach(queue::addLast) }
        else if (current.isFile) {
            val size = runCatching { current.length() }.getOrDefault(0L)
            if (size >= 100L * 1024L * 1024L) result.add(LargeFileRow(current, current.name ?: "فایل بدون نام", size))
        }
    }
    return result.sortedByDescending { it.bytes }.take(100)
}
private fun auditApps(context: Context): List<ReviewRow> {
    val pm = context.packageManager
    val sensitive = setOf(
        "android.permission.CAMERA", "android.permission.RECORD_AUDIO",
        "android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION",
        "android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS",
        "android.permission.READ_SMS", "android.permission.SEND_SMS",
        "android.permission.READ_CALL_LOG", "android.permission.READ_PHONE_STATE",
        "android.permission.READ_EXTERNAL_STORAGE", "android.permission.MANAGE_EXTERNAL_STORAGE"
    )
    @Suppress("DEPRECATION")
    val packages = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
    return packages.mapNotNull { info ->
        if (info.packageName == context.packageName) return@mapNotNull null
        val count = info.requestedPermissions?.count { it in sensitive } ?: 0
        val sideload = runCatching {
            if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(info.packageName).installingPackageName == null
            else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(info.packageName) == null
            }
        }.getOrDefault(false)
        if (count < 2 && !sideload) return@mapNotNull null
        val label = runCatching { pm.getApplicationLabel(info.applicationInfo!!).toString() }.getOrDefault(info.packageName)
        ReviewRow(label, info.packageName, count, sideload)
    }.sortedWith(compareByDescending<ReviewRow> { it.permissions }.thenByDescending { it.sideloaded })
}
private fun bytes(value: Long): String {
    if (value < 1024) return value.toString() + " B"
    val units = listOf("KB", "MB", "GB", "TB")
    var number = value.toDouble()
    var index = -1
    do { number /= 1024.0; index++ } while (number >= 1024 && index < units.lastIndex)
    return String.format("%.1f %s", number, units[index])
}
