package com.archimede.drivesecurity
import org.junit.Assert.*
import org.junit.Test
class DiffTest {
    private fun app(pkg: String, version: Long = 1, signers: Set<String> = setOf("a"), installed: Long = 10) =
        AppRecord(pkg,pkg,version,"",installed,version,signers,emptySet(),null,false,false,false)
    private fun snap(vararg apps: AppRecord, complete: Boolean = true) = Snapshot(100,apps.toList(),complete)
    @Test fun initialIsNotInstallation() { assertTrue(Diff.compare(null,snap(app("a"))).isEmpty()) }
    @Test fun unchanged() { assertTrue(Diff.compare(snap(app("a")),snap(app("a"))).isEmpty()) }
    @Test fun additionRemovalAndUpdate() {
        val result = Diff.compare(snap(app("a"),app("b")),snap(app("a",2),app("c")))
        assertEquals(setOf(ChangeKind.UPDATED,ChangeKind.REMOVED,ChangeKind.ADDED),result.map { it.kind }.toSet())
    }
    @Test fun partialNeverInventsRemoval() { assertTrue(Diff.compare(snap(app("a")),snap(complete=false)).isEmpty()) }
    @Test fun unknownSignerNotChange() { assertTrue(Diff.compare(snap(app("a")),snap(app("a",signers=emptySet()))).isEmpty()) }
    @Test fun multiSignerSetChanges() { assertEquals(ChangeKind.SIGNER_CHANGED,Diff.compare(snap(app("a",signers=setOf("a","b"))),snap(app("a",signers=setOf("a")))).single().kind) }
    @Test fun reinstall() { assertEquals(ChangeKind.REINSTALLED,Diff.compare(snap(app("a")),snap(app("a",installed=20))).single().kind) }
}
