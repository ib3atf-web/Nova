package com.example.screen_analysis

import android.app.Activity
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.notifications.NotificationChannels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream

object ScreenCaptureHolder {
    private val _isSharing = MutableStateFlow(false)
    val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

    private val _latestFrame = MutableStateFlow<Bitmap?>(null)
    val latestFrame: StateFlow<Bitmap?> = _latestFrame.asStateFlow()

    private val _lastCaptureTimestamp = MutableStateFlow(0L)
    val lastCaptureTimestamp: StateFlow<Long> = _lastCaptureTimestamp.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun setSharing(active: Boolean, error: String? = null) {
        _isSharing.value = active
        _lastError.value = error
        if (!active) {
            _latestFrame.value = null
        }
    }

    fun updateFrame(bitmap: Bitmap) {
        _latestFrame.value = bitmap
        _lastCaptureTimestamp.value = System.currentTimeMillis()
    }

    fun captureLatestJpeg(maxDimension: Int = 960, quality: Int = 78): ByteArray? {
        val bmp = _latestFrame.value ?: return null
        if (bmp.isRecycled) return null
        val scale = minOf(
            maxDimension.toFloat() / bmp.width.coerceAtLeast(1),
            maxDimension.toFloat() / bmp.height.coerceAtLeast(1),
            1.0f
        )
        val target = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * scale).toInt().coerceAtLeast(1),
                (bmp.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else bmp

        val out = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (target !== bmp) {
            target.recycle()
        }
        return out.toByteArray()
    }
}

class ScreenShareService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var lastFrameSavedMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_DATA_INTENT, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_DATA_INTENT)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            ScreenCaptureHolder.setSharing(false, "لم يتم منح إذن مشاركة الشاشة.")
            stopSelf()
            return START_NOT_STICKY
        }

        NotificationChannels.ensureCreated(this)
        val openIntent = PendingIntent.getActivity(
            this,
            501,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            502,
            Intent(this, ScreenShareService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationChannels.SERVICES_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("مشاركة الشاشة مع NOVA نشطة")
            .setContentText("تستطيع NOVA الآن رؤية الشاشة وتحليلها مباشرة.")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "إيقاف المشاركة", stopIntent)
            .build()

        // Android 14+ strictly requires startForeground with FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION BEFORE getMediaProjection
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        try {
            cleanupProjectionResources()

            val thread = HandlerThread("NovaScreenCapture").apply { start() }
            captureThread = thread
            val bgHandler = Handler(thread.looper)
            captureHandler = bgHandler

            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mpm.getMediaProjection(resultCode, resultData)
            if (projection == null) {
                ScreenCaptureHolder.setSharing(false, "تعذّر تهيئة التقاط الشاشة على هذا الجهاز.")
                stopSelf()
                return START_NOT_STICKY
            }
            mediaProjection = projection

            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    mainHandler.post { stopSelf() }
                }
            }, bgHandler)

            val metrics = resources.displayMetrics
            val rawW = (metrics.widthPixels / 2).coerceIn(360, 1080)
            val rawH = (metrics.heightPixels / 2).coerceIn(640, 1920)
            // Align even dimensions for GPU / VirtualDisplay encoders
            val width = rawW - (rawW % 2)
            val height = rawH - (rawH % 2)
            val density = metrics.densityDpi

            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader

            reader.setOnImageAvailableListener({ imgReader ->
                val image = try {
                    imgReader.acquireLatestImage()
                } catch (_: Exception) {
                    null
                } ?: return@setOnImageAvailableListener

                try {
                    val now = System.currentTimeMillis()
                    // Throttle bitmap allocation to ~1.25 fps while keeping latest screen fresh
                    if (now - lastFrameSavedMs < 800L && ScreenCaptureHolder.latestFrame.value != null) {
                        return@setOnImageAvailableListener
                    }

                    val planes = image.planes
                    if (planes.isEmpty()) return@setOnImageAvailableListener
                    val buffer = planes[0].buffer
                    val pixelStride = planes[0].pixelStride
                    val rowStride = planes[0].rowStride
                    if (pixelStride <= 0) return@setOnImageAvailableListener

                    val imgW = image.width.coerceAtLeast(1)
                    val imgH = image.height.coerceAtLeast(1)
                    val rowPadding = (rowStride - pixelStride * imgW).coerceAtLeast(0)
                    val strideWidth = imgW + rowPadding / pixelStride

                    val fullBitmap = Bitmap.createBitmap(
                        strideWidth,
                        imgH,
                        Bitmap.Config.ARGB_8888
                    )
                    fullBitmap.copyPixelsFromBuffer(buffer)

                    val finalBitmap = if (strideWidth == imgW) {
                        fullBitmap
                    } else {
                        val cropped = Bitmap.createBitmap(fullBitmap, 0, 0, imgW, imgH)
                        fullBitmap.recycle()
                        cropped
                    }

                    lastFrameSavedMs = now
                    ScreenCaptureHolder.updateFrame(finalBitmap)
                } catch (e: Exception) {
                    Log.w(TAG, "Frame capture error: ${e.message}")
                } finally {
                    try {
                        image.close()
                    } catch (_: Exception) { }
                }
            }, bgHandler)

            virtualDisplay = projection.createVirtualDisplay(
                "NovaScreenShare",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                object : VirtualDisplay.Callback() {
                    override fun onStopped() {
                        mainHandler.post { stopSelf() }
                    }
                },
                bgHandler
            )
            ScreenCaptureHolder.setSharing(true)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaProjection", e)
            ScreenCaptureHolder.setSharing(false, e.localizedMessage ?: "فشل بدء مشاركة الشاشة")
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun cleanupProjectionResources() {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) { }
        try {
            imageReader?.setOnImageAvailableListener(null, null)
            imageReader?.close()
        } catch (_: Exception) { }
        try {
            mediaProjection?.stop()
        } catch (_: Exception) { }
        try {
            captureThread?.quitSafely()
        } catch (_: Exception) { }
        virtualDisplay = null
        imageReader = null
        mediaProjection = null
        captureThread = null
        captureHandler = null
    }

    override fun onDestroy() {
        ScreenCaptureHolder.setSharing(false)
        cleanupProjectionResources()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ScreenShareService"
        private const val NOTIFICATION_ID = 4105
        const val ACTION_STOP = "com.example.screen_analysis.ACTION_STOP"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_DATA_INTENT = "extra_data_intent"

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenShareService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA_INTENT, data)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenShareService::class.java))
        }
    }
}
