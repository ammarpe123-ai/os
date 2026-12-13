package com.path.player.library

import org.junit.Assert.assertThrows
import org.junit.Test

class MediaStoreScanLimitTest {
    @Test
    fun allowsItemsUntilTheConfiguredLimit() {
        MediaStoreScanLimit.ensureCanAppend(0)
        MediaStoreScanLimit.ensureCanAppend(MediaStoreScanLimit.MAX_ITEMS - 1)
    }

    @Test
    fun rejectsTheFirstItemBeyondTheConfiguredLimit() {
        assertThrows(IllegalStateException::class.java) {
            MediaStoreScanLimit.ensureCanAppend(MediaStoreScanLimit.MAX_ITEMS)
        }
    }

    @Test
    fun rejectsInvalidNegativeCounts() {
        assertThrows(IllegalStateException::class.java) {
            MediaStoreScanLimit.ensureCanAppend(-1)
        }
    }
}
