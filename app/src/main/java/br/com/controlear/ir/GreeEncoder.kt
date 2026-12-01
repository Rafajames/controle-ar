package br.com.controlear.ir

/**
 * Implementação independente baseada no protocolo público Gree de 64 bits
 * documentado em IRremoteESP8266 (ir_Gree.cpp / ir_Gree.h).
 *
 * O quadro tem 8 bytes. Bits de cada byte são transmitidos do mais significativo
 * para o menos significativo. O checksum ocupa o nibble alto do byte 7.
 */
object GreeEncoder {
    enum class Model(val modelA: Boolean) { YAW1F(true), YBOFB(false), YX1FSF(false) }
    enum class Mode(val code: Int) { AUTO(0), COOL(1), DRY(2), FAN(3), HEAT(4), ECONO(5) }
    enum class Fan(val code: Int) { AUTO(0), LOW(1), MEDIUM(2), HIGH(3) }

    data class State(
        val power: Boolean = true,
        val temperature: Int = 25,
        val mode: Mode = Mode.COOL,
        val fan: Fan = Fan.AUTO,
        val light: Boolean = true,
        val sleep: Boolean = false,
        val turbo: Boolean = false,
        val swingAuto: Boolean = false,
        val swingVertical: Int = 0,
        val swingHorizontal: Int = 0,
        val xFan: Boolean = false,
        val model: Model = Model.YAW1F
    )

    data class Frame(val bytes: ByteArray, val pulsesMicros: IntArray)

    fun encode(state: State): Frame {
        require(state.temperature in 16..30) { "Temperatura Gree deve ficar entre 16 e 30 °C." }
        require(state.swingVertical in 0..15 && state.swingHorizontal in 0..7)
        val b = IntArray(8)
        val mode = if (state.model == Model.YX1FSF && state.mode == Mode.ECONO) 5 else state.mode.code
        val fan = if (state.mode == Mode.DRY) Fan.LOW.code else state.fan.code

        b[0] = (mode and 7) or ((if (state.power) 1 else 0) shl 3) or
            ((fan and 3) shl 4) or ((if (state.swingAuto) 1 else 0) shl 6) or
            ((if (state.sleep) 1 else 0) shl 7)
        b[1] = (state.temperature - 16) and 0x0F
        b[2] = (if (state.turbo) 1 shl 4 else 0) or
            (if (state.light) 1 shl 5 else 0) or
            (if (state.power && state.model.modelA) 1 shl 6 else 0) or
            (if (state.xFan) 1 shl 7 else 0)
        b[3] = 0x50
        b[4] = (state.swingVertical and 0x0F) or ((state.swingHorizontal and 7) shl 4)
        b[5] = 0x20 // campo unknown2 = 0b100 nos bits 3..5
        b[6] = 0
        b[7] = 0
        var sum = 10
        for (i in 0..3) sum += b[i] and 0x0F
        for (i in 4..6) sum += (b[i] ushr 4)
        b[7] = (sum and 0x0F) shl 4

        val pulses = mutableListOf<Int>()
        fun markSpace(mark: Int, space: Int) { pulses += mark; pulses += space }
        markSpace(9000, 4500)
        for (i in 0 until 4) appendByte(pulses, b[i])
        markSpace(620, 1600) // footer 010, MSB first: 0,1,0? encoded below explicitly instead
        // Replace the placeholder footer with the exact 3-bit sequence 010.
        pulses.removeAt(pulses.lastIndex); pulses.removeAt(pulses.lastIndex)
        pulses += listOf(620, 540, 620, 1600, 620, 19980)
        for (i in 4 until 8) appendByte(pulses, b[i])
        pulses += listOf(620, 19980)
        return Frame(ByteArray(8) { b[it].toByte() }, pulses.toIntArray())
    }

    private fun appendByte(out: MutableList<Int>, value: Int) {
        for (bit in 7 downTo 0) out += listOf(620, if ((value ushr bit) and 1 == 1) 1600 else 540)
    }

    fun checksumValid(bytes: ByteArray): Boolean {
        if (bytes.size != 8) return false
        var sum = 10
        for (i in 0..3) sum += bytes[i].toInt() and 0x0F
        for (i in 4..6) sum += (bytes[i].toInt() and 0xFF) ushr 4
        return ((bytes[7].toInt() and 0xFF) ushr 4) == (sum and 0x0F)
    }
}
