package br.com.controlear.ir

import org.junit.Assert.*
import org.junit.Test

class GreeEncoderTest {
    @Test fun frameHasEightBytesAndValidChecksum() {
        val frame = GreeEncoder.encode(GreeEncoder.State(power = true))
        assertEquals(8, frame.bytes.size)
        assertTrue(GreeEncoder.checksumValid(frame.bytes))
    }

    @Test fun powerBitIsAlwaysSetForSafeDefault() {
        val bytes = GreeEncoder.encode(GreeEncoder.State()).bytes
        assertTrue((bytes[0].toInt() and 0x08) != 0)
    }

    @Test fun pulseFrameHasExpectedCarrierIndependentTimings() {
        val frame = GreeEncoder.encode(GreeEncoder.State()).pulsesMicros
        assertEquals(138, frame.size)
        assertEquals(9000, frame[0])
        assertEquals(4500, frame[1])
        assertTrue(frame.contains(19980))
    }

    @Test fun conservativeCandidatesNeverEncodePowerOff() {
        assertEquals(2, ScanCandidates.firstPass.size)
        ScanCandidates.firstPass.forEach { candidate ->
            val bytes = GreeEncoder.encode(GreeEncoder.State(power = true, model = candidate.model)).bytes
            assertTrue((bytes[0].toInt() and 0x08) != 0)
            assertTrue(GreeEncoder.checksumValid(bytes))
        }
    }
}
