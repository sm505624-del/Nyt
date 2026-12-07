package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageFormat
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import androidx.core.content.FileProvider
import com.example.engine.SceneRenderer
import com.example.model.CartoonProjectData
import com.example.model.ExportResolution
import com.example.model.ExportScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

data class VideoExportRequest(
    val project: CartoonProjectData,
    val resolution: ExportResolution,
    val fps: Int = 30,
    val durationSec: Float,
    val scope: ExportScope,
    val currentTimeSec: Float
)

data class VideoExportProgress(
    val currentFrame: Int,
    val totalFrames: Int,
    val progress: Float,
    val statusText: String
)

data class VideoExportResult(
    val file: File,
    val shareUri: Uri,
    val galleryUri: Uri?,
    val width: Int,
    val height: Int,
    val fps: Int,
    val durationSec: Float,
    val fileSizeBytes: Long
)

object VideoExportEngine {

    suspend fun exportToMp4(
        context: Context,
        request: VideoExportRequest,
        bitmapLoader: (String) -> Bitmap?,
        onProgress: (VideoExportProgress) -> Unit
    ): VideoExportResult {
        val singleThreadDispatcher = Executors.newSingleThreadExecutor { r ->
            Thread(r, "CartoonVideoEncoder").apply { isDaemon = true }
        }.asCoroutineDispatcher()

        return try {
            withContext(singleThreadDispatcher) {
                exportInternal(context, request, bitmapLoader, onProgress)
            }
        } finally {
            singleThreadDispatcher.close()
        }
    }

