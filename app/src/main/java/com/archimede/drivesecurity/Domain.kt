package com.archimede.drivesecurity

data class AppRecord(
    val pkg: String, val label: String, val version: Long, val versionName: String,
    val installed: Long, val updated: Long, val signers: Set<String>, val history: Set<String>,
    val installer: String?, val system: Boolean, val requestsInstall: Boolean, val installGranted: Boolean
)
enum class ChangeKind { ADDED, REMOVED, UPDATED, SIGNER_CHANGED, REINSTALLED }
data class Change(val time: Long, val kind: ChangeKind, val pkg: String)
data class Snapshot(val time: Long, val apps: List<AppRecord>, val complete: Boolean)
object Diff {
    fun compare(previous: Snapshot?, current: Snapshot): List<Change> {
        if (previous == null || !previous.complete || !current.complete) return emptyList()
        val before = previous.apps.associateBy { it.pkg }
        val after = current.apps.associateBy { it.pkg }
        val changes = mutableListOf<Change>()
        for ((key, now) in after) {
            val old = before[key]
            if (old == null) changes.add(Change(current.time, ChangeKind.ADDED, key))
            else {
                if (old.signers.isNotEmpty() && now.signers.isNotEmpty() && old.signers != now.signers)
                    changes.add(Change(current.time, ChangeKind.SIGNER_CHANGED, key))
                if (old.installed > 0L && now.installed > 0L && old.installed != now.installed)
                    changes.add(Change(current.time, ChangeKind.REINSTALLED, key))
                else if (old.version != now.version || old.updated != now.updated)
                    changes.add(Change(current.time, ChangeKind.UPDATED, key))
            }
        }
        for (key in before.keys - after.keys) changes.add(Change(current.time, ChangeKind.REMOVED, key))
        return changes.sortedWith(compareBy({ it.pkg }, { it.kind.name }))
    }
}
enum class Observation { ENABLED, DISABLED, UNKNOWN }
data class Diagnostics(val usb: Observation, val wireless: Observation, val network: String, val owner: Boolean?)
