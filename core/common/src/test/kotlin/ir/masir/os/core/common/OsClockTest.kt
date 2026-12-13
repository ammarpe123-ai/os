package ir.masir.os.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class OsClockTest {
    @Test fun clockCanBeDeterministic() {
        val fixed = OsClock { 1_800_000_000_000L }
        assertEquals(1_800_000_000_000L, fixed.nowEpochMillis())
    }
}
