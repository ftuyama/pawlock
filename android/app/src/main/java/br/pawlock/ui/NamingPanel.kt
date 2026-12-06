package br.pawlock.ui

import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import br.pawlock.R

/** Painel "Quem é?": chips com os nomes que já existem e opção de criar um novo. */
class NamingPanel(
    private val view: View,
    private val onConfirmed: (String) -> Unit,
    private val onCancel: () -> Unit,
) {

    private val chips: LinearLayout = view.findViewById(R.id.chips)
    private val newRow: View = view.findViewById(R.id.new_row)
    private val input: EditText = view.findViewById(R.id.input)

    init {
        view.visibility = View.GONE
        view.findViewById<Button>(R.id.cancel).setOnClickListener {
            hide()
            onCancel()
        }
        view.findViewById<Button>(R.id.create).setOnClickListener {
            val name = input.text.toString().trim()
            if (name.isNotEmpty()) {
                input.setText("")
                hide()
                onConfirmed(name)
            }
        }
    }

    fun show(names: List<String>) {
        chips.removeAllViews()
        names.forEach { chips.addView(chip(it)) }
        chips.addView(
            chip("+ nova") {
                newRow.visibility = View.VISIBLE
                input.requestFocus()
                keyboard().showSoftInput(input, 0)
            },
        )
        newRow.visibility = View.GONE
        view.visibility = View.VISIBLE
    }

    fun hide() {
        keyboard().hideSoftInputFromWindow(view.windowToken, 0)
        view.visibility = View.GONE
    }

    private fun chip(text: String, extra: (() -> Unit)? = null) = Button(view.context).apply {
        this.text = text
        isAllCaps = false
        setOnClickListener {
            if (extra != null) {
                extra()
            } else {
                hide()
                onConfirmed(text)
            }
        }
    }

    private fun keyboard() = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
}
