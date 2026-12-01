package br.com.controlear.ir

import android.content.Context
import android.hardware.ConsumerIrManager

class IrTransmitter(context: Context) {
    private val manager = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    fun isAvailable(): Boolean = manager?.hasIrEmitter() == true

    fun carrierSupported(frequencyHz: Int): Boolean {
        val ranges = manager?.carrierFrequencies ?: return false
        return ranges.any { frequencyHz in it.minFrequency..it.maxFrequency }
    }

    fun transmit(frequencyHz: Int, patternMicros: IntArray) {
        require(isAvailable()) { "Este aparelho não possui emissor infravermelho disponível." }
        require(patternMicros.isNotEmpty() && patternMicros.all { it > 0 }) { "Padrão IR inválido." }
        manager!!.transmit(frequencyHz, patternMicros)
    }
}
