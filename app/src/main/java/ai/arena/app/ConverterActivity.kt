package ai.arena.app

import android.app.Activity
import android.content.Intent
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.Executors

/** A separate, local attachment converter. Output is saved by the user for manual Arena upload. */
class ConverterActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()

    private lateinit var chooseButton: Button
    private lateinit var convertButton: Button
    private lateinit var saveButton: Button
    private lateinit var formatSpinner: Spinner
    private lateinit var inputView: TextView
    private lateinit var statusView: TextView
    private lateinit var progressBar: ProgressBar

    private var inputUri: Uri? = null
    private var inputName = ""
    private var inputSize = 0L
    private var outputFiles: List<File> = emptyList()
    private var converting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTitle("Attachment converter")

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(24))
        }
        content.addView(makeHeading("Attachment converter", 22f))
        content.addView(makeLabel("Input file"))
        chooseButton = Button(this).apply {
            text = "Choose file"
            setOnClickListener { openFilePicker() }
        }
        content.addView(chooseButton)
        inputView = TextView(this).apply {
            text = "No file selected"
            setPadding(0, dp(8), 0, dp(8))
        }
        content.addView(inputView)

        content.addView(makeLabel("Output format"))
        formatSpinner = Spinner(this).apply {
            val adapter = ArrayAdapter(
                this@ConverterActivity,
                android.R.layout.simple_spinner_item,
                listOf("MP4", "GIF"),
            )
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            this.adapter = adapter
        }
        content.addView(formatSpinner)

        content.addView(makeLabel("Large files"))
        content.addView(
            makeLabel(
                "25 MB target. Compression is attempted first; larger results are split into full-duration parts when possible. No frames are intentionally discarded.",
            ),
        )

        convertButton = Button(this).apply {
            text = "Convert"
            setOnClickListener { startConversion() }
        }
        content.addView(convertButton)
        saveButton = Button(this).apply {
            text = "Save output"
            isEnabled = false
            setOnClickListener { openSaveFolder() }
        }
        content.addView(saveButton)
        progressBar = ProgressBar(this).apply {
            visibility = View.GONE
        }
        content.addView(progressBar)
        statusView = TextView(this).apply {
            text = "Choose a file to begin. Converted files are saved to a folder you choose, then selected manually in Arena."
            setPadding(0, dp(16), 0, 0)
        }
        content.addView(statusView)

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
    }

    @Suppress("DEPRECATION")
    private fun openFilePicker() {
        if (converting) return
        startActivityForResult(
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            },
            REQUEST_INPUT,
        )
    }

    @Suppress("DEPRECATION")
    private fun openSaveFolder() {
        if (converting || outputFiles.isEmpty()) return
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQUEST_SAVE_FOLDER)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        when (requestCode) {
            REQUEST_INPUT -> data?.data?.let { selectInput(it) }
            REQUEST_SAVE_FOLDER -> data?.data?.let { saveToFolder(it) }
        }
    }

    private fun selectInput(uri: Uri) {
        inputUri = uri
        inputName = queryValue(uri, OpenableColumns.DISPLAY_NAME) ?: "selected file"
        inputSize = queryValue(uri, OpenableColumns.SIZE)?.toLongOrNull() ?: 0L
        inputView.text = "$inputName\n${formatBytes(inputSize)}"
        outputFiles = emptyList()
        saveButton.isEnabled = false
        statusView.text = "Ready to convert. Choose MP4 or GIF."
    }

    private fun startConversion() {
        val uri = inputUri
        if (uri == null) {
            statusView.text = "Choose a file first."
            return
        }
        if (converting) return
        val format = if (formatSpinner.selectedItemPosition == 1) OutputFormat.GIF else OutputFormat.MP4
        converting = true
        outputFiles = emptyList()
        chooseButton.isEnabled = false
        formatSpinner.isEnabled = false
        convertButton.isEnabled = false
        saveButton.isEnabled = false
        progressBar.visibility = View.VISIBLE
        statusView.text = "Reading and converting $inputName…"

        executor.execute {
            try {
                val result = convert(uri, format)
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        outputFiles = result.files
                        converting = false
                        chooseButton.isEnabled = true
                        formatSpinner.isEnabled = true
                        convertButton.isEnabled = true
                        saveButton.isEnabled = result.files.isNotEmpty()
                        progressBar.visibility = View.GONE
                        statusView.text = result.message
                    }
                }
            } catch (error: Exception) {
                showConversionError(error)
            } catch (error: LinkageError) {
                showConversionError(error)
            }
        }
    }

    private fun showConversionError(error: Throwable) {
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                converting = false
                chooseButton.isEnabled = true
                formatSpinner.isEnabled = true
                convertButton.isEnabled = true
                saveButton.isEnabled = outputFiles.isNotEmpty()
                progressBar.visibility = View.GONE
                statusView.text = "This file could not be converted on this device. Try another file or output format. ${error.message ?: ""}"
            }
        }
    }

    private fun convert(uri: Uri, format: OutputFormat): ConversionResult {
        val workDir = File(filesDir, "converter_${System.currentTimeMillis()}_${System.nanoTime()}")
        if (!workDir.exists() && !workDir.mkdirs()) {
            throw IOException("Could not create converter storage")
        }
        val input = File(workDir, "input.bin")
        val source = contentResolver.openInputStream(uri)
            ?: throw IOException("Could not read the selected file")
        source.use { inputStream ->
            input.outputStream().use { outputStream -> inputStream.copyTo(outputStream) }
        }
        if (input.length() == 0L) throw IOException("The selected file is empty")

        val mime = contentResolver.getType(uri)
        val alreadySupported = input.length() <= MAX_BYTES && when (format) {
            OutputFormat.MP4 -> mime == "video/mp4"
            OutputFormat.GIF -> mime == "image/gif"
        }
        val baseName = "arena_${System.currentTimeMillis()}"
        if (alreadySupported) {
            val directOutput = File(workDir, "$baseName.${format.extension}")
            input.copyTo(directOutput)
            return ConversionResult(
                listOf(directOutput),
                "Already ${format.label} and under 25 MB. Save the file and select it in Arena.",
            )
        }

        val output = File(workDir, "$baseName.${format.extension}")
        executeFfmpeg(input, output, format)
        if (!output.exists() || output.length() == 0L) {
            throw IOException("Conversion did not produce a file")
        }
        if (output.length() <= MAX_BYTES) {
            return ConversionResult(
                listOf(output),
                "Converted to ${format.label}. Size: ${formatBytes(output.length())}. Save the file and select it in Arena.",
            )
        }

        val duration = durationSeconds(input)
        if (duration > 0.0) {
            try {
                val parts = splitInput(input, workDir, baseName, format, duration, output.length())
                if (parts.isNotEmpty()) {
                    output.delete()
                    return ConversionResult(parts, partsMessage(parts))
                }
            } catch (_: Exception) {
                // Keep the compressed output if splitting is not supported.
            }
        }
        return ConversionResult(
            listOf(output),
            "Converted to ${format.label}, but the result is ${formatBytes(output.length())}. No content was removed. Save the file or try another format.",
        )
    }

    private fun executeFfmpeg(
        input: File,
        output: File,
        format: OutputFormat,
        startSeconds: Double? = null,
        durationSeconds: Double? = null,
    ) {
        val seek = startSeconds?.let { " -ss ${seconds(it)}" } ?: ""
        val length = durationSeconds?.let { " -t ${seconds(it)}" } ?: ""
        val inputArg = quote(input.absolutePath)
        val outputArg = quote(output.absolutePath)
        val command = when (format) {
            OutputFormat.MP4 ->
                "ffmpeg -y$seek -i $inputArg$length -c:v libx264 -preset veryfast -crf 26 -c:a aac -b:a 128k -movflags +faststart $outputArg"
            OutputFormat.GIF ->
                "ffmpeg -y$seek -i $inputArg$length -vf \"fps=6,scale=360:-2:flags=lanczos\" -loop 0 $outputArg"
        }
        var session = FFmpegKit.execute(command)
        if (!ReturnCode.isSuccess(session.getReturnCode()) && format == OutputFormat.MP4) {
            // Some devices/packages do not include libx264; MPEG-4 MP4 is a fallback.
            val fallback = "ffmpeg -y$seek -i $inputArg$length -c:v mpeg4 -q:v 5 -c:a aac -b:a 128k -movflags +faststart $outputArg"
            session = FFmpegKit.execute(fallback)
        }
        if (!ReturnCode.isSuccess(session.getReturnCode())) {
            throw IOException("Unsupported file format or codec")
        }
    }

    private fun splitInput(
        input: File,
        workDir: File,
        baseName: String,
        format: OutputFormat,
        duration: Double,
        estimatedSize: Long,
    ): List<File> {
        val count = if (estimatedSize > HUNDRED_MB) 5 else 4
        val segmentDuration = duration / count
        val parts = mutableListOf<File>()
        var currentPart: File? = null
        try {
            for (index in 0 until count) {
                val name = String.format(
                    Locale.ROOT,
                    "%s_part_%02d.%s",
                    baseName,
                    index + 1,
                    format.extension,
                )
                val part = File(workDir, name)
                currentPart = part
                executeFfmpeg(
                    input,
                    part,
                    format,
                    duration * index / count,
                    segmentDuration,
                )
                if (!part.exists() || part.length() == 0L) {
                    throw IOException("Could not create video part")
                }
                parts.add(part)
            }
        } catch (error: Exception) {
            currentPart?.delete()
            parts.forEach { it.delete() }
            throw error
        }
        return parts
    }

    private fun durationSeconds(file: File): Double {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.div(1000.0)
                ?: 0.0
        } catch (_: Exception) {
            0.0
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
                // Ignore release failures on device-specific media providers.
            }
        }
    }

    private fun partsMessage(parts: List<File>): String {
        val sizes = parts.joinToString(", ") { formatBytes(it.length()) }
        val oversized = parts.any { it.length() > MAX_BYTES }
        val warning = if (oversized) " Some parts still exceed 25 MB." else ""
        return "Created ${parts.size} full-duration parts: $sizes.$warning Save them and select them manually in Arena."
    }

    private fun saveToFolder(treeUri: Uri) {
        if (converting || outputFiles.isEmpty()) return
        try {
            contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: Exception) {
            // The current grant is sufficient for this immediate save.
        }
        val files = outputFiles
        progressBar.visibility = View.VISIBLE
        saveButton.isEnabled = false
        statusView.text = "Saving ${files.size} file(s) to the selected folder…"
        executor.execute {
            try {
                var saved = 0
                for (file in files) {
                    val mime = if (file.extension.equals("gif", ignoreCase = true)) {
                        "image/gif"
                    } else {
                        "video/mp4"
                    }
                    val document = DocumentsContract.createDocument(
                        contentResolver,
                        treeUri,
                        mime,
                        file.name,
                    ) ?: throw IOException("Could not create output document")
                    val output = contentResolver.openOutputStream(document, "w")
                        ?: throw IOException("Could not open output document")
                    output.use { outputStream ->
                        file.inputStream().use { inputStream -> inputStream.copyTo(outputStream) }
                    }
                    saved++
                }
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        progressBar.visibility = View.GONE
                        saveButton.isEnabled = true
                        statusView.text = "Saved $saved file(s) to the selected folder. You can now select them manually in Arena."
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        progressBar.visibility = View.GONE
                        saveButton.isEnabled = true
                        statusView.text = "Could not save all files: ${error.message ?: "unknown error"}"
                    }
                }
            }
        }
    }

    private fun queryValue(uri: Uri, column: String): String? {
        var cursor: Cursor? = contentResolver.query(uri, arrayOf(column), null, null, null)
        return try {
            if (cursor != null && cursor.moveToFirst()) cursor.getString(0) else null
        } catch (_: Exception) {
            null
        } finally {
            cursor?.close()
            cursor = null
        }
    }

    private fun quote(path: String): String = "\"${path.replace("\"", "\\\"")}\""

    private fun seconds(value: Double): String = String.format(Locale.ROOT, "%.3f", value)

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "unknown size"
        val units = arrayOf("B", "KB", "MB", "GB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        return String.format(Locale.ROOT, "%.1f %s", value, units[unit])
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

    private fun dp(value: Int): Int =
        Math.round(value * resources.displayMetrics.density)

    override fun onDestroy() {
        if (converting) {
            try {
                FFmpegKit.cancel()
            } catch (_: Throwable) {
                // Native cleanup must not crash activity destruction.
            }
        }
        executor.shutdownNow()
        super.onDestroy()
    }

    private enum class OutputFormat(val extension: String, val label: String) {
        MP4("mp4", "MP4"),
        GIF("gif", "GIF"),
    }

    private data class ConversionResult(val files: List<File>, val message: String)

    companion object {
        private const val REQUEST_INPUT = 2001
        private const val REQUEST_SAVE_FOLDER = 2002
        private const val MAX_BYTES = 25L * 1024L * 1024L
        private const val HUNDRED_MB = 100L * 1024L * 1024L
    }
}
