package br.com.controlear

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.ConsumerIrManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import br.com.controlear.ir.IrTransmitter
import br.com.controlear.scan.ScanService

class MainActivity : Activity() {
    private lateinit var transmitter: IrTransmitter
    private lateinit var status: TextView
    private lateinit var candidate: TextView
    private lateinit var saved: TextView
    private val uiHandler = Handler(Looper.getMainLooper())
    private val refreshLoop = object : Runnable {
        override fun run() {
            refreshScanLabels()
            uiHandler.postDelayed(this, 700L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        transmitter = IrTransmitter(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 30, 28, 24)
        }
        root.addView(TextView(this).apply { text = "Controle Ar"; textSize = 28f })
        status = TextView(this).apply { textSize = 16f }
        candidate = TextView(this).apply { textSize = 18f }
        saved = TextView(this).apply { textSize = 14f }
        root.addView(status)
        root.addView(candidate)
        root.addView(saved)
        root.addView(Button(this).apply {
            text = "Verificar emissor IR"
            setOnClickListener { refreshStatus() }
        })
        root.addView(Button(this).apply {
            text = "Iniciar busca segura (somente LIGAR)"
            setOnClickListener { requestNotificationPermissionThenStart() }
        })
        root.addView(Button(this).apply {
            text = "Funcionou! Salvar perfil atual"
            setOnClickListener { confirmCurrentCandidate() }
        })
        root.addView(Button(this).apply {
            text = "Pular candidato"
            setOnClickListener { sendScanAction(ScanService.ACTION_SKIP) }
        })
        root.addView(Button(this).apply {
            text = "Voltar ao candidato anterior"
            setOnClickListener { sendScanAction(ScanService.ACTION_PREVIOUS) }
        })
        root.addView(Button(this).apply {
            text = "Parar busca"
            setOnClickListener { sendScanAction(ScanService.ACTION_STOP) }
        })
        root.addView(TextView(this).apply {
            text = "A busca envia apenas estados Power ON, com 25 °C, modo Frio e ventilação Auto. Não envia comando de desligamento. Faça o teste com o ar já ligado. O Android aceitar a transmissão não prova que o ar recebeu o sinal."
            textSize = 14f
        })
        setContentView(root)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        uiHandler.removeCallbacks(refreshLoop)
        uiHandler.post(refreshLoop)
    }

    override fun onPause() {
        uiHandler.removeCallbacks(refreshLoop)
        super.onPause()
    }

    private fun requestNotificationPermissionThenStart() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        } else {
            startScan()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startScan()
        else status.text = "Permissão de notificação necessária para acompanhar a busca em primeiro plano."
    }

    private fun startScan() {
        if (!transmitter.isAvailable()) {
            status.text = "Emissor IR não detectado. A busca foi bloqueada."
            return
        }
        sendScanAction(ScanService.ACTION_START)
        refreshStatus()
    }

    private fun sendScanAction(action: String) {
        val intent = Intent(this, ScanService::class.java).setAction(action)
        if (action == ScanService.ACTION_START && Build.VERSION.SDK_INT >= 26) startForegroundService(intent)
        else startService(intent)
    }

    private fun confirmCurrentCandidate() {
        val prefs = getSharedPreferences(ScanService.PREFS, Context.MODE_PRIVATE)
        val id = prefs.getString(ScanService.KEY_CANDIDATE, null)
        val sendResult = prefs.getString(ScanService.KEY_RESULT, "") ?: ""
        if (!sendResult.startsWith("Transmitido:")) {
            status.text = "Este candidato não teve transmissão aceita pelo Android; não será salvo."
            return
        }
        val model = when (id) {
            "gree-yaw1f" -> "YAW1F"
            "gree-ybofb" -> "YBOFB"
            "gree-yx1fsf" -> "YX1FSF"
            else -> null
        }
        if (model == null) {
            status.text = "Nenhum candidato atual para salvar. Inicie a busca primeiro."
            return
        }
        sendScanAction(ScanService.ACTION_STOP)
        prefs.edit().putString(ScanService.KEY_MODEL, model).putBoolean(ScanService.KEY_RUNNING, false)
            .putString(ScanService.KEY_RESULT, "Variante salva provisoriamente pelo usuário: Gree $model.").apply()
        status.text = "Perfil provisoriamente salvo: Gree $model. Confirme a resposta real do ar e valide novamente antes de confiar no perfil."
        refreshStatus()
    }

    private fun refreshStatus() {
        val manager = getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
        status.text = when {
            manager == null -> "ConsumerIrManager indisponível neste Android."
            !manager.hasIrEmitter() -> "Emissor IR não detectado. Busca bloqueada."
            else -> "Emissor IR detectado. 38 kHz: ${if (transmitter.carrierSupported(38_000)) "faixa suportada" else "fora da faixa reportada"}."
        }
        refreshScanLabels()
    }

    private fun refreshScanLabels() {
        val prefs = getSharedPreferences(ScanService.PREFS, Context.MODE_PRIVATE)
        val current = prefs.getString(ScanService.KEY_CANDIDATE, "—")
        val running = prefs.getBoolean(ScanService.KEY_RUNNING, false)
        candidate.text = "Candidato atual: $current\n${prefs.getString(ScanService.KEY_RESULT, "Aguardando início.")}\nBusca ativa: ${if (running) "sim" else "não"}"
        saved.text = "Variante confirmada provisoriamente: ${prefs.getString(ScanService.KEY_MODEL, "nenhuma")}"
    }
}
