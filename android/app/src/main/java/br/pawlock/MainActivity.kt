package br.pawlock

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Size
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import br.pawlock.lid.LidClient
import br.pawlock.ui.GalleryActivity
import br.pawlock.ui.NamingPanel
import br.pawlock.ui.OverlayView
import br.pawlock.ui.enterKiosk
import br.pawlock.vision.Detector
import br.pawlock.vision.Track
import br.pawlock.vision.Tracker
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val app get() = application as PawlockApp

    private lateinit var previewView: PreviewView
    private lateinit var overlay: OverlayView
    private lateinit var status: TextView
    private lateinit var servoButton: Button
    private lateinit var naming: NamingPanel

    private val detector by lazy { Detector(this) }
    private val tracker = Tracker()
    private val lid = LidClient()

    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private val startedAt = SystemClock.elapsedRealtime()

    @Volatile
    private var lidOpen = false
    private var lastWanted = false
    private var frames = 0

    /** Ate quando o botao de teste segura a tampa aberta. 0 = desligado. */
    @Volatile
    private var manualUntil = 0L

    @Volatile
    private var tracks: List<Track> = emptyList()
    private var selected: Track? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Config.KIOSK) enterKiosk()

        previewView = findViewById(R.id.preview)
        overlay = findViewById(R.id.overlay)
        status = findViewById(R.id.status)
        servoButton = findViewById(R.id.servo_button)

        naming = NamingPanel(
            view = findViewById(R.id.panel),
            onConfirmed = ::onName,
            onCancel = { selected = null },
        )
        overlay.onTap = ::onBoxTap
        findViewById<Button>(R.id.gallery_button).setOnClickListener {
            startActivity(Intent(this, GalleryActivity::class.java))
        }
        servoButton.setOnClickListener { toggleServo() }

        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), REQUEST_CAMERA)
        }
        ui.postDelayed(leaseTick, Config.LEASE_RENEW_MS)
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) startCamera()
        else status.text = "sem permissão de câmera"
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(640, 480),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                            ),
                        )
                        .build(),
                )
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()

            analysis.setAnalyzer(cameraExecutor, ::analyze)
            provider.unbindAll()
            provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
        }, ContextCompat.getMainExecutor(this))
    }

    /** Um frame: acha gatos, segue os rastros, identifica e decide. */
    private fun analyze(proxy: ImageProxy) {
        val frame = proxy.upright()
        proxy.close()

        val found = tracker.update(frame, detector.detect(frame), SystemClock.elapsedRealtime())
        frames++
        if (frames % Config.EMBED_EVERY == 0) identify(found)
        tracks = found

        // Aberto por padrão: a tigela só fecha com uma gata bloqueada reconhecida.
        // O preço é que "não reconheci a Ferinha" agora significa tigela aberta.
        lidOpen = found.none { it.name != null && !app.gallery.authorized(it.name!!) }
        countVisits(found)

        val boxes = found.map {
            OverlayView.Box(it.id, RectF(it.box), it.name ?: "?", it.name != null, app.gallery.authorized(it.name ?: ""))
        }
        val best = found.filter { it.name != null }.maxByOrNull { it.score }
        val who = best?.let { "${it.name} ${(it.score * 100).roundToInt()}%" } ?: "ninguém"
        val fps = frames * 1000 / (SystemClock.elapsedRealtime() - startedAt + 1)
        val gate = "fase 0: ${app.stats.falseOpen}/${app.stats.labeled} abriria p/ errada"
        val manual = manualUntil > SystemClock.elapsedRealtime()
        val state = when {
            manual -> "MANUAL"
            lidOpen -> "ABERTO"
            else -> "FECHADO"
        }
        val fault = if (manual && lid.lastError != null) " · servo não responde" else ""
        val text = "$state · $who · $fps fps · $gate$fault"

        val width = frame.width
        val height = frame.height
        ui.post {
            overlay.setFrame(width, height, boxes)
            status.text = text
        }
        frame.recycle()
    }

    private fun identify(tracks: List<Track>) {
        for (track in tracks) {
            val crop = track.crops.lastOrNull() ?: continue
            val match = app.gallery.recognize(app.embedder.embed(crop))
            track.name = match.name
            track.score = match.score
            track.ambiguous = match.ambiguous
        }
    }

    /** Portão da fase 0: cada rastro identificado conta uma visita. */
    private fun countVisits(tracks: List<Track>) {
        val now = SystemClock.elapsedRealtime()
        for (track in tracks) {
            if (!track.counted && track.name != null) {
                track.counted = true
                app.stats.recordVisit()
            }

            // Com a tampa aberta por padrão, o erro não é "abriu por um frame":
            // é ficar aberta 1 s ou mais com uma gata bloqueada na frente.
            val blocked = track.name != null && !app.gallery.authorized(track.name!!)
            if (!blocked) {
                track.blockedSince = 0L
                continue
            }
            if (track.blockedSince == 0L) track.blockedSince = now
            if (lidOpen && !track.flagged && now - track.blockedSince >= Config.FALSE_OPEN_MS) {
                track.flagged = true
                app.stats.recordFalseOpen()
            }
        }
    }

    private fun onBoxTap(box: OverlayView.Box) {
        val track = tracks.firstOrNull { it.id == box.id } ?: return
        if (track.crops.isEmpty()) return
        selected = track
        naming.show(app.gallery.cats.map { it.name })
    }

    private fun onName(name: String) {
        val track = selected ?: return
        val crops = track.crops.filterNot { it.isRecycled }
        if (crops.isEmpty()) return
        app.gallery.addExamples(name, crops)
        track.name = name
        track.score = 1f
        selected = null
    }

    /** Concessão renovada a cada 1 s. Sem concessão, o ESP32 fecha sozinho. */
    private val leaseTick = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            if (manualUntil != 0L && manualUntil <= now) {
                manualUntil = 0L
                servoButton.text = getString(R.string.servo_abrir)
            }

            val manual = manualUntil != 0L
            val want = lidOpen || manual
            when {
                manual -> lid.lease(force = true)
                want -> lid.lease()
                lastWanted -> lid.close()
            }
            lastWanted = want
            ui.postDelayed(this, Config.LEASE_RENEW_MS)
        }
    }

    /** Bancada: fura o modo virtual e segura a tampa aberta por 60 s. */
    private fun toggleServo() {
        val now = SystemClock.elapsedRealtime()
        if (manualUntil > now) {
            manualUntil = 0L
            servoButton.text = getString(R.string.servo_abrir)
            lid.close(force = true)
        } else {
            manualUntil = now + Config.MANUAL_MS
            servoButton.text = getString(R.string.servo_fechar)
            lid.lease(force = true)
        }
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        cameraExecutor.shutdown()
        detector.close()
        super.onDestroy()
    }

    /** RGBA_8888 do CameraX para Bitmap em pé, sem depender de extensão. */
    private fun ImageProxy.upright(): Bitmap {
        val plane = planes[0]
        val pixels = IntArray(width * height)
        val row = IntArray(width)
        for (y in 0 until height) {
            plane.buffer.position(y * plane.rowStride)
            plane.buffer.asIntBuffer().get(row, 0, width)
            System.arraycopy(row, 0, pixels, y * width, width)
        }

        var bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        val degrees = imageInfo.rotationDegrees
        if (degrees != 0) {
            val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, false)
            bitmap.recycle()
            bitmap = rotated
        }
        return bitmap
    }

    private companion object {
        const val REQUEST_CAMERA = 1
    }
}
