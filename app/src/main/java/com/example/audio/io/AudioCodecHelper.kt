package com.example.audio.io

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.audio.dsp.MerduDspEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.roundToInt

data class DecodedAudio(
    val samples: FloatArray,
    val sampleRate: Int,
    val displayTitle: String
)

object AudioCodecHelper {

    suspend fun decodeUriToMonoPcm(
        context: Context,
        uri: Uri,
        targetSampleRate: Int = MerduDspEngine.TARGET_SAMPLE_RATE,
        maxDurationSec: Int = 180
    ): DecodedAudio = withContext(Dispatchers.IO) {
        val displayTitle = queryDisplayName(context, uri)
            ?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() }
            ?: "Audio Impor"

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = format
                    break
                }
            }
            require(audioTrackIndex >= 0 && trackFormat != null) {
                "File tidak mengandung trek audio yang didukung."
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)!!
            val codec = MediaCodec.createDecoderByType(mime)

            var inputSampleRate = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val maxMonoSamples = maxDurationSec * inputSampleRate
            val rawOut = ByteArrayOutputStream(min(maxMonoSamples * 2, 4 * 1024 * 1024))

            try {
                codec.configure(trackFormat, null, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                var sawInputEOS = false
                var sawOutputEOS = false
                var collectedSamples = 0

                while (!sawOutputEOS && collectedSamples < maxMonoSamples * channelCount) {
                    if (!sawInputEOS) {
                        val inIdx = codec.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                sawInputEOS = true
                            } else {
                                codec.queueInputBuffer(
                                    inIdx, 0, sampleSize, extractor.sampleTime, 0
                                )
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                inputSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val chunk = ByteArray(bufferInfo.size)
                                outBuf.get(chunk)
                                rawOut.write(chunk)
                                collectedSamples += bufferInfo.size / 2
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEOS = true
                            }
                        }
                    }
                }
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
            }

            val pcmBytes = rawOut.toByteArray()
            require(pcmBytes.size >= 4) { "Audio kosong atau gagal didekode." }

            val shortBuffer = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val totalShorts = shortBuffer.remaining()
            val frameCount = totalShorts / channelCount.coerceAtLeast(1)
            val monoSource = FloatArray(frameCount)

            for (i in 0 until frameCount) {
                var sum = 0f
                for (ch in 0 until channelCount) {
                    sum += shortBuffer.get() / 32768f
                }
                monoSource[i] = (sum / channelCount.coerceAtLeast(1)).coerceIn(-1f, 1f)
            }

            val resampled = if (inputSampleRate == targetSampleRate) {
                monoSource
            } else {
                resampleLinear(monoSource, inputSampleRate, targetSampleRate)
            }

            DecodedAudio(
                samples = resampled,
                sampleRate = targetSampleRate,
                displayTitle = displayTitle
            )
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun resampleLinear(input: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
        if (input.isEmpty() || srcRate <= 0 || dstRate <= 0) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = ((input.size / ratio).toInt()).coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx0 = pos.toInt().coerceIn(0, input.size - 1)
            val idx1 = min(idx0 + 1, input.size - 1)
            val frac = (pos - idx0).toFloat()
            out[i] = input[idx0] * (1f - frac) + input[idx1] * frac
        }
        return out
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    suspend fun savePcm16(samples: FloatArray, file: File) = withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        DataOutputStream(BufferedOutputStream(FileOutputStream(file))).use { out ->
            val bytes = ByteArray(samples.size * 2)
            var b = 0
            for (s in samples) {
                val pcm = (s.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort().toInt()
                bytes[b++] = (pcm and 0xFF).toByte()
                bytes[b++] = ((pcm shr 8) and 0xFF).toByte()
            }
            out.write(bytes)
        }
    }

    suspend fun loadPcm16(file: File): FloatArray = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext FloatArray(0)
        val byteCount = file.length().toInt()
        val bytes = ByteArray(byteCount)
        DataInputStream(BufferedInputStream(FileInputStream(file))).use { input ->
            input.readFully(bytes)
        }
        val shortBuf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val out = FloatArray(shortBuf.remaining())
        for (i in out.indices) {
            out[i] = (shortBuf.get() / 32768f).coerceIn(-1f, 1f)
        }
        out
    }

    suspend fun exportToMediaStoreMusic(
        context: Context,
        samples: FloatArray,
        sampleRate: Int,
        title: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = title.replace(Regex("[^a-zA-Z0-9_\\- ]"), "").trim().ifEmpty { "Merdu_Audio" }
            val fileName = "${safeName}_${System.currentTimeMillis() % 10000}.wav"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/MerduStudio")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Gagal membuat berkas di folder Musik.")

                resolver.openOutputStream(uri)?.use { stream ->
                    writeWavToStream(samples, sampleRate, stream)
                } ?: error("Gagal menulis data audio.")

                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Music/MerduStudio/$fileName"
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_MUSIC),
                    "MerduStudio"
                ).apply { mkdirs() }
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { stream ->
                    writeWavToStream(samples, sampleRate, stream)
                }
                outFile.absolutePath
            }
        }
    }

    suspend fun prepareShareableWavUri(
        context: Context,
        samples: FloatArray,
        sampleRate: Int,
        title: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = title.replace(Regex("[^a-zA-Z0-9_\\- ]"), "").trim().ifEmpty { "Merdu_Audio" }
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            // Clean up older temp exports
            exportDir.listFiles()?.forEach { it.delete() }
            val outFile = File(exportDir, "${safeName}_merdu.wav")
            FileOutputStream(outFile).use { stream ->
                writeWavToStream(samples, sampleRate, stream)
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
        }
    }

    private fun writeWavToStream(samples: FloatArray, sampleRate: Int, output: OutputStream) {
        val buffered = BufferedOutputStream(output)
        val dataSize = samples.size * 2
        val totalDataLen = dataSize + 36
        val byteRate = sampleRate * 2

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2) // BlockAlign
            putShort(16) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        buffered.write(header.array())

        val chunk = ByteArray(8192)
        var offset = 0
        for (s in samples) {
            val pcm = (s.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort().toInt()
            chunk[offset++] = (pcm and 0xFF).toByte()
            chunk[offset++] = ((pcm shr 8) and 0xFF).toByte()
            if (offset == chunk.size) {
                buffered.write(chunk)
                offset = 0
            }
        }
        if (offset > 0) {
            buffered.write(chunk, 0, offset)
        }
        buffered.flush()
    }
}
