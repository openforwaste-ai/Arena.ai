package ai.arena.app

import android.app.AlertDialog
import android.content.Context
import android.content.DialogInterface
import android.graphics.Color
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import java.util.Locale

/** A small, dependency-free colour picker with presets, RGB sliders, and hex input. */
internal class ColorPickerDialog(
    private val context: Context,
    initialColor: Int,
    private val onApply: (Int) -> Unit,
    private val onReset: () -> Unit,
) {
    private var selectedColor = Color.rgb(
        Color.red(initialColor),
        Color.green(initialColor),
        Color.blue(initialColor),
    )
    private var updatingControls = false

    private lateinit var preview: TextView
    private lateinit var hexInput: EditText
    private lateinit var redSlider: SeekBar
    private lateinit var greenSlider: SeekBar
    private lateinit var blueSlider: SeekBar

    fun show() {
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(4), dp(20), dp(8))
        }

        addLabel(content, "Preview")
        preview = TextView(context).apply {
            gravity = Gravity.CENTER
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(56),
            )
        }
        content.addView(preview)

        addLabel(content, "Hex colour")
        hexInput = EditText(context).apply {
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            hint = "#RRGGBB"
            setText(formatHex(selectedColor))
            setSelection(text.length)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (updatingControls) return
                    val color = parseHex(s?.toString().orEmpty())
                    if (color == null) {
                        hexInput.error = "Use a colour in #RRGGBB format"
                    } else {
                        selectedColor = color
                        updateControls(updateHex = false)
                    }
                }

                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        content.addView(hexInput)

        addLabel(content, "Custom RGB")
        redSlider = addChannel(content, "Red", 0)
        greenSlider = addChannel(content, "Green", 1)
        blueSlider = addChannel(content, "Blue", 2)

        addLabel(content, "Presets")
        content.addView(createPresetGrid())
        updateControls()

        val scrollView = ScrollView(context).apply {
            isFillViewport = true
            addView(
                content,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }

        val dialog = AlertDialog.Builder(context)
            .setTitle("Background colour")
            .setView(scrollView)
            .setPositiveButton("Apply", null)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Reset", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val color = parseHex(hexInput.text.toString())
                if (color == null) {
                    hexInput.error = "Use a colour in #RRGGBB format"
                } else {
                    onApply(color)
                    dialog.dismiss()
                }
            }
            dialog.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener {
                onReset()
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun addLabel(parent: LinearLayout, text: String) {
        val label = TextView(context).apply {
            this.text = text
            textSize = 14f
            setPadding(0, dp(12), 0, dp(4))
        }
        parent.addView(label)
    }

    private fun addChannel(parent: LinearLayout, label: String, channel: Int): SeekBar {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val labelView = TextView(context).apply {
            text = label
            layoutParams = LinearLayout.LayoutParams(
                dp(64),
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        val slider = SeekBar(context).apply {
            max = 255
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f,
            )
        }
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser || updatingControls) return
                val channels = intArrayOf(
                    Color.red(selectedColor),
                    Color.green(selectedColor),
                    Color.blue(selectedColor),
                )
                channels[channel] = progress
                selectedColor = Color.rgb(channels[0], channels[1], channels[2])
                updateControls()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        row.addView(labelView)
        row.addView(slider)
        parent.addView(row)
        return slider
    }

    private fun createPresetGrid(): GridLayout {
        val grid = GridLayout(context).apply {
            columnCount = 6
        }
        val colors = listOf(
            Color.BLACK,
            Color.rgb(17, 24, 39),
            Color.rgb(30, 41, 59),
            Color.rgb(55, 65, 81),
            Color.DKGRAY,
            Color.LTGRAY,
            Color.WHITE,
            Color.rgb(239, 246, 255),
            Color.rgb(30, 64, 175),
            Color.rgb(76, 29, 149),
            Color.rgb(6, 95, 70),
            Color.rgb(127, 29, 29),
        )
        for (color in colors) {
            val swatch = Button(context).apply {
                text = ""
                contentDescription = formatHex(color)
                minimumWidth = 0
                minimumHeight = 0
                setPadding(0, 0, 0, 0)
                setBackgroundColor(color)
                setOnClickListener {
                    selectedColor = color
                    updateControls()
                }
            }
            val params = GridLayout.LayoutParams()
            params.width = dp(36)
            params.height = dp(36)
            params.setMargins(dp(3), dp(3), dp(3), dp(3))
            swatch.layoutParams = params
            grid.addView(swatch)
        }
        return grid
    }

    private fun updateControls(updateHex: Boolean = true) {
        updatingControls = true
        try {
            redSlider.progress = Color.red(selectedColor)
            greenSlider.progress = Color.green(selectedColor)
            blueSlider.progress = Color.blue(selectedColor)
            preview.setBackgroundColor(selectedColor)
            preview.setTextColor(contrastColor(selectedColor))
            preview.text = formatHex(selectedColor)
            if (updateHex) {
                hexInput.setText(formatHex(selectedColor))
                hexInput.setSelection(hexInput.text.length)
            }
            hexInput.error = null
        } finally {
            updatingControls = false
        }
    }

    private fun contrastColor(color: Int): Int {
        val luminance = (
            0.299 * Color.red(color) +
                0.587 * Color.green(color) +
                0.114 * Color.blue(color)
            ) / 255.0
        return if (luminance < 0.5) Color.WHITE else Color.BLACK
    }

    private fun dp(value: Int): Int =
        Math.round(value * context.resources.displayMetrics.density)

    companion object {
        private fun formatHex(color: Int): String =
            String.format(Locale.ROOT, "#%06X", color and 0xFFFFFF)

        private fun parseHex(value: String): Int? {
            val hex = value.trim().removePrefix("#")
            if (hex.length != 6 || hex.any {
                    it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F'
                }
            ) {
                return null
            }
            return try {
                val rgb = hex.toInt(16)
                Color.rgb((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
            } catch (_: NumberFormatException) {
                null
            }
        }
    }
}
