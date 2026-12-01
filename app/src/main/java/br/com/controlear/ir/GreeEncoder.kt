package br.com.controlear.ir

/**
 * Codificador Gree de 64 bits baseado no layout público de ir_Gree.h e
 * no cálculo de checksum de IRremoteESP8266. Implementação Kotlin independente.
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
        val mode = state.mode.code
        val fan = if (state.mode == Mode.DRY) Fan.LOW.code else state.fan.code

        // Layout bit a bit reproduzido do union GreeProtocol (LSB first por campo).
        b[0] = (mode and 0x07) or
            ((if (state.power) 1 else 0) shl 3) or
            ((fan and 0x03) shl 4) or
            ((if (state.swingAuto) 1 else 0) shl 6) or
            ((if (state.sleep) 1 else 0) shl 7)

        // Byte 1: temperatura, campos de timer desligados.
        b[1] = (state.temperature - 16) and 0x0F

        // Byte 2: horas do timer desligadas, seguido de Turbo/Light/ModelA/XFan.
        b[2] = (if (state.turbo) 1 shl 4 else 0) or
            (if (state.light) 1 shl 5 else 0) or
            (if (state.power && state.model.modelA) 1 shl 6 else 0) or
            (if (state.xFan) 1 shl 7 else 0)

        // Byte 3: unknown1=0101; Celsius e sem grau extra Fahrenheit.
        b[3] = 0x50
        b[4] = (state.swingVertical and 0x0F) or ((state.swingHorizontal and 0x07) shl 4)
        // Byte 5: display off, IFeel off, unknown2=100.
        b[5] = 0x20
        b[6] = 0
        // Byte 7: Econo off + checksum no nibble alto.
        b[7] = checksum(b) shl 4

        val pulses = ArrayList<Int>(140)
        pulses += 9_000
        pulses += 4_500
        for (i in 0..3) appendByte(pulses, b[i])

        // Footer intermediário Gree: 3 bits 010, depois mark + gap.
        appendBits(pulses, 0b010, 3)
        pulses += 620
        pulses += 19_980

        // Segundo bloco de 4 bytes, sem novo header, com footer final.
        for (i in 4..7) appendByte(pulses, b[i])
        pulses += 620
        pulses += 19_980

        return Frame(ByteArray(8) { b[it].toByte() }, pulses.toIntArray())
    }

    private fun appendByte(out: MutableList<Int>, value: Int) = appendBits(out, value, 8)

    private fun appendBits(out: MutableList<Int>, value: Int, count: Int) {
        for (bit in count - 1 downTo 0) {
            out += 620
            out += if (((value ushr bit) and 1) == 1) 1_600 else 540
        }
    }

    private fun checksum(bytes: IntArray): Int {
        var sum = 10
        for (i in 0..3) sum += bytes[i] and 0x0F
        for (i in 4..6) sum += (bytes[i] ushr 4) and 0x0F
        return sum and 0x0F
    }

    fun checksumValid(bytes: ByteArray): Boolean {
        if (bytes.size != 8) return false
        val ints = IntArray(8) { bytes[it].toInt() and 0xFF }
        return ((ints[7] ushr 4) == checksum(ints))
    }
}