    private suspend fun exportInternal(
        context: Context,
        request: VideoExportRequest,
        bitmapLoader: (String) -> Bitmap?,
        onProgress: (VideoExportProgress) -> Unit
    ): VideoExportResult {
        val width = request.resolution.width
        val height = request.resolution.height
        val fps = request.fps.coerceIn(15, 60)
        val duration = request.durationSec.coerceIn(1.0f, 120.0f)
        val totalFrames = (duration * fps).roundToInt().coerceAtLeast(1)

        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeName = request.project.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "cartoon" }
        val outFile = File(exportsDir, "${safeName}_${height}p_${System.currentTimeMillis()}.mp4")
        if (outFile.exists()) outFile.delete()

        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBitmap)

        try {
            onProgress(VideoExportProgress(0, totalFrames, 0f, "Initializing H.264 encoder (${width}x${height})..."))
            var eglError: Throwable? = null
            try {
                encodeWithEglSurface(
                    outFile = outFile,
                    width = width,
                    height = height,
                    bitrate = request.resolution.bitrate,
                    fps = fps,
                    totalFrames = totalFrames,
                    renderFrame = { frameIndex ->
                        coroutineContext.ensureActive()
                        val t = if (request.scope == ExportScope.TIMELINE) {
                            frameIndex.toFloat() / fps.toFloat()
                        } else {
                            request.currentTimeSec + (frameIndex.toFloat() / fps.toFloat())
                        }
                        SceneRenderer.drawScene(
                            canvas = frameCanvas,
                            width = width,
                            height = height,
                            project = request.project,
                            timeSec = t,
                            isPlaying = true,
                            useTimeline = request.scope == ExportScope.TIMELINE,
                            bitmapLoader = bitmapLoader
                        )
                        frameBitmap
                    },
                    onProgress = { frame ->
                        val p = frame.toFloat() / totalFrames.toFloat()
                        onProgress(
                            VideoExportProgress(
                                currentFrame = frame,
                                totalFrames = totalFrames,
                                progress = p.coerceIn(0f, 0.98f),
                                statusText = "Rendering frame $frame / $totalFrames (${(p * 100).toInt()}%)"
                            )
                        )
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                eglError = t
                if (outFile.exists()) outFile.delete()
                encodeWithByteBuffers(
                    outFile = outFile,
                    width = width,
                    height = height,
                    bitrate = request.resolution.bitrate,
                    fps = fps,
                    totalFrames = totalFrames,
                    renderFrame = { frameIndex ->
                        coroutineContext.ensureActive()
                        val time = if (request.scope == ExportScope.TIMELINE) {
                            frameIndex.toFloat() / fps.toFloat()
                        } else {
                            request.currentTimeSec + (frameIndex.toFloat() / fps.toFloat())
                        }
                        SceneRenderer.drawScene(
                            canvas = frameCanvas,
                            width = width,
                            height = height,
                            project = request.project,
                            timeSec = time,
                            isPlaying = true,
                            useTimeline = request.scope == ExportScope.TIMELINE,
                            bitmapLoader = bitmapLoader
                        )
                        frameBitmap
                    },
                    onProgress = { frame ->
                        val p = frame.toFloat() / totalFrames.toFloat()
                        onProgress(
                            VideoExportProgress(
                                currentFrame = frame,
                                totalFrames = totalFrames,
                                progress = p.coerceIn(0f, 0.98f),
                                statusText = "Encoding frame $frame / $totalFrames (${(p * 100).toInt()}%)"
                            )
                        )
                    }
                )
            }

            if (!outFile.exists() || outFile.length() == 0L) {
                throw IllegalStateException("Exported MP4 file was empty (${eglError?.message ?: "unknown"})")
            }

            onProgress(VideoExportProgress(totalFrames, totalFrames, 0.99f, "Saving MP4 to device Movies..."))
            val galleryUri = saveMp4ToMediaStore(context, outFile, "${safeName}_${height}p.mp4")
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )

            onProgress(VideoExportProgress(totalFrames, totalFrames, 1f, "Export Complete!"))
            return VideoExportResult(
                file = outFile,
                shareUri = shareUri,
                galleryUri = galleryUri,
                width = width,
                height = height,
                fps = fps,
                durationSec = duration,
                fileSizeBytes = outFile.length()
            )
        } finally {
            if (!frameBitmap.isRecycled) {
                frameBitmap.recycle()
            }
        }
    }

    private fun saveMp4ToMediaStore(context: Context, sourceFile: File, displayName: String): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MOVIES}/Cartoon Motion Studio"
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun findAvcEncoder(requireSurfaceColor: Boolean): MediaCodecInfo? {
        val encoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) }
        }
        if (requireSurfaceColor) {
            return encoders.firstOrNull { info ->
                val caps = runCatching { info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC) }.getOrNull()
                caps?.colorFormats?.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface) == true
            } ?: encoders.firstOrNull()
        }
        return encoders.firstOrNull()
    }

    private suspend fun encodeWithEglSurface(
        outFile: File,
        width: Int,
        height: Int,
        bitrate: Int,
        fps: Int,
        totalFrames: Int,
        renderFrame: suspend (Int) -> Bitmap,
        onProgress: (Int) -> Unit
    ) {
        val codecInfo = findAvcEncoder(requireSurfaceColor = true)
            ?: throw IllegalStateException("No H.264 surface encoder found")

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createByCodecName(codecInfo.name)
        val muxerHolder = MuxerSession(outFile)
        var inputSurface: Surface? = null
        var eglWrapper: EglBitmapBlitter? = null
        var codecStarted = false

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            eglWrapper = EglBitmapBlitter(inputSurface, width, height)
            codec.start()
            codecStarted = true

            val bufferInfo = MediaCodec.BufferInfo()

            for (frameIdx in 0 until totalFrames) {
                val bmp = renderFrame(frameIdx)
                val ptsNs = frameIdx.toLong() * 1_000_000_000L / fps.toLong()
                eglWrapper.drawBitmap(bmp, ptsNs)

                drainEncoder(codec, muxerHolder, bufferInfo, endOfStream = false)
                onProgress(frameIdx + 1)
            }

            codec.signalEndOfInputStream()
            drainEncoder(codec, muxerHolder, bufferInfo, endOfStream = true)
            muxerHolder.stopSafely()
            if (!muxerHolder.wroteAnySample) {
                throw IllegalStateException("H.264 surface encoder produced 0 samples")
            }
        } finally {
            try { eglWrapper?.release() } catch (_: Exception) {}
            try { inputSurface?.release() } catch (_: Exception) {}
            if (codecStarted) {
                try { codec.stop() } catch (_: Exception) {}
            }
            try { codec.release() } catch (_: Exception) {}
            muxerHolder.releaseSafely()
        }
    }

    private fun drainEncoder(
        codec: MediaCodec,
        muxerHolder: MuxerSession,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean
    ) {
        val timeoutUs = if (endOfStream) 10_000L else 0L
        var emptyAttempts = 0

        while (true) {
            val outIndex = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                    emptyAttempts++
                    if (emptyAttempts > 600) break
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    muxerHolder.startWithFormat(codec.outputFormat)
                }
                outIndex >= 0 -> {
                    emptyAttempts = 0
                    val encodedData = codec.getOutputBuffer(outIndex)
                        ?: throw IllegalStateException("Null encoder output buffer")
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                        bufferInfo.size = 0
                    }
                    if (bufferInfo.size > 0 && muxerHolder.isStarted) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxerHolder.writeSample(encodedData, bufferInfo)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                }
            }
        }
    }

    private suspend fun encodeWithByteBuffers(
        outFile: File,
        width: Int,
        height: Int,
        bitrate: Int,
        fps: Int,
        totalFrames: Int,
        renderFrame: suspend (Int) -> Bitmap,
        onProgress: (Int) -> Unit
    ) {
        val codecInfo = findAvcEncoder(requireSurfaceColor = false)
            ?: throw IllegalStateException("No H.264 encoder available on this device")

        val caps = codecInfo.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val supportedFormat = when {
            caps.colorFormats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible) ->
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
            caps.colorFormats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar) ->
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
            caps.colorFormats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar) ->
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
            else -> MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
        }
        val isSemiPlanar = supportedFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, supportedFormat)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createByCodecName(codecInfo.name)
        val muxerHolder = MuxerSession(outFile)
        var codecStarted = false

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            codecStarted = true

            val bufferInfo = MediaCodec.BufferInfo()
            val argb = IntArray(width * height)
            val yuv = ByteArray(width * height * 3 / 2)

            for (frameIdx in 0 until totalFrames) {
                val bmp = renderFrame(frameIdx)
                bmp.getPixels(argb, 0, width, 0, 0, width, height)

                val inIdx = awaitInputBufferIndex(codec, muxerHolder, bufferInfo)
                val ptsUs = frameIdx.toLong() * 1_000_000L / fps.toLong()

                val inputImage = runCatching { codec.getInputImage(inIdx) }.getOrNull()
                if (inputImage != null && inputImage.format == ImageFormat.YUV_420_888) {
                    writeArgbToYuvImage(argb, width, height, inputImage)
                    val totalSize = inputImage.planes.sumOf { it.buffer.remaining() }.coerceAtLeast(width * height * 3 / 2)
                    codec.queueInputBuffer(inIdx, 0, totalSize, ptsUs, 0)
                } else {
                    rgbToYuv420(argb, yuv, width, height, semiPlanar = isSemiPlanar)
                    val inBuf = codec.getInputBuffer(inIdx)
                        ?: throw IllegalStateException("Null encoder input buffer")
                    inBuf.clear()
                    inBuf.put(yuv, 0, minOf(yuv.size, inBuf.remaining()))
                    codec.queueInputBuffer(inIdx, 0, yuv.size, ptsUs, 0)
                }

                drainEncoder(codec, muxerHolder, bufferInfo, endOfStream = false)
                onProgress(frameIdx + 1)
            }

            val eosIdx = awaitInputBufferIndex(codec, muxerHolder, bufferInfo)
            val eosPtsUs = totalFrames.toLong() * 1_000_000L / fps.toLong()
            codec.queueInputBuffer(eosIdx, 0, 0, eosPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)

            drainEncoder(codec, muxerHolder, bufferInfo, endOfStream = true)
            muxerHolder.stopSafely()
            if (!muxerHolder.wroteAnySample) {
                throw IllegalStateException("Fallback H.264 encoder produced 0 samples")
            }
        } finally {
            if (codecStarted) {
                try { codec.stop() } catch (_: Exception) {}
            }
            try { codec.release() } catch (_: Exception) {}
            muxerHolder.releaseSafely()
        }
    }

    private fun awaitInputBufferIndex(
        codec: MediaCodec,
        muxerHolder: MuxerSession,
        bufferInfo: MediaCodec.BufferInfo
    ): Int {
        repeat(400) {
            val idx = codec.dequeueInputBuffer(10_000L)
            if (idx >= 0) return idx
            drainEncoder(codec, muxerHolder, bufferInfo, endOfStream = false)
        }
        throw IllegalStateException("Timed out waiting for H.264 input buffer")
    }

    private fun writeArgbToYuvImage(argb: IntArray, width: Int, height: Int, image: Image) {
        val planes = image.planes
        val yBuf = planes[0].buffer
        val uBuf = planes[1].buffer
        val vBuf = planes[2].buffer

        val yRowStride = planes[0].rowStride
        val yPixelStride = planes[0].pixelStride
        val uRowStride = planes[1].rowStride
        val uPixelStride = planes[1].pixelStride
        val vRowStride = planes[2].rowStride
        val vPixelStride = planes[2].pixelStride

        for (j in 0 until height) {
            for (i in 0 until width) {
                val pixel = argb[j * width + i]
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF

                val y = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                yBuf.put(j * yRowStride + i * yPixelStride, y.toByte())

                if (j % 2 == 0 && i % 2 == 0) {
                    val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val cj = j / 2
                    val ci = i / 2
                    uBuf.put(cj * uRowStride + ci * uPixelStride, u.toByte())
                    vBuf.put(cj * vRowStride + ci * vPixelStride, v.toByte())
                }
            }
        }
    }

    private fun rgbToYuv420(argb: IntArray, yuv: ByteArray, width: Int, height: Int, semiPlanar: Boolean) {
        val frameSize = width * height
        var yIndex = 0
        var uvIndex = frameSize
        val uOffset = frameSize
        val vOffset = frameSize + frameSize / 4

        for (j in 0 until height) {
            for (i in 0 until width) {
                val pixel = argb[j * width + i]
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF

                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIndex++] = y.coerceIn(0, 255).toByte()

                if (j % 2 == 0 && i % 2 == 0) {
                    val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    if (semiPlanar) {
                        yuv[uvIndex++] = u.toByte()
                        yuv[uvIndex++] = v.toByte()
                    } else {
                        val subIdx = (j / 2) * (width / 2) + (i / 2)
                        yuv[uOffset + subIdx] = u.toByte()
                        yuv[vOffset + subIdx] = v.toByte()
                    }
                }
            }
        }
    }
}

