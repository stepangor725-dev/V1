package com.cipher.tombot

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class CaptureService : Service() {
    companion object { @Volatile var reader: ImageReader? = null }

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("bot", "TomBot", NotificationManager.IMPORTANCE_LOW))
        val note = Notification.Builder(this, "bot")
            .setContentTitle("TomBot")
            .setSmallIcon(android.R.drawable.ic_media_play).build()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(1, note)

        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>("data")
        if (data == null || projection != null) return START_NOT_STICKY

        val mpm = getSystemService(MediaProjectionManager::class.java)
        val mp = mpm.getMediaProjection(intent.getIntExtra("code", 0), data) ?: return START_NOT_STICKY
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopSelf() }
        }, Handler(Looper.getMainLooper()))
        val dm = resources.displayMetrics
        val w = dm.widthPixels / Config.SCALE
        val h = dm.heightPixels / Config.SCALE
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        display = mp.createVirtualDisplay("tombot", w, h, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null)
        projection = mp
        reader = r
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        val r = reader
        reader = null
        display?.release()
        projection?.stop()
        r?.close()
        super.onDestroy()
    }
}
