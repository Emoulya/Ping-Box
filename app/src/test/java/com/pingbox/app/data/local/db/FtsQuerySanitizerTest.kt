package com.pingbox.app.data.local.db

import com.pingbox.app.domain.model.ArchiveFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FtsQuerySanitizerTest {

    @Test
    fun `sanitizes symbols and appends prefix wildcard`() {
        val expr = FtsQuerySanitizer.toSafeMatchExpression("""  "kode-otp" (BCA) + 4829*  """)
        assertEquals("kode* otp* BCA* 4829*", expr)
    }

    @Test
    fun `returns null for blank or punctuation only query`() {
        assertNull(FtsQuerySanitizer.toSafeMatchExpression("   --- () : "))
    }

    @Test
    fun `builds parameterized query with fts join and filters`() {
        val query = FtsQuerySanitizer.buildRecordsQuery(
            filter = ArchiveFilter(
                query = "transfer bca",
                selectedPackages = setOf("com.bca"),
                startEpochDay = 20000L,
                endEpochDay = 20010L,
                pinnedOnly = true
            )
        )
        assertTrue(query.sql.contains("INNER JOIN notification_records_fts"))
        assertTrue(query.sql.contains("nr.isPinned = 1"))
        assertEquals(4, query.argCount)
    }
}