/**
 * Manages MediaMuxer lifecycle strictly so stop() is never invoked unless start() succeeded
 * and at least one encoded frame sample was written (prevents native MPEG4Writer Stop() errors).
 */
private class MuxerSession(private val outFile: File) {
    private var muxer: MediaMuxer? = null
    private var trackIndex = -1
    var isStarted: Boolean = false
        private set
    private var isStopped: Boolean = false
    var wroteAnySample: Boolean = false
        private set

    fun startWithFormat(format: MediaFormat) {
        if (isStarted) throw IllegalStateException("Muxer format changed twice")
        val m = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer = m
        trackIndex = m.addTrack(format)
        m.start()
        isStarted = true
    }

    fun writeSample(data: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (!isStarted || isStopped) return
        muxer?.writeSampleData(trackIndex, data, info)
        wroteAnySample = true
    }

    fun stopSafely() {
        if (isStarted && !isStopped) {
            isStopped = true
            try {
                if (wroteAnySample) {
                    muxer?.stop()
                }
            } catch (_: Exception) {
            }
        }
    }

    fun releaseSafely() {
        stopSafely()
        try {
            muxer?.release()
        } catch (_: Exception) {
        }
        muxer = null
    }
}

private class EglBitmapBlitter(
    surface: Surface,
    private val width: Int,
    private val height: Int
) {
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var programId = 0
    private var textureId = 0
    private var posHandle = 0
    private var texHandle = 0

    private val vertexBuffer: FloatBuffer
    private val texCoordBuffer: FloatBuffer

    init {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
            throw RuntimeException("eglGetDisplay failed")
        }
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            throw RuntimeException("eglInitialize failed")
        }

        val config = chooseEglConfig(eglDisplay)
        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            throw RuntimeException("eglCreateContext failed: 0x${Integer.toHexString(EGL14.eglGetError())}")
        }

        val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surface, surfaceAttribs, 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) {
            throw RuntimeException("eglCreateWindowSurface failed: 0x${Integer.toHexString(EGL14.eglGetError())}")
        }
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            throw RuntimeException("eglMakeCurrent failed: 0x${Integer.toHexString(EGL14.eglGetError())}")
        }

        val vertices = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f
        )
        val texCoords = floatArrayOf(
            0f, 1f,
            1f, 1f,
            0f, 0f,
            1f, 0f
        )
        vertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(vertices)
            position(0)
        }
        texCoordBuffer = ByteBuffer.allocateDirect(texCoords.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(texCoords)
            position(0)
        }

        programId = createProgram()
        posHandle = GLES20.glGetAttribLocation(programId, "aPosition")
        texHandle = GLES20.glGetAttribLocation(programId, "aTexCoord")

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        textureId = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    private fun chooseEglConfig(display: EGLDisplay): EGLConfig {
        val recordableAttribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            0x3142, 1, // EGL_RECORDABLE_ANDROID
            EGL14.EGL_NONE
        )
        val fallbackAttribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (EGL14.eglChooseConfig(display, recordableAttribs, 0, configs, 0, configs.size, numConfigs, 0) &&
            numConfigs[0] > 0 && configs[0] != null
        ) {
            return configs[0]!!
        }
        if (EGL14.eglChooseConfig(display, fallbackAttribs, 0, configs, 0, configs.size, numConfigs, 0) &&
            numConfigs[0] > 0 && configs[0] != null
        ) {
            return configs[0]!!
        }
        throw RuntimeException("eglChooseConfig failed")
    }

    fun drawBitmap(bitmap: Bitmap, ptsNs: Long) {
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            throw RuntimeException("eglMakeCurrent failed in drawBitmap: 0x${Integer.toHexString(EGL14.eglGetError())}")
        }
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glUseProgram(programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)

        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        GLES20.glEnableVertexAttribArray(texHandle)
        GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posHandle)
        GLES20.glDisableVertexAttribArray(texHandle)

        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, ptsNs)
        if (!EGL14.eglSwapBuffers(eglDisplay, eglSurface)) {
            throw RuntimeException("eglSwapBuffers failed: 0x${Integer.toHexString(EGL14.eglGetError())}")
        }
    }

    fun release() {
        if (textureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
            textureId = 0
        }
        if (programId != 0) {
            GLES20.glDeleteProgram(programId)
            programId = 0
        }
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, eglSurface)
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext)
            }
            EGL14.eglReleaseThread()
            EGL14.eglTerminate(eglDisplay)
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE
    }

    private fun createProgram(): Int {
        val vs = """
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = aTexCoord;
            }
        """.trimIndent()
        val fs = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTexture;
            void main() {
                gl_FragColor = texture2D(uTexture, vTexCoord);
            }
        """.trimIndent()
        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vShader)
        GLES20.glAttachShader(prog, fShader)
        GLES20.glLinkProgram(prog)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            throw RuntimeException("GL program link failed: $log")
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("GL shader compile failed: $log")
        }
        return shader
    }
}
