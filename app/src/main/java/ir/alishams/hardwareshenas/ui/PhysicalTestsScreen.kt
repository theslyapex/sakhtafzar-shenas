package ir.alishams.hardwareshenas.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import ir.alishams.hardwareshenas.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun PhysicalTestsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("آماده اجرای آزمون‌ها") }
    var recording by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var selectedCameraId by remember { mutableStateOf<String?>(null) }
    var ejecting by remember { mutableStateOf(false) }
    var ejectTrack by remember { mutableStateOf<AudioTrack?>(null) }
    val cameraManager = remember { context.getSystemService(Context.CAMERA_SERVICE) as CameraManager }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) runMicTest(context, scope, { recording = it }, { status = it })
        else status = "مجوز میکروفون داده نشد"
    }

    DisposableEffect(Unit) {
        onDispose { runCatching { selectedCameraId?.let { cameraManager.setTorchMode(it, false) } }; runCatching { ejectTrack?.stop(); ejectTrack?.release() } }
    }

    Column(
        modifier.fillMaxSize().background(Midnight).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HardwarePageTopBar(onBack)
        HardwareSectionHeading("آزمایش سخت‌افزار فیزیکی", eyebrow = "PHYSICAL HARDWARE TESTS")
        Text("آزمون‌های تعاملی بلندگو، میکروفون، ویبره و فلش. هر آزمایش فقط با لمس دکمه اجرا می‌شود.",
            color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        PhysicalTestCard("بلندگو و خروجی صدا", "پخش صدای آزمایشی با فرکانس ۴۴۰ هرتز برای بررسی شنیداری بلندگو.") {
            scope.launch {
                status = "در حال پخش صدای آزمایشی"
                val result = withContext(Dispatchers.IO) { playTone() }
                status = result
            }
        }

        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("خارج‌سازی آب از بلندگو", color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium)
                Text("پخش فرکانس پایین ۱۶۵ هرتز برای کمک به حرکت قطرات آب از خروجی بلندگو. گوشی را طوری نگه دار که خروجی بلندگو رو به پایین باشد.",
                    color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                Button(onClick = {
                    if (!ejecting) {
                        ejecting = true
                        status = "در حال اجرای خارج‌سازی آب"
                        scope.launch {
                            val track = withContext(Dispatchers.IO) { createEjectTrack() }
                            if (track == null) {
                                ejecting = false
                                status = "پخش فرکانس انجام نشد"
                            } else {
                                ejectTrack = track
                                track.play()
                                delay(30000)
                                if (ejectTrack === track) {
                                    runCatching { track.stop(); track.release() }
                                    ejectTrack = null
                                    ejecting = false
                                    status = "چرخه ۳۰ ثانیه‌ای تمام شد"
                                }
                            }
                        }
                    } else {
                        ejectTrack?.let { track -> runCatching { track.stop(); track.release() } }
                        ejectTrack = null
                        ejecting = false
                        status = "آزمون متوقف شد"
                    }
                }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Midnight)) {
                    Text(if (ejecting) "توقف فوری" else "شروع چرخه ۳۰ ثانیه‌ای")
                }
                Text("با صدای متوسط شروع کن. اگر گوشی خیس شده، آن را شارژ نکن و از سشوار یا هوای فشرده استفاده نکن. این ابزار خشک‌شدن داخل گوشی را تضمین نمی‌کند.",
                    color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        PhysicalTestCard("میکروفون", "ضبط کوتاه محلی برای بررسی دریافت صدا. فایل ضبط‌شده ذخیره یا ارسال نمی‌شود.") {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                runMicTest(context, scope, { recording = it }, { status = it })
            } else micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
        PhysicalTestCard("موتور ویبره", "دو پالس کوتاه با شدت بالا برای بررسی موتور ویبره.") {
            status = vibrate(context)
        }
        PhysicalTestCard("فلش LED", "فلش دوربین را روشن یا خاموش کن. در صورت پشتیبانی دستگاه.") {
            try {
                val id = selectedCameraId ?: cameraManager.cameraIdList.firstOrNull { cameraId ->
                    cameraManager.getCameraCharacteristics(cameraId).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
                if (id == null) status = "فلش در این دستگاه شناسایی نشد"
                else {
                    val next = !torchOn
                    cameraManager.setTorchMode(id, next)
                    selectedCameraId = id
                    torchOn = next
                    status = if (next) "فلش روشن است" else "فلش خاموش است"
                }
            } catch (e: Exception) { status = "کنترل فلش ناموفق بود: ${e.javaClass.simpleName}" }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("وضعیت آزمون", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
                Text(status, color = CyanAccent, style = MaterialTheme.typography.bodyMedium)
                if (recording) LinearProgressIndicator(Modifier.fillMaxWidth(), color = CyanAccent)
                Text("نتیجه آزمون بلندگو و ویبره باید توسط کاربر شنیده یا احساس شود؛ برنامه نمی‌تواند خرابی فیزیکی این قطعات را به‌طور خودکار تأیید کند.",
                    color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("حریم خصوصی: ضبط میکروفون فقط پس از اجازه صریح کاربر و فقط برای اندازه‌گیری کوتاه در حافظه انجام می‌شود. هیچ صدایی ذخیره یا آپلود نمی‌شود.",
            color = TextSecondary, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PhysicalTestCard(title: String, description: String, action: () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
            Text(description, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            Button(onClick = action, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Midnight)) {
                Text("اجرای آزمون")
            }
        }
    }
}

private fun createEjectTrack(): AudioTrack? {
    val rate = 44100
    val hz = 165
    val samples = ShortArray(rate) { i ->
        (sin(2.0 * PI * hz * i / rate) * Short.MAX_VALUE * 0.18).toInt().toShort()
    }
    return try {
        AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC).build().also { track ->
                val written = track.write(samples, 0, samples.size)
                check(written == samples.size) { "AudioTrack write failed: $written" }
                check(track.state == AudioTrack.STATE_INITIALIZED) { "AudioTrack not initialized after data load: ${track.state}" }
                track.setLoopPoints(0, samples.size - 1, -1)
            }
    } catch (_: Exception) { null }
}

private fun playTone(): String {
    val sampleRate = 44100
    val channelMask = AudioFormat.CHANNEL_OUT_MONO
    val encoding = AudioFormat.ENCODING_PCM_16BIT
    val minBuffer = AudioTrack.getMinBufferSize(sampleRate, channelMask, encoding)
    if (minBuffer <= 0) {
        return "تنظیمات خروجی صدا روی این دستگاه پشتیبانی نمی‌شود (کد $minBuffer)"
    }

    val samples = ShortArray(sampleRate * 2) { i ->
        (sin(2.0 * PI * 440.0 * i / sampleRate) * Short.MAX_VALUE * 0.18).toInt().toShort()
    }
    var track: AudioTrack? = null
    return try {
        val format = AudioFormat.Builder()
            .setEncoding(encoding)
            .setSampleRate(sampleRate)
            .setChannelMask(channelMask)
            .build()

        track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minBuffer, samples.size * 2))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        val audio = track
        // MODE_STATIC reports STATE_NO_STATIC_DATA (2) until the PCM samples are written.
        // Checking STATE_INITIALIZED before write incorrectly rejects a healthy track.
        val written = audio.write(samples, 0, samples.size)
        if (written != samples.size) {
            error("AudioTrack write failed (written=$written, expected=${samples.size})")
        }
        if (audio.state != AudioTrack.STATE_INITIALIZED) {
            error("AudioTrack initialization failed after data load (state=${audio.state})")
        }

        audio.setVolume(0.7f)
        audio.play()
        if (audio.playState != AudioTrack.PLAYSTATE_PLAYING) {
            error("AudioTrack did not enter PLAYING state")
        }

        Thread.sleep(2000)
        "سیگنال آزمایشی ۴۴۰ هرتز پخش شد. لطفاً شنیدن صدای بوق را بررسی کن؛ برنامه نمی‌تواند سلامت فیزیکی بلندگو را تأیید کند."
    } catch (e: Exception) {
        "پخش صدا ناموفق بود: ${e.javaClass.simpleName}، ${e.message ?: "بدون جزئیات"}"
    } finally {
        runCatching { track?.pause() }
        runCatching { track?.flush() }
        runCatching { track?.stop() }
        runCatching { track?.release() }
    }
}

private fun runMicTest(context: Context, scope: kotlinx.coroutines.CoroutineScope,
                       setRecording: (Boolean) -> Unit, setStatus: (String) -> Unit) {
    scope.launch {
        setRecording(true)
        setStatus("در حال نمونه‌برداری میکروفون")
        val result = withContext(Dispatchers.IO) {
            val rate = 16000
            val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (min <= 0) return@withContext "تنظیمات ضبط روی این دستگاه پشتیبانی نمی‌شود"
            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, maxOf(min, rate))
                if (recorder.state != AudioRecord.STATE_INITIALIZED) return@withContext "میکروفون قابل راه‌اندازی نیست"
                val buffer = ShortArray(rate)
                recorder.startRecording()
                val read = recorder.read(buffer, 0, buffer.size)
                recorder.stop()
                if (read <= 0) "داده‌ای از میکروفون دریافت نشد"
                else {
                    var peak = 0
                    for (i in 0 until read) peak = maxOf(peak, kotlin.math.abs(buffer[i].toInt()))
                    "دریافت صدا انجام شد. سطح اوج سیگنال: ${peak * 100 / 32767}%"
                }
            } catch (e: Exception) { "آزمون میکروفون ناموفق بود: ${e.javaClass.simpleName}" }
            finally { runCatching { recorder?.release() } }
        }
        setRecording(false)
        setStatus(result)
    }
}

private fun vibrate(context: Context): String {
    return try {
        val vibrator: Vibrator
        val hardwareInfo: String

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                ?: return "سرویس مدیریت ویبره در اندروید در دسترس نیست."
            val ids = manager.vibratorIds
            vibrator = manager.defaultVibrator
            hardwareInfo = "شناسه‌های موتور ویبره: ${if (ids.isEmpty()) "گزارش نشده" else ids.joinToString()}"
        } else {
            @Suppress("DEPRECATION")
            vibrator = (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                ?: return "سرویس ویبره در این دستگاه در دسترس نیست.")
            hardwareInfo = "شناسه موتور ویبره در این نسخه اندروید قابل گزارش نیست."
        }

        if (!vibrator.hasVibrator()) {
            "سیستم‌عامل وجود موتور ویبره را تأیید نمی‌کند. $hardwareInfo"
        } else {
            vibrator.cancel()
            val amplitudeSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator.hasAmplitudeControl()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // A long one-shot pulse is the most compatible baseline. Some vendor
                // implementations ignore complex waveforms but still execute one-shot effects.
                vibrator.vibrate(VibrationEffect.createOneShot(1100L, 255))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(1100L)
            }

            val amplitudeInfo = if (amplitudeSupported) {
                "کنترل شدت سخت‌افزاری پشتیبانی می‌شود"
            } else {
                "شدت پالس را سیستم‌عامل و سازنده گوشی تعیین می‌کند"
            }
            "فرمان لرزش پیوسته ۱٫۱ ثانیه‌ای ارسال شد. $amplitudeInfo. $hardwareInfo اگر هیچ لرزشی حس نمی‌کنی، تنظیمات بازخورد لمسی HyperOS را بررسی کن."
        }
    } catch (e: SecurityException) {
        "مجوز لرزش در اجرای برنامه رد شده است: ${e.message ?: "دسترسی نامعتبر"}"
    } catch (e: Exception) {
        "اجرای آزمون ویبره ناموفق بود: ${e.javaClass.simpleName}، ${e.message ?: "بدون جزئیات"}"
    }
}
