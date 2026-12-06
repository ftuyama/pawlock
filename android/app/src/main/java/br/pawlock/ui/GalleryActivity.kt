package br.pawlock.ui

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.activity.ComponentActivity
import br.pawlock.Config
import br.pawlock.PawlockApp
import br.pawlock.R
import br.pawlock.data.Gallery
import kotlin.math.roundToInt

/** Lista das gatas: autorizar, ver exemplos, apagar. */
class GalleryActivity : ComponentActivity() {

    private val app get() = application as PawlockApp
    private lateinit var rows: LinearLayout
    private lateinit var summary: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gallery)
        if (Config.KIOSK) enterKiosk()
        rows = findViewById(R.id.rows)
        summary = findViewById(R.id.summary)
        findViewById<Button>(R.id.back).setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        rows.removeAllViews()
        val cats = app.gallery.cats
        val ratio = (app.stats.ratio * 100).roundToInt()
        val plural = if (cats.size == 1) "gata" else "gatas"
        summary.text = "${cats.size} $plural · ${cats.sumOf { it.examples.size }} exemplos · $ratio% abriria p/ errada"

        if (cats.isEmpty()) {
            rows.addView(TextView(this).apply {
                text = "nenhuma gata nomeada ainda"
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(0xFF9AA0A6.toInt())
                setPadding(0, dp(40), 0, 0)
            })
            return
        }

        cats.forEach { rows.addView(card(it)) }
    }

    private fun card(cat: Gallery.Cat) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = getDrawable(R.drawable.bg_card)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { bottomMargin = dp(12) }

        addView(header(cat))
        if (cat.examples.isNotEmpty()) {
            addView(thumbnails(cat).apply { setPadding(0, dp(12), 0, 0) })
        }
    }

    private fun header(cat: Gallery.Cat) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL

        val status = TextView(context).apply {
            text = label(cat.examples.size, cat.authorized)
            textSize = 12f
            setTextColor(0xFF9AA0A6.toInt())
            setPadding(0, dp(2), 0, 0)
        }

        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

            addView(TextView(context).apply {
                text = cat.name
                textSize = 20f
                setTextColor(0xFFFFFFFF.toInt())
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            addView(status)
        })

        addView(Switch(context).apply {
            isChecked = cat.authorized
            setOnCheckedChangeListener { _, on ->
                app.gallery.setAuthorized(cat.name, on)
                status.text = label(cat.examples.size, on)
            }
        })

        addView(Button(context).apply {
            text = getString(R.string.apagar)
            isAllCaps = false
            textSize = 13f
            minHeight = 0
            minWidth = 0
            setTextColor(0xFFFF5252.toInt())
            setBackgroundResource(R.drawable.bg_ghost)
            setPadding(dp(10), 0, dp(10), 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { marginStart = dp(4) }
            setOnClickListener {
                app.gallery.remove(cat.name)
                render()
            }
        })
    }

    /** Os exemplos salvos, até 12 na tira. */
    private fun thumbnails(cat: Gallery.Cat): View {
        val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        cat.dir.listFiles { file -> file.name.endsWith(".jpg") }
            ?.take(12)
            ?.forEach { file ->
                strip.addView(ImageView(this@GalleryActivity).apply {
                    setImageBitmap(BitmapFactory.decodeFile(file.path))
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = getDrawable(R.drawable.bg_thumb)
                    clipToOutline = true
                    layoutParams = LinearLayout.LayoutParams(dp(60), dp(60)).apply { marginEnd = dp(6) }
                })
            }

        return HorizontalScrollView(this).apply { addView(strip) }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private fun label(examples: Int, authorized: Boolean) =
        "$examples ${if (examples == 1) "exemplo" else "exemplos"} · ${if (authorized) "abre" else "não abre"}"
}
