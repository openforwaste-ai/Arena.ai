package ai.arena.app

import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File
import java.io.IOException
import java.util.Locale

/** Native conversion calls are isolated so they are loaded only by the converter screen. */
internal object FfmpegConverter {
    fun execute(
        input: File,
        output: File,
        format: String,
        startSeconds: Double? = null,
        durationSeconds: Double? = null,
    ) {
        val isGif = format.equals("gif", ignoreCase = true)
        val seek = startSeconds?.let { " -ss ${seconds(it)}" } ?: ""
        val length = durationSeconds?.let { " -t ${seconds(it)}" } ?: ""
        val inputArg = quote(input.absolutePath)
        val outputArg = quote(output.absolutePath)
        val command = if (isGif) {
            "ffmpeg -y$seek -i $inputArg$length -vf \"fps=6,scale=360:-2:flags=lanczos\" -loop 0 $outputArg"
        } else {
            "ffmpeg -y$seek -i $inputArg$length -c:v libx264 -preset veryfast -crf 26 -c:a aac -b:a 128k -movflags +faststart $outputArg"
        }
        var session = FFmpegKit.execute(command)
        if (!ReturnCode.isSuccess(session.getReturnCode()) && !isGif) {
            // Some packages do not include libx264; MPEG-4 MP4 is a fallback.
            val fallback = "ffmpeg -y$seek -i $inputArg$length -c:v mpeg4 -q:v 5 -c:a aac -b:a 128k -movflags +faststart $outputArg"
            session = FFmpegKit.execute(fallback)
        }
        if (!ReturnCode.isSuccess(session.getReturnCode())) {
            throw IOException("Unsupported file format or codec")
        }
    }

    fun cancel() {
        FFmpegKit.cancel()
    }

    private fun quote(path: String): String = "\"${path.replace("\"", "\\\"")}\""

    private fun seconds(value: Double): String = String.format(Locale.ROOT, "%.3f", value)
}
