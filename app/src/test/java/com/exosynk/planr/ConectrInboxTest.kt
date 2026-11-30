package com.exosynk.planr

import com.exosynk.planr.connect.ConectrInbox
import com.exosynk.planr.connect.ConectrInbox.Action
import com.exosynk.planr.connect.ConectrInbox.Entry
import com.exosynk.planr.connect.ConectrInbox.Inbox
import com.exosynk.planr.connect.ConectrInbox.Pending
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The same rule XPENC uses for Connector's inbox (`decideInbox`). */
class ConectrInboxTest {
    private val pending = Pending("p".repeat(40), "Pixel 7", "2026-11-30T10:00:00.000Z")
    private val inbox = Inbox(baseFileSha = "b".repeat(40), pending = pending)

    @Test fun nothingWaitingDoesNothing() {
        assertEquals(Action.NOTHING, ConectrInbox.decide(inbox.copy(pending = null), "fp", emptyList(), null))
    }

    @Test fun unchangedSinceTheLastSyncIsTakenInWithoutAsking() {
        val memory = listOf(Entry("b".repeat(40), "fp-now", null))
        assertEquals(Action.APPLY_NOW, ConectrInbox.decide(inbox, "fp-now", memory, null))
    }

    @Test fun changesOfItsOwnAreAskedAbout() {
        val memory = listOf(Entry("b".repeat(40), "fp-then", null))
        assertEquals(Action.ASK, ConectrInbox.decide(inbox, "fp-now", memory, null))
        // An unknown base can't vouch for anything either.
        assertEquals(Action.ASK, ConectrInbox.decide(inbox, "fp-now", emptyList(), null))
    }

    @Test fun notNowIsntAskedAgain() {
        assertEquals(Action.NOTHING, ConectrInbox.decide(inbox, "fp", emptyList(), pending.sha))
    }

    @Test fun alreadyTakenInOnlyTellsConectr() {
        val memory = listOf(Entry(pending.sha, "fp", 123L))
        assertEquals(Action.CONFIRM, ConectrInbox.decide(inbox, "other", memory, null))
    }

    @Test fun readsConectrsInbox() {
        val parsed = ConectrInbox.parse(
            """{"version":1,"baseFileSha":"${"b".repeat(40)}","pending":{"sha":"${pending.sha}",
               "commitSha":"c1","deviceName":"Pixel 7","backupModifiedAt":"2026-11-30T10:00:00.000Z"}}""",
        )!!
        assertEquals(inbox, parsed)
        assertNull(ConectrInbox.parse("""{"version":1,"baseFileSha":null,"pending":null}""")!!.pending)
        assertNull(ConectrInbox.parse("not json"))
    }

    @Test fun fingerprintIsTheDataNotTheMomentOrThePhone() {
        val a = """{"format":"planr-backup","exportedAt":1,"device":"x","deviceName":"A","appVersion":"0.7.0",
                    "settings":{"theme":"DARK"},"reminders":[{"id":1,"title":"Rent"}],"notes":[]}"""
        val b = """{"notes":[],"reminders":[{"title":"Rent","id":1}],"format":"planr-backup","exportedAt":99,
                    "device":"y","deviceName":"B","appVersion":"0.8.0","settings":{"theme":"LIGHT"}}"""
        assertEquals(ConectrInbox.fingerprint(a), ConectrInbox.fingerprint(b))
        val c = a.replace("Rent", "Rent paid")
        assertNotEquals(ConectrInbox.fingerprint(a), ConectrInbox.fingerprint(c))
    }

    @Test fun gitBlobShaMatchesGit() {
        // `git hash-object` of an empty file and of "hello\n".
        assertEquals("e69de29bb2d1d6434b8b29ae775ad8c2e48c5391", ConectrInbox.gitBlobSha(ByteArray(0)))
        assertEquals("ce013625030ba8dba906f756967f9e9ca394464a", ConectrInbox.gitBlobSha("hello\n".toByteArray()))
    }
}
