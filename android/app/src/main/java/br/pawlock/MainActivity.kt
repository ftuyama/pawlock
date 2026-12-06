package br.pawlock

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Size
import android.view.View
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
import br.pawlock.data.Gallery
import br.pawlock.lid.LidClient
import br.pawlock.ui.GalleryActivity
import br.pawlock.ui.NamingPanel
import br.pawlock.ui.OverlayView
import br.pawlock.ui.enterKiosk
import br.pawlock.vision.Detector
import br.pawlock.vision.Track
import br.pawlock.vision.Tracker
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val app get() = application as PawlockApp

    private lateinit var previewView: PreviewView
    private lateinit var overlay: OverlayView
    private lateinit var state: TextView
    private lateinit var detail: TextView
    private lateinit var dot: View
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

    /** Ate quando o botao de teste segura a tampa. 0 = desligado. */
    @Volatile
    private var manualUntil = 0L

    /** Para onde o botao de teste esta segurando: aberta (true) ou fechada (false). */
    @Volatile
    private var manualOpen = false

    @Volatile
    private var tracks: List<Track> = emptyList()
    private var selected: Track? = null

    /** Último frame analisado. Se parar de subir, a câmera morreu. */
    @Volatile
    private var lastFrameAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Config.KIOSK) enterKiosk()

        previewView = findViewById(R.id.preview)
        overlay = findViewById(R.id.overlay)
        state = findViewById(R.id.state)
        detail = findViewById(R.id.detail)
        dot = findViewById(R.id.dot)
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
    }

    /** Só renova a concessão com a tela na frente; parada, o ESP32 fecha por TTL. */
    override fun onStart() {
        super.onStart()
        ui.removeCallbacks(leaseTick)
        ui.postDelayed(leaseTick, Config.LEASE_RENEW_MS)
    }

    override fun onStop() {
        ui.removeCallbacks(leaseTick)
        super.onStop()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            state.text = "SEM CÂMERA"
            detail.text = "permita o acesso à câmera nas configurações"
            detail.visibility = View.VISIBLE
        }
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

        val now = SystemClock.elapsedRealtime()
        val found = tracker.update(frame, detector.detect(frame), now)
        lastFrameAt = now
        frames++
        if (frames % Config.EMBED_EVERY == 0) identify(found)
        tracks = found

        // Aberto por padrão: a tigela só fecha com uma gata bloqueada reconhecida.
        // O preço é que "não reconheci a Ferinha" agora significa tigela aberta.
        lidOpen = Decision.lidOpen(
            found.mapNotNull { track ->
                track.name?.let { Recognized(it, app.gallery.authorized(it)) }
            },
        )
        countVisits(found)

        val boxes = found.map {
            OverlayView.Box(it.id, RectF(it.box), it.name ?: "?", it.name != null, app.gallery.authorized(it.name ?: ""))
        }
        val best = found.filter { it.name != null }.maxByOrNull { it.score }
        val who = best?.let { "${it.name} ${(it.score * 100).roundToInt()}%" } ?: "ninguém"
        val fps = frames * 1000 / (SystemClock.elapsedRealtime() - startedAt + 1)
        val gate = "fase 0: ${app.stats.falseOpen}/${app.stats.labeled} abriria p/ errada"
        val manual = manualUntil > now
        val open = lidShouldOpen(now)
        val stateText = when {
            manual && manualOpen -> "MANUAL ABERTO"
            manual -> "MANUAL FECHADO"
            open -> "ABERTO"
            else -> "FECHADO"
        }
        val fault = if (manual && lid.lastError != null) " · servo não responde" else ""
        val detailText = "$who · $fps fps · $gate$fault"
        val dotColor = when {
            manual && manualOpen -> 0xFFFFC400.toInt()
            open -> 0xFF00E676.toInt()
            else -> 0xFF9E9E9E.toInt()
        }
        val buttonText = if (open) R.string.servo_fechar else R.string.servo_abrir

        val width = frame.width
        val height = frame.height
        ui.post {
            overlay.setFrame(width, height, boxes)
            state.text = stateText
            detail.text = detailText
            detail.visibility = View.VISIBLE
            dot.backgroundTintList = ColorStateList.valueOf(dotColor)
            servoButton.setText(buttonText)
        }
        frame.recycle()
    }

    /** Lê o rastro em poses diferentes e segura o nome entre leituras. */
    private fun identify(tracks: List<Track>) {
        for (track in tracks) {
            val best = readIdentity(track)

            // Só uma gata bloqueada pode manter o nome depois de uma leitura ruim.
            val hold = track.name != null && !app.gallery.authorized(track.name!!)
            val name = track.identity.update(best?.name, hold)
            track.name = name
            if (best != null && name == best.name) {
                track.score = best.score
                track.ambiguous = best.ambiguous
            }
        }
    }

    /**
     * O último recorte é o mais provável de estar borrado ou de lado. Se ele
     * não reconhece, tenta recortes anteriores do mesmo rastro, que guardam
     * outras poses da mesma visita.
     */
    private fun readIdentity(track: Track): Gallery.Match? {
        val crops = track.withCrops { it.toList() }
        val last = crops.lastOrNull() ?: return null

        var best: Gallery.Match? = null
        if (!last.isRecycled) {
            val match = app.gallery.recognize(app.embedder.embed(last))
            if (match.name != null) return match
            best = match
        }

        for (i in 1..Config.IDENTITY_OLD_CROPS) {
            val index = crops.size - 1 - i * Config.IDENTITY_CROP_STRIDE
            val crop = crops.getOrNull(index) ?: break
            if (crop.isRecycled) continue
            val match = app.gallery.recognize(app.embedder.embed(crop))
            if (match.name != null) return match
        }
        return best
    }

    /** Portão da fase 0: cada rastro identificado conta uma visita. */
    private fun countVisits(tracks: List<Track>) {
        for (track in tracks) {
            if (!track.counted && track.name != null) {
                track.counted = true
                app.stats.recordVisit()
            }
        }
    }

    private fun onBoxTap(box: OverlayView.Box) {
        val track = tracks.firstOrNull { it.id == box.id } ?: return
        if (!track.withCrops { it.isNotEmpty() }) return
        selected = track
        naming.show(app.gallery.cats.map { it.name })
    }

    private fun onName(name: String) {
        val track = selected ?: return
        selected = null
        val wasUnknown = track.name == null
        val added = track.withCrops { crops ->
            val valid = crops.filterNot { it.isRecycled }
            if (valid.isEmpty()) false else {
                app.gallery.addExamples(name, valid)
                true
            }
        }
        if (!added) return
        track.name = name
        track.score = 1f
        track.identity.claim(name)

        if (!track.counted) {
            track.counted = true
            app.stats.recordVisit()
        }
        // Nomear como bloqueada uma gata que o app mostrou como `?` é a abertura
        // indevida que o portão da fase 0 precisa contar: a tampa ficou aberta
        // para ela enquanto o app não sabia quem era.
        val age = SystemClock.elapsedRealtime() - track.firstSeen
        if (Decision.countsFalseOpen(wasUnknown, app.gallery.authorized(name), age, Config.FALSE_OPEN_MS)) {
            app.stats.recordFalseOpen()
        }
    }

    /** O que vale agora: o override do botao, se ativo, ou a decisao automatica. */
    private fun lidShouldOpen(now: Long): Boolean = if (manualUntil > now) manualOpen else lidOpen

    /** Concessão renovada a cada 1 s. Sem concessão, o ESP32 fecha sozinho. */
    private val leaseTick = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            if (manualUntil != 0L && manualUntil <= now) manualUntil = 0L

            val fresh = now - lastFrameAt < Config.FRAME_STALE_MS
            val manual = manualUntil > now
            val want = lidShouldOpen(now) && (manual || fresh)
            when {
                want -> lid.lease(force = manual)
                lastWanted -> lid.close()
            }
            lastWanted = want
            if (!manual) servoButton.setText(if (want) R.string.servo_fechar else R.string.servo_abrir)
            ui.postDelayed(this, Config.LEASE_RENEW_MS)
        }
    }

    /** Bancada: fura o modo virtual e segura a tampa por 60 s, alternando aberta/fechada. */
    private fun toggleServo() {
        val now = SystemClock.elapsedRealtime()
        val open = lidShouldOpen(now)
        manualOpen = !open
        manualUntil = now + Config.MANUAL_MS
        servoButton.setText(if (manualOpen) R.string.servo_fechar else R.string.servo_abrir)
        if (manualOpen) lid.lease(force = true) else lid.close(force = true)
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        cameraExecutor.shutdown()
        // Espera o frame em curso terminar antes de soltar os bitmaps e o detector.
        cameraExecutor.awaitTermination(1, TimeUnit.SECONDS)
        tracker.clear()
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
