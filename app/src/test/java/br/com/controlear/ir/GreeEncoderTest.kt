package br.com.controlear.ir

import org.junit.Assert.*
import org.junit.Test

class GreeEncoderTest {
    @Test fun frameHasEightBytesAndValidChecksum() {
        val frame = GreeEncoder.encode(GreeEncoder.State(power = true))
        assertEquals(8, frame.bytes.size)
        assertTrue(GreeEncoder.checksumValid(frame.bytes))
    }

    @Test fun powerBitIsSetAndModelBitMatchesYAW1F() {
        val yaw = GreeEncoder.encode(GreeEncoder.State(power = true, model = GreeEncoder.Model.YAW1F))
        val ybo = GreeEncoder.encode(GreeEncoder.State(power = true, model = GreeEncoder.Model.YBOFB))
        assertTrue((yaw.bytes[0].toInt() and 0x08) != 0)
        assertTrue((yaw.bytes[2].toInt() and 0x40) != 0)
        assertEquals(0, ybo.bytes[2].toInt() and 0x40)
    }

    @Test fun greePulseSequenceContainsExactIntermediateFooterAndBothBlocks() {
        val p = GreeEncoder.encode(GreeEncoder.State()).pulsesMicros
        assertEquals(140, p.size)
        assertEquals(9_000, p[0])
        assertEquals(4_500, p[1])
        // Após 32 bits: 3 bits 010 e o mark/gap de separação.
        val footerStart = 2 + 32 * 2
        assertArrayEquals(intArrayOf(620, 540, 620, 1_600, 620, 540, 620, 19_980),
            p.copyOfRange(footerStart, footerStart + 8))
        assertEquals(620, p[p.lastIndex - 1])
        assertEquals(19_980, p.last())
    }

    @Test fun allGreeModelsEncodePowerOnOnlyAndValidChecksums() {
        GreeEncoder.Model.values().forEach { model ->
            val frame = GreeEncoder.encode(GreeEncoder.State(power = true, model = model))
            assertTrue((frame.bytes[0].toInt() and 0x08) != 0)
            assertTrue(GreeEncoder.checksumValid(frame.bytes))
        }
    }

    @Test fun dryModeForcesLowFan() {
        val frame = GreeEncoder.encode(GreeEncoder.State(mode = GreeEncoder.Mode.DRY, fan = GreeEncoder.Fan.HIGH))
        assertEquals(1, (frame.bytes[0].toInt() ushr 4) and 0x03)
    }
}
