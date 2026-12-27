package com.example.live

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Handles bidirectional PCM16 audio I/O for Gemini Live API:
 * - Capture: 16kHz mono PCM16 via AudioRecord with AEC/NS when available
 * - Playback: 24kHz mono PCM16 via AudioTrack with instant flush on barge-in
 */
class AudioIoManager(
    private val onMicChunk: (ByteArray) -> Unit,
    private val onMicLevel: (Float) -> Unit,
    private val onSpeakerLevel: (Float) -> Unit,
    private val onSpeakingStateChanged: (Boolean) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null

    private var playbackChannel = Channel<ByteArray>(capacity = 128)
    @Volatile
    private var muted = false
    @Volatile
    private var isCapturing = false

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        if (isMuted) {
            onMicLevel(0f)
        }
    }

    @SuppressLint("MissingPermission")
    fun startCapture(): Result<Unit> {
        if (isCapturing) return Result.success(Unit)
        return try {
            val minBuf = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf == AudioRecord.ERROR || minBuf == AudioRecord.ERROR_BAD_VALUE) {
                return Result.failure(IllegalStateException("Invalid AudioRecord buffer size"))
            }
            val bufferSize = maxOf(minBuf * 2, CHUNK_BYTES * 2)
            val record = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                return Result.failure(IllegalStateException("AudioRecord failed to initialize"))
            }

            // Enable hardware acoustic echo cancellation and noise suppression if supported
            val sessionId = record.audioSessionId
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
            }

            audioRecord = record
            isCapturing = true
            record.startRecording()

            captureJob = scope.launch {
                val buffer = ByteArray(CHUNK_BYTES)
                while (isActive && isCapturing) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        if (muted) {
                            onMicLevel(0f)
                        } else {
                            val chunk = buffer.copyOf(read)
                            onMicLevel(computeRmsLevel(chunk))
                            onMicChunk(chunk)
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            isCapturing = false
            Result.failure(t)
        }
    }

    fun startPlayback() {
        if (playbackJob?.isActive == true) return
        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(OUTPUT_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()
        playbackChannel = Channel(capacity = 256)

        playbackJob = scope.launch {
            var speaking = false
            for (pcm in playbackChannel) {
                if (!speaking) {
                    speaking = true
                    onSpeakingStateChanged(true)
                }
                onSpeakerLevel(computeRmsLevel(pcm))
                track.write(pcm, 0, pcm.size)
                if (playbackChannel.isEmpty) {
                    onSpeakerLevel(0f)
                    speaking = false
                    onSpeakingStateChanged(false)
                }
            }
            onSpeakerLevel(0f)
            onSpeakingStateChanged(false)
        }
    }

    fun enqueueAudio(pcm24k: ByteArray) {
        playbackChannel.trySend(pcm24k)
    }

    fun interruptPlayback() {
        // Drain pending chunks immediately for snappy barge-in
        while (playbackChannel.tryReceive().isSuccess) {
            // drain
        }
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.play()
        } catch (_: Exception) {
        }
        onSpeakerLevel(0f)
        onSpeakingStateChanged(false)
    }

    fun stopAll() {
        isCapturing = false
        captureJob?.cancel()
        captureJob = null

        try {
            echoCanceler?.release()
            echoCanceler = null
            noiseSuppressor?.release()
            noiseSuppressor = null
        } catch (_: Exception) {
        }

        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null

        playbackChannel.close()
        playbackJob?.cancel()
        playbackJob = null
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null

        onMicLevel(0f)
        onSpeakerLevel(0f)
        onSpeakingStateChanged(false)
    }

    private fun computeRmsLevel(pcm16: ByteArray): Float {
        if (pcm16.size < 2) return 0f
        var sumSq = 0.0
        val sampleCount = pcm16.size / 2
        var i = 0
        while (i + 1 < pcm16.size) {
            val lo = pcm16[i].toInt() and 0xFF
            val hi = pcm16[i + 1].toInt()
            val sample = (hi shl 8) or lo
            val normalized = sample / 32768.0
            sumSq += normalized * normalized
            i += 2
        }
        val rms = sqrt(sumSq / sampleCount).toFloat()
        // Boost quiet speech for responsive visual meters
        return min(1f, rms * 3.8f)
    }

    companion object {
        const val INPUT_SAMPLE_RATE = 16000
        const val OUTPUT_SAMPLE_RATE = 24000
        // ~100ms chunks of 16kHz PCM16 mono = 3200 bytes
        const val CHUNK_BYTES = 3200
    }
}
