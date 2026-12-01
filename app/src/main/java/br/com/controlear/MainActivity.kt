package br.com.controlear

import android.app.Activity
import android.hardware.ConsumerIrManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import br.com.controlear.ir.GreeEncoder
import br.com.controlear.ir.GreeProtocol
import br.com.controlear.ir.IrTransmitter

class MainActivity : Activity() {
    private lateinit var transmitter: IrTransmitter
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        transmitter = IrTransmitter(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
        }
        status = TextView(this).apply { textSize = 17f }
        root.addView(TextView(this).apply {
            text = "Controle Ar"
            textSize = 28f
        })
        root.addView(status)
        root.addView(Button(this).apply {
            text = "Verificar emissor IR"
            setOnClickListener { refreshStatus() }
        })
        root.addView(Button(this).apply {
            text = "Enviar quadro Gree de teste (Power ON)"
            setOnClickListener { sendSafeTest() }
        })
        root.addView(TextView(this).apply {
            text = "A busca nunca envia Power OFF. Faça o primeiro teste com o ar ligado. O envio confirmado pelo Android não garante que o aparelho recebeu o sinal."
            textSize = 14f
        })
        setContentView(root)
        refreshStatus()
    }

    private fun refreshStatus() {
        val manager = getSystemService(CONSUMER_IR_SERVICE) as? ConsumerIrManager
        status.text = when {
            manager == null -> "Este Android não disponibiliza ConsumerIrManager."
            !manager.hasIrEmitter() -> "Emissor IR não detectado. A busca está indisponível neste aparelho."
            else -> "Emissor IR detectado. Frequência Gree: ${if (transmitter.carrierSupported(GreeProtocol.CARRIER_HZ)) "38 kHz suportados" else "38 kHz fora da faixa reportada"}."
        }
    }

    private fun sendSafeTest() {
        if (!transmitter.isAvailable()) {
            status.text = "Emissor IR indisponível."
            return
        }
        try {
            val frame = GreeEncoder.encode(GreeEncoder.State(power = true, temperature = 25, mode = GreeEncoder.Mode.COOL))
            transmitter.transmit(GreeProtocol.CARRIER_HZ, frame.pulsesMicros)
            status.text = "Quadro Power ON enviado pelo Android. Observe o ar sem desligá-lo; se não houver resposta, isso não confirma compatibilidade."
        } catch (e: Exception) {
            status.text = "Falha ao transmitir: ${e.message}"
        }
    }
}
