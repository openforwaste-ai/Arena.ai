package ai.arena.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/** Native settings screen for Arena background themes. */
class SettingsActivity : Activity() {
    private var selectedMode = ThemePreferences.MODE_CURRENT
    private var selectedColor = Color.WHITE
    private var updatingControls = false

    private val modeButtons = mutableListOf<RadioButton>()
    private lateinit var customSection: LinearLayout
    private lateinit var preview: TextView
    private lateinit var hexInput: EditText
    private lateinit var redSlider: SeekBar
    private lateinit var greenSlider: SeekBar
    private lateinit var blueSlider: SeekBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTitle("Settings")
        selectedMode = ThemePreferences.mode(this)
        selectedColor = ThemePreferences.customColor(this)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(24))
        }
        content.addView(makeHeading("Settings", 24f))
        content.addView(makeLabel("Themes"))

        val modes = ThemePreferences.MODES
        val labels = listOf("Current web", "System", "Light", "Dark", "Custom")
        val group = RadioGroup(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        modes.forEachIndexed { index, mode ->
            val button = RadioButton(this).apply {
                id = View.generateViewId()
                text = labels[index]
                tag = mode
                setPadding(0, dp(8), 0, dp(8))
            }
            modeButtons.add(button)
            group.addView(button)
        }
        val initialIndex = modes.indexOf(selectedMode).let { if (it < 0) 0 else it }
        group.check(modeButtons[initialIndex].id)
        group.setOnCheckedChangeListener { _, checkedId ->
            val checked = modeButtons.firstOrNull { it.id == checkedId }
            if (checked != null) {
                selectedMode = checked.tag as String
                updateCustomSection()
            }
        }
        content.addView(group)

        customSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        buildCustomSection(customSection)
        content.addView(customSection)

        content.addView(makeLabel("Tools"))
        val converterButton = Button(this).apply {
            text = "Attachment converter"
            setOnClickListener {
                // Resolve the optional converter only when the user opens it.
                startActivity(
                    Intent().setClassName(
                        this@SettingsActivity,
                        "ai.arena.app.ConverterActivity",
                    ),
                )
            }
        }
        content.addView(converterButton)

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(24), 0, 0)
        }
        val cancel = Button(this).apply {
            text = "Cancel"
            setOnClickListener {
                setResult(RESULT_CANCELED)
                finish()
            }
        }
        val done = Button(this).apply {
            text = "Done"
            setOnClickListener { saveAndFinish() }
        }
        actions.addView(cancel)
        actions.addView(done)
        content.addView(actions)

        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            addView(
                content,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        setContentView(scrollView)
        updateCustomSection()
        updateControls()
    }

    private fun buildCustomSection(parent: LinearLayout) {
        parent.addView(makeLabel("Custom background colour"))
        preview = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(56),
            )
        }
        parent.addView(preview)

        parent.addView(makeLabel("Hex colour"))
        hexInput = EditText(this).apply {
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            hint = "#RRGGBB"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        parent.addView(hexInput)

        parent.addView(makeLabel("Custom RGB"))
        redSlider = addChannel(parent, "Red", 0)
        greenSlider = addChannel(parent, "Green", 1)
        blueSlider = addChannel(parent, "Blue", 2)

        parent.addView(makeLabel("Presets"))
        parent.addView(createPresetGrid())
    }

    private fun addChannel(parent: LinearLayout, label: String, channel: Int): SeekBar {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val labelView = TextView(this).apply {
            text = label
            layoutParams = LinearLayout.LayoutParams(
                dp(64),
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        val slider = SeekBar(this).apply {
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
        val grid = GridLayout(this).apply {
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
            val swatch = View(this).apply {
                contentDescription = ThemePreferences.formatHex(color)
                isClickable = true
                isFocusable = true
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

    private fun updateCustomSection() {
        if (::customSection.isInitialized) {
            customSection.visibility = if (selectedMode == ThemePreferences.MODE_CUSTOM) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
    }

    private fun updateControls() {
        if (!::preview.isInitialized || !::hexInput.isInitialized ||
            !::redSlider.isInitialized || !::greenSlider.isInitialized || !::blueSlider.isInitialized
        ) {
            return
        }
        updatingControls = true
        try {
            redSlider.progress = Color.red(selectedColor)
            greenSlider.progress = Color.green(selectedColor)
            blueSlider.progress = Color.blue(selectedColor)
            preview.setBackgroundColor(selectedColor)
            preview.setTextColor(contrastColor(selectedColor))
            preview.text = ThemePreferences.formatHex(selectedColor)
            hexInput.setText(ThemePreferences.formatHex(selectedColor))
            hexInput.setSelection(hexInput.text.length)
            hexInput.error = null
        } finally {
            updatingControls = false
        }
    }

    private fun saveAndFinish() {
        if (selectedMode == ThemePreferences.MODE_CUSTOM) {
            val parsed = ThemePreferences.parseHex(hexInput.text.toString())
            if (parsed == null) {
                hexInput.error = "Use a colour in #RRGGBB format"
                return
            }
            selectedColor = parsed
        }
        ThemePreferences.save(this, selectedMode, selectedColor)
        setResult(RESULT_OK)
        finish()
    }

    private fun makeHeading(text: String, size: Float): TextView = TextView(this).apply {
        this.text = text
        textSize = size
        setPadding(0, dp(8), 0, dp(16))
    }

    private fun makeLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 16f
        setPadding(0, dp(16), 0, dp(8))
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
        Math.round(value * resources.displayMetrics.density)
}
