package br.com.controlear

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.ConsumerIrManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import br.com.controlear.ir.IrTransmitter
import br.com.controlear.scan.ScanService
import br.com.controlear.update.UpdateChecker
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var transmitter: IrTransmitter
    private lateinit var status: TextView
    private lateinit var counter: TextView
    private lateinit var candidate: TextView
    private lateinit var details: TextView
    private lateinit var saved: TextView
    private lateinit var updateStatus: TextView
    private lateinit var autoUpdate: Switch
    private val executor = Executors.newSingleThreadExecutor()
    private val uiHandler = Handler(Looper.getMainLooper())
    private val refreshLoop = object : Runnable {
        override fun run() {
            refreshScanLabels()
            uiHandler.postDelayed(this, 500L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        transmitter = IrTransmitter(this)
        buildInterface()
        refreshStatus()
        loadUpdatePreference()
        if (updateEnabled() && shouldCheckAutomatically()) checkForUpdate(false)
    }

    private fun buildInterface() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(28))
            setBackgroundColor(Color.rgb(245, 247, 250))
        }
        val scroll = ScrollView(this).apply { addView(page) }
        page.addView(TextView(this).apply {
            text = "Controle Ar"
            textSize = 29f
            setTextColor(Color.rgb(22, 42, 68))
            setTypeface(null, Typeface.BOLD)
        })
        page.addView(TextView(this).apply {
            text = "Controle infravermelho · POCO F3"
            textSize = 14f
            setTextColor(Color.DKGRAY)
        })
        status = bodyText()
        page.addView(panel("DISPOSITIVO", status))
        page.addView(sectionTitle("Busca e identificação"))
        counter = TextView(this).apply {
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(24, 91, 150))
        }
        candidate = bodyText()
        details = bodyText()
        page.addView(panel("TRANSMISSÃO", counter, candidate, details))
        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        controls.addView(actionButton("Iniciar busca segura · somente LIGAR") { requestNotificationPermissionThenStart() })
        controls.addView(actionButton("Funcionou! · salvar candidato") { confirmCurrentCandidate() })
        controls.addView(actionButton("Repetir transmissão atual") { sendScanAction(ScanService.ACTION_REPEAT) })
        controls.addView(actionButton("Pular candidato") { sendScanAction(ScanService.ACTION_SKIP) })
        controls.addView(actionButton("Voltar ao anterior") { sendScanAction(ScanService.ACTION_PREVIOUS) })
        controls.addView(actionButton("Parar busca") { sendScanAction(ScanService.ACTION_STOP) })
        page.addView(panel("AÇÕES", controls))
        page.addView(sectionTitle("Perfil do ar-condicionado"))
        saved = bodyText()
        page.addView(panel("PERFIL ATIVO", saved))
        page.addView(TextView(this).apply {
            text = "Nesta versão, o perfil é salvo como provisório após sua confirmação. O controle completo de temperatura, modos e ventilação será habilitado após validar o protocolo."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(dp(4), dp(6), dp(4), dp(6))
        })
        page.addView(sectionTitle("Atualizações"))
        autoUpdate = Switch(this).apply {
            text = "Atualizar automaticamente"
            textSize = 16f
            setTextColor(Color.rgb(30, 45, 60))
            setOnCheckedChangeListener { _, checked ->
                getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_AUTO_UPDATE, checked).apply()
                updateStatus.text = if (checked) "Verificação automática ativada (uma vez ao dia)." else "Verificação automática desativada."
                if (checked) checkForUpdate(true)
            }
        }
        updateStatus = bodyText()
        val updateActions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        updateActions.addView(autoUpdate)
        updateActions.addView(updateStatus)
        updateActions.addView(actionButton("Verificar atualização agora") { checkForUpdate(true) })
        page.addView(panel("VERSÃO 0.1.0", updateActions))
        page.addView(TextView(this).apply {
            text = "A busca transmite estados Power ON, 25 °C, Frio e ventilação automática. Não envia Power OFF. O envio aceito pelo Android não garante que o ar recebeu o sinal."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(dp(4), dp(12), dp(4), 0)
        })
        setContentView(scroll)
    }

    private fun panel(title: String, vararg children: android.view.View): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(14))
            setBackgroundColor(Color.WHITE)
            elevation = dp(2).toFloat()
        }
        box.addView(TextView(this).apply {
            text = title
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(95, 112, 130))
            setPadding(0, 0, 0, dp(8))
        })
        children.forEach { box.addView(it) }
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            addView(box)
        }
        return wrapper
    }

    private fun bodyText() = TextView(this).apply {
        textSize = 14f
        setTextColor(Color.rgb(38, 52, 68))
        setPadding(0, dp(3), 0, dp(3))
    }

    private fun sectionTitle(textValue: String) = TextView(this).apply {
        text = textValue
        textSize = 18f
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.rgb(22, 42, 68))
        setPadding(0, dp(14), 0, dp(2))
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setOnClickListener { action() }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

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

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun requestNotificationPermissionThenStart() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        } else startScan()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startScan()
        else status.text = "Permissão de notificação necessária para acompanhar a busca."
    }

    private fun startScan() {
        if (!transmitter.isAvailable()) {
            status.text = "Emissor IR não detectado. Busca bloqueada."
            return
        }
        sendScanAction(ScanService.ACTION_START)
    }

    private fun sendScanAction(action: String) {
        val intent = Intent(this, ScanService::class.java).setAction(action)
        if (action == ScanService.ACTION_START && Build.VERSION.SDK_INT >= 26) startForegroundService(intent)
        else startService(intent)
    }

    private fun confirmCurrentCandidate() {
        val prefs = getSharedPreferences(ScanService.PREFS, Context.MODE_PRIVATE)
        val id = prefs.getString(ScanService.KEY_CANDIDATE, null)
        val result = prefs.getString(ScanService.KEY_RESULT, "") ?: ""
        if (!result.contains("ACEITO PELO ANDROID")) {
            status.text = "O Android não aceitou a última transmissão; candidato não salvo."
            return
        }
        val model = when (id) {
            "gree-yaw1f" -> "YAW1F"
            "gree-ybofb" -> "YBOFB"
            "gree-yx1fsf" -> "YX1FSF"
            else -> null
        } ?: run { status.text = "Nenhum candidato atual."; return }
        sendScanAction(ScanService.ACTION_STOP)
        prefs.edit().putString(ScanService.KEY_MODEL, model).putBoolean(ScanService.KEY_RUNNING, false)
            .putString(ScanService.KEY_RESULT, "Variante salva provisoriamente pelo usuário: Gree $model.").apply()
        status.text = "Perfil Gree $model salvo provisoriamente. Ainda precisa validar a resposta real do aparelho."
        refreshScanLabels()
    }

    private fun refreshStatus() {
        val manager = getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
        status.text = when {
            manager == null -> "ConsumerIrManager indisponível."
            !manager.hasIrEmitter() -> "Emissor IR não detectado. Busca indisponível."
            else -> "Emissor IR detectado · 38 kHz: ${if (transmitter.carrierSupported(38_000)) "suportado" else "fora da faixa reportada"}."
        }
        refreshScanLabels()
    }

    private fun refreshScanLabels() {
        val prefs = getSharedPreferences(ScanService.PREFS, Context.MODE_PRIVATE)
        val tx = prefs.getInt(ScanService.KEY_TX_COUNT, 0)
        val idx = prefs.getInt(ScanService.KEY_INDEX, -1)
        val total = prefs.getInt(ScanService.KEY_TOTAL, 2)
        val code = prefs.getString(ScanService.KEY_CANDIDATE_CODE, "—")
        val id = prefs.getString(ScanService.KEY_CANDIDATE, "—")
        val time = prefs.getString(ScanService.KEY_TIMESTAMP, "—")
        val frequency = prefs.getInt(ScanService.KEY_FREQUENCY, 38_000)
        val pulses = prefs.getInt(ScanService.KEY_PULSE_COUNT, 0)
        val running = prefs.getBoolean(ScanService.KEY_RUNNING, false)
        val state = prefs.getString(ScanService.KEY_SCAN_STATUS, "AGUARDANDO")
        counter.text = if (idx >= 0) "Transmissão $tx · candidato ${idx + 1}/$total" else "Transmissões: $tx"
        candidate.text = "Código: $code\nVariante: $id\nSituação: $state"
        details.text = "Frequência: ${frequency / 1000} kHz · Pulsos: $pulses\nÚltimo envio: $time\nResultado: ${prefs.getString(ScanService.KEY_RESULT, "Aguardando início.")}\nBusca ativa: ${if (running) "sim" else "não"}"
        saved.text = "Gree ${prefs.getString(ScanService.KEY_MODEL, "—")} · perfil provisório"
    }

    private fun loadUpdatePreference() {
        autoUpdate.isChecked = updateEnabled()
        updateStatus.text = if (updateEnabled()) "Verificação automática ativada (uma vez ao dia)." else "Verificação automática desativada."
    }

    private fun updateEnabled() = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_UPDATE, true)

    private fun shouldCheckAutomatically(): Boolean {
        val last = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_LAST_UPDATE_CHECK, 0L)
        return last == 0L || System.currentTimeMillis() - last >= 24L * 60L * 60L * 1000L
    }

    private fun checkForUpdate(showNoUpdate: Boolean) {
        updateStatus.text = "Verificando versão mais recente no GitHub…"
        executor.execute {
            val result = runCatching { UpdateChecker.latestRelease() }
            runOnUiThread {
                result.onSuccess { release ->
                    val current = "0.1.0"
                    val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, System.currentTimeMillis()).apply()
                    if (UpdateChecker.isNewer(release.version, current)) {
                        updateStatus.text = "Nova versão ${release.version} disponível. Toque para abrir a página de atualização."
                        updateStatus.setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.url))) }
                    } else {
                        updateStatus.text = if (showNoUpdate) "Você já está usando a versão mais recente ($current)." else "Aplicativo atualizado · versão $current."
                        updateStatus.setOnClickListener(null)
                    }
                }.onFailure {
                    updateStatus.text = "Não foi possível verificar agora. Confira sua conexão e tente novamente."
                }
            }
        }
    }

    companion object {
        private const val PREFS = "controle_ar_app"
        private const val KEY_AUTO_UPDATE = "auto_update"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
    }
}
