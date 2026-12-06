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
        summary.text = "${cats.size} gatas · ${cats.sumOf { it.examples.size }} exemplos · $ratio% abriria p/ errada"

        if (cats.isEmpty()) {
            rows.addView(TextView(this).apply {
                text = "nenhuma gata nomeada ainda"
                setTextColor(0xFFAAAAAA.toInt())
            })
            return
        }

        cats.forEach { cat ->
            rows.addView(row(cat))
            rows.addView(thumbnails(cat))
        }
    }

    private fun row(cat: Gallery.Cat) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(12), 0, dp(4))

        addView(TextView(context).apply {
            text = cat.name
            textSize = 18f
            setTextColor(0xFFFFFFFF.toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        addView(TextView(context).apply {
            text = "${cat.examples.size} · pode abrir"
            textSize = 13f
            setTextColor(0xFFAAAAAA.toInt())
        })

        addView(Switch(context).apply {
            isChecked = cat.authorized
            setOnCheckedChangeListener { _, on -> app.gallery.setAuthorized(cat.name, on) }
        })

        addView(Button(context).apply {
            text = getString(R.string.apagar)
            isAllCaps = false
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
                    layoutParams = LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(4) }
                })
            }

        return HorizontalScrollView(this).apply { addView(strip) }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
}
