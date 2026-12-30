package io.github.theminionooo.tokenmonitor.data.protocol

import io.github.theminionooo.tokenmonitor.domain.SystemReading
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class DesktopV117Test {
    @Test fun `stored responses list what each computer could measure`() {
        verify { requireNotNull(javaClass.getResource("/protocol/v0.117.0/$it")).readText() }
    }

    @Test fun `released Hubs list what each computer could measure`() {
        val directory = System.getenv("TOKEN_MONITOR_CONTRACT_DIR")
        assumeTrue("Supply responses from the pinned Hub contract harness", !directory.isNullOrBlank())
        verify { File(requireNotNull(directory), it).readText() }
    }

    @Test fun `a row that can't be trusted is left out and a value that can't is empty`() {
        val rows = HubProtocolParser.decodeSystemReadings("""{"devices":[
            {"deviceId":"","ram":1,"total":2,"ageMs":0},
            {"deviceId":"no-memory","ram":null,"total":2,"ageMs":0},
            {"deviceId":"too-full","ram":3,"total":2,"ageMs":0},
            {"deviceId":"odd","cpu":140,"gpu":"7","rx":-1,"tx":5,"ram":1,"total":2,"ageMs":0},
            {"deviceId":"odd","cpu":1,"ram":1,"total":2,"ageMs":0}, 7]}""", now = 9_000)
        assertEquals(listOf(SystemReading("odd", 9_000, ram = 1.0, total = 2.0, tx = 5.0)), rows)
    }

    private fun verify(read: (String) -> String) {
        for (prefix in listOf("", "worker/")) {
            val rows = HubProtocolParser.decodeSystemReadings(read(prefix + "v117-system.json"), now = 100_000).associateBy { it.deviceId }
            assertEquals(SystemReading("synthetic-v117-desk", 99_000, 41.5, 12.0, 8_589_934_592.0, 17_179_869_184.0, 250_000.0, 12_000.0, 4_000_000.0, 900_000.0), rows["synthetic-v117-desk"])
            assertEquals(SystemReading("synthetic-v117-laptop", 99_000, 5.0, null, 4_294_967_296.0, 8_589_934_592.0, 100.0, 50.0, null, null), rows["synthetic-v117-laptop"])
        }
    }
}
