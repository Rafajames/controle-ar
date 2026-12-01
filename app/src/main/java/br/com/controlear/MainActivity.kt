package br.com.controlear

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.ConsumerIrManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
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
    private lateinit var pageContent: LinearLayout
    private lateinit var pageTitle: TextView
    private lateinit var irStatus: TextView
    private lateinit var updateStatus: TextView
    private lateinit var autoUpdate: Switch
    private lateinit var txCounter: TextView
    private lateinit var candidateInfo: TextView
    private lateinit var txDetails: TextView
    private var currentTab = TAB_CONTROL
    private val executor = Executors.newSingleThreadExecutor()
    private val uiHandler = Handler(Looper.getMainLooper())
    private val refreshLoop = object : Runnable {
        override fun run() {
            refreshLiveData()
            uiHandler.postDelayed(this, 700L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        transmitter = IrTransmitter(this)
        buildShell()
        showTab(TAB_CONTROL)
        refreshLiveData()
        if (updateEnabled() && shouldCheckAutomatically()) checkForUpdate(false)
    }

    private fun buildShell() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(CANVAS)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(14))
            setBackgroundColor(Color.WHITE)
        }
        header.addView(TextView(this).apply {
            text = "CONTROLE AR"
            textSize = 11f
            letterSpacing = .16f
            setTextColor(BLUE)
            setTypeface(null, Typeface.BOLD)
        })
        pageTitle = TextView(this).apply {
            text = "Meu controle"
            textSize = 27f
            setTextColor(INK)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(3), 0, 0)
        }
        header.addView(pageTitle)
        root.addView(header)
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        pageContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(22))
        }
        scroll.addView(pageContent)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
            elevation = dp(10).toFloat()
            setPadding(dp(5), dp(7), dp(5), dp(7))
        }
        listOf(
            "⌂" to "Controle",
            "▣" to "Aparelhos",
            "⌁" to "Diagnóstico",
            "⚙" to "Ajustes"
        ).forEachIndexed { index, pair ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(3), dp(4), dp(3))
                setOnClickListener { showTab(index) }
            }
            item.addView(TextView(this).apply {
                text = pair.first
                textSize = 21f
                gravity = Gravity.CENTER
                setTextColor(if (index == currentTab) BLUE else MUTED)
            })
            item.addView(TextView(this).apply {
                text = pair.second
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(if (index == currentTab) BLUE else MUTED)
                setTypeface(null, if (index == currentTab) Typeface.BOLD else Typeface.NORMAL)
            })
            nav.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(nav)
        setContentView(root)
    }

    private fun showTab(tab: Int) {
        currentTab = tab
        pageContent.removeAllViews()
        pageTitle.text = when (tab) {
            TAB_CONTROL -> "Meu controle"
            TAB_DEVICES -> "Meus aparelhos"
            TAB_DIAGNOSTICS -> "Diagnóstico IR"
            else -> "Configurações"
        }
        when (tab) {
            TAB_CONTROL -> buildControlPage()
            TAB_DEVICES -> buildDevicesPage()
            TAB_DIAGNOSTICS -> buildDiagnosticsPage()
            else -> buildSettingsPage()
        }
        // Rebuild the shell's nav selection labels without changing the selected page.
        (pageContent.parent as? ScrollView)?.scrollTo(0, 0)
    }

    private fun buildControlPage() {
        val activeProfile = prefs().getString(KEY_ACTIVE_PROFILE, "Meu ar-condicionado") ?: "Meu ar-condicionado"
        val hero = card()
        hero.addView(TextView(this).apply {
            text = "APARELHO SELECIONADO"
            textSize = 10f
            letterSpacing = .12f
            setTextColor(MUTED)
            setTypeface(null, Typeface.BOLD)
        })
        hero.addView(TextView(this).apply {
            text = activeProfile
            textSize = 20f
            setTextColor(INK)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(2))
        })
        irStatus = TextView(this).apply {
            textSize = 12f
            setTextColor(MUTED)
        }
        hero.addView(irStatus)
        pageContent.addView(wrapCard(hero))

        val thermostat = card()
        thermostat.addView(TextView(this).apply {
            text = "TEMPERATURA"
            textSize = 11f
            letterSpacing = .12f
            setTextColor(MUTED)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        thermostat.addView(TextView(this).apply {
            text = "—°"
            textSize = 64f
            setTextColor(INK)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        })
        thermostat.addView(TextView(this).apply {
            text = "Controle disponível após identificar e validar o protocolo do aparelho"
            textSize = 12f
            setTextColor(MUTED)
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, dp(12), dp(10))
        })
        val tempActions = horizontal()
        tempActions.addView(pillButton("−", false) { explainNotReady() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        tempActions.addView(space(dp(8)))
        tempActions.addView(pillButton("+", false) { explainNotReady() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        thermostat.addView(tempActions)
        pageContent.addView(wrapCard(thermostat))

        val power = actionButton("⏻   Ligar / desligar", BLUE, Color.WHITE) { explainNotReady() }
        power.isEnabled = false
        pageContent.addView(power)
        pageContent.addView(section("Modo de operação"))
        val modes = horizontal()
        listOf("Auto", "Frio", "Seco", "Ventilar", "Aquecer").forEach { label ->
            modes.addView(smallChip(label, false) { explainNotReady() }, LinearLayout.LayoutParams(0, dp(42), 1f))
            if (label != "Aquecer") modes.addView(space(dp(4)))
        }
        modes.alpha = .48f
        pageContent.addView(modes)
        pageContent.addView(section("Ventilação"))
        val fans = horizontal()
        listOf("Auto", "1", "2", "3").forEachIndexed { index, label ->
            fans.addView(smallChip(if (index == 0) "Auto" else label, false) { explainNotReady() }, LinearLayout.LayoutParams(0, dp(42), 1f))
            if (index != 3) fans.addView(space(dp(6)))
        }
        fans.alpha = .48f
        pageContent.addView(fans)
        pageContent.addView(section("Mais funções"))
        val extras = card()
        extras.addView(TextView(this).apply {
            text = "Swing  ·  Turbo  ·  Sleep  ·  Luz  ·  Timer"
            textSize = 14f
            setTextColor(MUTED)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        })
        extras.addView(TextView(this).apply {
            text = "Esses comandos serão liberados depois da confirmação real do código IR."
            textSize = 12f
            setTextColor(MUTED)
            gravity = Gravity.CENTER
        })
        pageContent.addView(wrapCard(extras))
        pageContent.addView(actionButton("Configurar / identificar meu ar", GREEN, Color.WHITE) { showTab(TAB_DIAGNOSTICS) })
        pageContent.addView(TextView(this).apply {
            text = "Por segurança, nenhum comando de desligamento é enviado durante a busca de códigos."
            textSize = 11f
            setTextColor(MUTED)
            setPadding(dp(4), dp(12), dp(4), 0)
        })
    }

    private fun buildDevicesPage() {
        pageContent.addView(section("Perfis salvos"))
        val profiles = prefs().getStringSet(KEY_PROFILES, setOf("Meu ar-condicionado"))?.toList()?.sorted().orEmpty()
        val active = prefs().getString(KEY_ACTIVE_PROFILE, "Meu ar-condicionado")
        profiles.forEach { profile ->
            val c = card()
            val row = horizontal()
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            info.addView(TextView(this).apply {
                text = profile
                textSize = 16f
                setTextColor(INK)
                setTypeface(null, Typeface.BOLD)
            })
            info.addView(TextView(this).apply {
                text = if (profile == active) "Selecionado · perfil ainda não validado" else "Perfil local"
                textSize = 11f
                setTextColor(MUTED)
            })
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(smallChip(if (profile == active) "Ativo" else "Usar", profile == active) {
                prefs().edit().putString(KEY_ACTIVE_PROFILE, profile).apply()
                showTab(TAB_DEVICES)
            })
            c.addView(row)
            val actions = horizontal()
            actions.addView(textAction("Renomear") { renameProfile(profile) })
            actions.addView(textAction("Excluir", RED) { deleteProfile(profile) })
            c.addView(actions)
            pageContent.addView(wrapCard(c))
        }
        pageContent.addView(actionButton("+  Adicionar aparelho", BLUE, Color.WHITE) { addProfile() })
        pageContent.addView(TextView(this).apply {
            text = "Os perfis organizam os aparelhos neste telefone. Um perfil só controla o ar depois que seu protocolo e seus comandos forem validados."
            textSize = 12f
            setTextColor(MUTED)
            setPadding(dp(4), dp(10), dp(4), 0)
        })
    }

    private fun buildDiagnosticsPage() {
        val intro = card()
        intro.addView(TextView(this).apply {
            text = "Identificação segura"
            textSize = 18f
            setTextColor(INK)
            setTypeface(null, Typeface.BOLD)
        })
        intro.addView(TextView(this).apply {
            text = "A busca envia somente comandos LIGAR, em Frio, 25 °C e ventilação automática. Aponte o topo do telefone para o receptor do ar."
            textSize = 13f
            setTextColor(MUTED)
            setPadding(0, dp(5), 0, 0)
        })
        pageContent.addView(wrapCard(intro))
        val progress = card()
        txCounter = TextView(this).apply {
            textSize = 24f
            setTextColor(BLUE)
            setTypeface(null, Typeface.BOLD)
        }
        candidateInfo = bodyText()
        txDetails = bodyText()
        progress.addView(txCounter)
        progress.addView(candidateInfo)
        progress.addView(divider())
        progress.addView(txDetails)
        pageContent.addView(wrapCard(progress))
        pageContent.addView(actionButton("Iniciar busca segura", GREEN, Color.WHITE) { requestNotificationPermissionThenStart() })
        pageContent.addView(actionButton("Funcionou! · salvar candidato provisório", BLUE, Color.WHITE) { confirmCurrentCandidate() })
        pageContent.addView(actionButton("Repetir transmissão atual", Color.WHITE, INK) { sendScanAction(ScanService.ACTION_REPEAT) })
        val row = horizontal()
        row.addView(actionButton("Anterior", Color.WHITE, INK) { sendScanAction(ScanService.ACTION_PREVIOUS) }, LinearLayout.LayoutParams(0, dp(48), 1f))
        row.addView(space(dp(8)))
        row.addView(actionButton("Pular", Color.WHITE, INK) { sendScanAction(ScanService.ACTION_SKIP) }, LinearLayout.LayoutParams(0, dp(48), 1f))
        pageContent.addView(row)
        pageContent.addView(actionButton("Parar busca", Color.rgb(255, 235, 235), RED) { sendScanAction(ScanService.ACTION_STOP) })
        pageContent.addView(section("O que o diagnóstico confirma"))
        val note = card()
        note.addView(TextView(this).apply {
            text = "• Emissor IR presente no telefone\n• Frequência e quantidade de pulsos transmitidos\n• Código interno da tentativa e horário\n• Erros reportados pelo Android"
            textSize = 13f
            setTextColor(INK)
        })
        note.addView(TextView(this).apply {
            text = "O telefone não recebe resposta do ar-condicionado. “Transmitido” não significa “recebido”. A confirmação depende de observar o aparelho."
            textSize = 12f
            setTextColor(RED)
            setPadding(0, dp(10), 0, 0)
        })
        pageContent.addView(wrapCard(note))
        pageContent.addView(actionButton("Copiar relatório técnico", Color.WHITE, BLUE) { copyDiagnosticReport() })
    }

    private fun buildSettingsPage() {
        pageContent.addView(section("Preferências"))
        val settings = card()
        autoUpdate = Switch(this).apply {
            text = "Verificar atualizações automaticamente"
            textSize = 14f
            setTextColor(INK)
            isChecked = updateEnabled()
            setOnCheckedChangeListener { _, checked ->
                prefs().edit().putBoolean(KEY_AUTO_UPDATE, checked).apply()
                updateStatus.text = if (checked) "Verificação diária ativada." else "Verificação automática desativada."
                if (checked) checkForUpdate(true)
            }
        }
        settings.addView(autoUpdate)
        updateStatus = bodyText()
        updateStatus.text = if (updateEnabled()) "Verificação diária ativada." else "Verificação automática desativada."
        settings.addView(updateStatus)
        settings.addView(actionButton("Verificar atualização agora", Color.WHITE, BLUE) { checkForUpdate(true) })
        pageContent.addView(wrapCard(settings))
        pageContent.addView(section("Sobre o aplicativo"))
        val about = card()
        about.addView(TextView(this).apply {
            text = "Controle Ar · versão 0.2.0\nControle infravermelho para Android\nCompatibilidade em validação"
            textSize = 14f
            setTextColor(INK)
        })
        about.addView(textAction("Abrir repositório no GitHub") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Rafajames/controle-ar")))
        })
        pageContent.addView(wrapCard(about))
    }

    private fun refreshLiveData() {
        val manager = getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
        val hasIr = manager?.hasIrEmitter() == true
        val statusText = when {
            manager == null -> "Serviço infravermelho indisponível"
            !hasIr -> "Emissor IR não detectado neste telefone"
            else -> "Emissor IR detectado · 38 kHz " + if (transmitter.carrierSupported(38_000)) "suportado" else "não confirmado"
        }
        if (::irStatus.isInitialized) irStatus.text = statusText
        if (::txCounter.isInitialized) {
            val p = scanPrefs()
            val tx = p.getInt(ScanService.KEY_TX_COUNT, 0)
            val idx = p.getInt(ScanService.KEY_INDEX, -1)
            val total = p.getInt(ScanService.KEY_TOTAL, 2)
            txCounter.text = if (idx >= 0) "Transmissão $tx · candidato ${idx + 1}/$total" else "Transmissões: $tx"
            candidateInfo.text = "Código: ${p.getString(ScanService.KEY_CANDIDATE_CODE, "—")}\nVariante: ${p.getString(ScanService.KEY_CANDIDATE, "—")}\nEstado: ${p.getString(ScanService.KEY_SCAN_STATUS, "AGUARDANDO")}"
            txDetails.text = "Frequência: ${p.getInt(ScanService.KEY_FREQUENCY, 38_000) / 1000} kHz\nPulsos: ${p.getInt(ScanService.KEY_PULSE_COUNT, 0)}\nHorário: ${p.getString(ScanService.KEY_TIMESTAMP, "—")}\nResultado: ${p.getString(ScanService.KEY_RESULT, "Nenhuma transmissão realizada.")}\nBusca ativa: ${if (p.getBoolean(ScanService.KEY_RUNNING, false)) "sim" else "não"}"
        }
    }

    private fun requestNotificationPermissionThenStart() {
        if (!transmitter.isAvailable()) {
            if (::irStatus.isInitialized) irStatus.text = "Emissor IR não detectado. Busca bloqueada."
            showMessage("Este aparelho não informou um emissor infravermelho disponível.")
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        } else startScan()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            // Android 13+: the foreground service can run without notification permission.
            // The system may hide its notification, but the in-app status remains available.
            startScan()
        }
    }

    private fun startScan() {
        if (!transmitter.isAvailable()) {
            showMessage("Emissor IR indisponível.")
            return
        }
        sendScanAction(ScanService.ACTION_START)
    }

    private fun sendScanAction(action: String) {
        val intent = Intent(this, ScanService::class.java).setAction(action)
        try {
            if (action == ScanService.ACTION_START && Build.VERSION.SDK_INT >= 26) startForegroundService(intent)
            else startService(intent)
        } catch (e: Exception) {
            showMessage("Não foi possível executar a ação: ${e.message ?: "erro do Android"}")
        }
    }

    private fun confirmCurrentCandidate() {
        val p = scanPrefs()
        val id = p.getString(ScanService.KEY_CANDIDATE, null)
        val result = p.getString(ScanService.KEY_RESULT, "") ?: ""
        if (!result.contains("ACEITO PELO ANDROID")) {
            showMessage("Ainda não há uma transmissão aceita para salvar.")
            return
        }
        val model = when (id) {
            "gree-yaw1f" -> "YAW1F"
            "gree-ybofb" -> "YBOFB"
            else -> null
        }
        if (model == null) {
            showMessage("Candidato não reconhecido.")
            return
        }
        sendScanAction(ScanService.ACTION_STOP)
        p.edit().putString(ScanService.KEY_MODEL, model)
            .putString(ScanService.KEY_RESULT, "Variante Gree $model salva provisoriamente pelo usuário.")
            .apply()
        showMessage("Gree $model salvo como perfil provisório. Ainda não é uma confirmação de compatibilidade.")
        refreshLiveData()
    }

    private fun copyDiagnosticReport() {
        val p = scanPrefs()
        val report = """Controle Ar · Relatório técnico
Emissor IR: ${if (transmitter.isAvailable()) "detectado" else "não detectado"}
Frequência: ${p.getInt(ScanService.KEY_FREQUENCY, 38_000)} Hz
Pulsos: ${p.getInt(ScanService.KEY_PULSE_COUNT, 0)}
Código: ${p.getString(ScanService.KEY_CANDIDATE_CODE, "—")}
Candidato: ${p.getString(ScanService.KEY_CANDIDATE, "—")}
Horário: ${p.getString(ScanService.KEY_TIMESTAMP, "—")}
Estado: ${p.getString(ScanService.KEY_SCAN_STATUS, "—")}
Resultado: ${p.getString(ScanService.KEY_RESULT, "—")}
"""
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Relatório Controle Ar", report))
        showMessage("Relatório copiado.")
    }

    private fun addProfile() {
        val input = EditText(this).apply { hint = "Ex.: Quarto, Sala" }
        AlertDialog.Builder(this).setTitle("Adicionar aparelho").setMessage("Dê um nome ao perfil.")
            .setView(input).setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    val set = prefs().getStringSet(KEY_PROFILES, setOf("Meu ar-condicionado"))?.toMutableSet() ?: mutableSetOf()
                    set.add(name)
                    prefs().edit().putStringSet(KEY_PROFILES, set).putString(KEY_ACTIVE_PROFILE, name).apply()
                    showTab(TAB_DEVICES)
                }
            }.show()
    }

    private fun renameProfile(oldName: String) {
        val input = EditText(this).apply { setText(oldName); selectAll() }
        AlertDialog.Builder(this).setTitle("Renomear aparelho").setView(input)
            .setNegativeButton("Cancelar", null).setPositiveButton("Salvar") { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotEmpty()) {
                    val set = prefs().getStringSet(KEY_PROFILES, setOf("Meu ar-condicionado"))?.toMutableSet() ?: mutableSetOf()
                    set.remove(oldName); set.add(newName)
                    val edit = prefs().edit().putStringSet(KEY_PROFILES, set)
                    if (prefs().getString(KEY_ACTIVE_PROFILE, null) == oldName) edit.putString(KEY_ACTIVE_PROFILE, newName)
                    edit.apply()
                    showTab(TAB_DEVICES)
                }
            }.show()
    }

    private fun deleteProfile(name: String) {
        AlertDialog.Builder(this).setTitle("Excluir perfil?").setMessage("O perfil “$name” será removido deste telefone.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Excluir") { _, _ ->
                val set = prefs().getStringSet(KEY_PROFILES, setOf("Meu ar-condicionado"))?.toMutableSet() ?: mutableSetOf()
                set.remove(name)
                if (set.isEmpty()) set.add("Meu ar-condicionado")
                val next = set.first()
                val edit = prefs().edit().putStringSet(KEY_PROFILES, set)
                if (prefs().getString(KEY_ACTIVE_PROFILE, null) == name) edit.putString(KEY_ACTIVE_PROFILE, next)
                edit.apply()
                showTab(TAB_DEVICES)
            }.show()
    }

    private fun checkForUpdate(showNoUpdate: Boolean) {
        if (!::updateStatus.isInitialized) return
        updateStatus.text = "Consultando a versão mais recente…"
        executor.execute {
            val result = runCatching { UpdateChecker.latestRelease() }
            runOnUiThread {
                result.onSuccess { release ->
                    prefs().edit().putLong(KEY_LAST_UPDATE_CHECK, System.currentTimeMillis()).apply()
                    if (UpdateChecker.isNewer(release.version, "0.2.0")) {
                        updateStatus.text = "Versão ${release.version} disponível. Toque para abrir a página da atualização."
                        updateStatus.setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.url))) }
                    } else {
                        updateStatus.text = if (showNoUpdate) "Você já está na versão 0.2.0." else "Aplicativo atualizado · 0.2.0."
                        updateStatus.setOnClickListener(null)
                    }
                }.onFailure {
                    updateStatus.text = "Não foi possível verificar. Confira a conexão e tente novamente."
                }
            }
        }
    }

    private fun updateEnabled() = prefs().getBoolean(KEY_AUTO_UPDATE, true)
    private fun shouldCheckAutomatically(): Boolean {
        val last = prefs().getLong(KEY_LAST_UPDATE_CHECK, 0L)
        return last == 0L || System.currentTimeMillis() - last >= 24L * 60L * 60L * 1000L
    }

    private fun explainNotReady() = showMessage("Este comando ficará disponível depois que o protocolo do seu ar-condicionado for identificado e validado.")
    private fun showMessage(message: String) = AlertDialog.Builder(this).setMessage(message).setPositiveButton("OK", null).show()
    private fun prefs() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun scanPrefs() = getSharedPreferences(ScanService.PREFS, Context.MODE_PRIVATE)

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = rounded(Color.WHITE, dp(18))
        elevation = dp(2).toFloat()
    }
    private fun wrapCard(view: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, dp(7), 0, dp(7))
        addView(view)
    }
    private fun section(text: String) = TextView(this).apply {
        this.text = text
        textSize = 17f
        setTextColor(INK)
        setTypeface(null, Typeface.BOLD)
        setPadding(dp(2), dp(15), dp(2), dp(5))
    }
    private fun bodyText() = TextView(this).apply {
        textSize = 13f
        setTextColor(INK)
        setPadding(0, dp(5), 0, dp(5))
    }
    private fun horizontal() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private fun space(width: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(width, 1) }
    private fun divider() = View(this).apply {
        setBackgroundColor(LINE)
        layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(10); bottomMargin = dp(10) }
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }
    private fun actionButton(label: String, bg: Int, fg: Int, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(fg)
        background = rounded(bg, dp(14))
        elevation = dp(1).toFloat()
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(5); bottomMargin = dp(5) }
    }
    private fun pillButton(label: String, enabled: Boolean, action: () -> Unit) = actionButton(label, if (enabled) BLUE else Color.WHITE, if (enabled) Color.WHITE else BLUE, action)
    private fun smallChip(label: String, selected: Boolean, action: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 12f
        gravity = Gravity.CENTER
        setTextColor(if (selected) Color.WHITE else BLUE)
        background = rounded(if (selected) BLUE else Color.WHITE, dp(12))
        setPadding(dp(5), dp(8), dp(5), dp(8))
        setOnClickListener { action() }
    }
    private fun textAction(label: String, color: Int = BLUE, action: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 13f
        setTextColor(color)
        setPadding(dp(8), dp(12), dp(16), dp(4))
        setOnClickListener { action() }
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onResume() {
        super.onResume()
        refreshLiveData()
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

    companion object {
        private const val PREFS = "controle_ar_app"
        private const val KEY_AUTO_UPDATE = "auto_update"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_PROFILES = "profiles"
        private const val KEY_ACTIVE_PROFILE = "active_profile"
        private const val TAB_CONTROL = 0
        private const val TAB_DEVICES = 1
        private const val TAB_DIAGNOSTICS = 2
        private const val TAB_SETTINGS = 3
        private val CANVAS = Color.rgb(244, 247, 251)
        private val INK = Color.rgb(24, 39, 58)
        private val BLUE = Color.rgb(37, 99, 190)
        private val GREEN = Color.rgb(20, 135, 105)
        private val RED = Color.rgb(190, 55, 65)
        private val MUTED = Color.rgb(108, 124, 143)
        private val LINE = Color.rgb(226, 232, 240)
    }
}
