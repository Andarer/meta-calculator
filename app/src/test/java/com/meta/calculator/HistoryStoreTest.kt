package com.meta.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryStoreTest {
    @Test fun mergeDeduplicatesByIdAndKeepsExistingEntry() {
        val existing = HistoryEntry(
            id = "same",
            expression = "2+2",
            result = "4",
            timestamp = 100L
        )
        val importedDuplicate = existing.copy(result = "wrong", timestamp = 200L)
        val importedNew = HistoryEntry(
            id = "new",
            expression = "3×3",
            result = "9",
            timestamp = 300L
        )

        val merged = HistoryStore.merge(
            existing = listOf(existing),
            imported = listOf(importedDuplicate, importedNew)
        )

        assertEquals(2, merged.size)
        assertEquals("4", merged.first { it.id == "same" }.result)
        assertEquals("new", merged.first().id)
    }

    @Test fun mergePlacesPinnedEntriesFirst() {
        val pinned = HistoryEntry("p", "1+1", "2", 1L, pinned = true)
        val recent = HistoryEntry("r", "2+2", "4", 999L)

        val merged = HistoryStore.merge(listOf(recent), listOf(pinned))

        assertEquals("p", merged.first().id)
        assertTrue(merged.first().pinned)
    }

    @Test fun mergeRespectsMaximumEntryCount() {
        val entries = (0..HistoryStore.MAX_ENTRIES).map {
            HistoryEntry("id-$it", "$it+1", (it + 1).toString(), it + 1L)
        }

        val merged = HistoryStore.merge(emptyList(), entries)

        assertEquals(HistoryStore.MAX_ENTRIES, merged.size)
    }
}
