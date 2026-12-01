package br.com.controlear.scan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.content.Context
import br.com.controlear.MainActivity
import br.com.controlear.ir.GreeEncoder
import br.com.controlear.ir.GreeProtocol
import br.com.controlear.ir.IrTransmitter
import br.com.controlear.ir.ScanCandidates

class ScanService : Service() {
    companion object {
        const val ACTION_START = "br.com.controlear.scan.START"
        const val ACTION_SKIP = "br.com.controlear.scan.SKIP"
        const val ACTION_PREVIOUS = "br.com.controlear.scan.PREVIOUS"
        const val ACTION_STOP = "br.com.controlear.scan.STOP"
        const val PREFS = "controle_ar_scan"
        const val KEY_INDEX = "index"
        const val KEY_CANDIDATE = "candidate"
        const val KEY_RESULT = "result"
        const val KEY_RUNNING = "running"
        const val KEY_MODEL = "confirmed_model"
        private const val CHANNEL_ID = "controle_ar_scan"
        private const val NOTIFICATION_ID = 41
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var transmitter: IrTransmitter
    private var index = 0
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            if (index >= ScanCandidates.firstPass.size) {
                running = false
                prefs().edit().putBoolean(KEY_RUNNING, false).putString(KEY_RESULT, "Busca concluída. Nenhum candidato confirmado.").apply()
                updateNotification("Busca concluída")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return
            }
            sendCurrentCandidate()
            handler.postDelayed(this, 1_500L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        transmitter = IrTransmitter(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startScan()
            ACTION_SKIP -> { if (running) { index++; handler.removeCallbacks(tick); tick.run() } }
            ACTION_PREVIOUS -> { if (running && index > 0) { index--; handler.removeCallbacks(tick); tick.run() } }
            ACTION_STOP -> stopScan()
        }
        return START_NOT_STICKY
    }

    private fun startScan() {
        if (!transmitter.isAvailable()) {
            prefs().edit().putBoolean(KEY_RUNNING, false).putString(KEY_RESULT, "Emissor IR indisponível.").apply()
            stopSelf()
            return
        }
        index = 0
        running = true
        prefs().edit().putBoolean(KEY_RUNNING, true).putString(KEY_RESULT, "Busca iniciada; somente quadros Power ON.").apply()
        startForegroundCompat(buildNotification("Preparando busca"))
        handler.removeCallbacks(tick)
        tick.run()
    }

    private fun sendCurrentCandidate() {
        val candidate = ScanCandidates.firstPass.getOrNull(index) ?: return
        val frame = GreeEncoder.encode(
            GreeEncoder.State(
                power = true,
                temperature = 25,
                mode = GreeEncoder.Mode.COOL,
                fan = GreeEncoder.Fan.AUTO,
                model = candidate.model
            )
        )
        val message = try {
            transmitter.transmit(GreeProtocol.CARRIER_HZ, frame.pulsesMicros)
            "Transmitido: ${candidate.description}. Observe o aparelho."
        } catch (e: Exception) {
            "Falha em ${candidate.id}: ${e.message}"
        }
        prefs().edit()
            .putInt(KEY_INDEX, index)
            .putString(KEY_CANDIDATE, candidate.id)
            .putString(KEY_RESULT, message)
            .apply()
        updateNotification("${index + 1}/${ScanCandidates.firstPass.size}: ${candidate.description}")
    }

    private fun stopScan() {
        running = false
        handler.removeCallbacks(tick)
        prefs().edit().putBoolean(KEY_RUNNING, false).putString(KEY_RESULT, "Busca interrompida.").apply()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun prefs() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Busca de códigos IR", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_search)
                .setContentTitle("Controle Ar")
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(running)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setSmallIcon(android.R.drawable.ic_menu_search)
                .setContentTitle("Controle Ar")
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(running)
                .build()
        }
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
