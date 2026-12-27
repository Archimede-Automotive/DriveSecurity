package com.archimede.drivesecurity

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Saved(val snapshot: Snapshot?, val events: List<Change>)
class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("private_inventory_v1", Context.MODE_PRIVATE)
    private fun strings(a: JSONArray): Set<String> = (0 until a.length()).map { a.getString(it) }.toSet()
    private fun array(s: Set<String>) = JSONArray(s.sorted())
    private fun pack(a: AppRecord) = JSONObject().apply {
        put("pkg", a.pkg); put("label", a.label); put("version", a.version); put("versionName", a.versionName)
        put("installed", a.installed); put("updated", a.updated); put("signers", array(a.signers)); put("history", array(a.history))
        put("installer", a.installer ?: JSONObject.NULL); put("system", a.system)
        put("requestsInstall", a.requestsInstall); put("installGranted", a.installGranted)
    }
    private fun unpack(o: JSONObject) = AppRecord(o.getString("pkg"), o.getString("label"),
        o.getLong("version"), o.getString("versionName"), o.getLong("installed"), o.getLong("updated"),
        strings(o.getJSONArray("signers")), strings(o.getJSONArray("history")),
        if (o.isNull("installer")) null else o.getString("installer"), o.getBoolean("system"),
        o.getBoolean("requestsInstall"), o.getBoolean("installGranted"))
    fun load(): Saved {
        val raw = prefs.getString("state", null) ?: return Saved(null, emptyList())
        val o = JSONObject(raw)
        require(o.getInt("schema") == 1)
        val a = o.getJSONArray("apps"); val e = o.getJSONArray("events")
        require(a.length() <= 3000 && e.length() <= 500)
        val snapshot = Snapshot(o.getLong("time"), (0 until a.length()).map { unpack(a.getJSONObject(it)) }, true)
        val changes = (0 until e.length()).map {
            val x = e.getJSONObject(it); Change(x.getLong("time"), ChangeKind.valueOf(x.getString("kind")), x.getString("pkg"))
        }
        return Saved(snapshot, changes)
    }
    fun reconcile(current: Snapshot): Saved {
        val old = load() // corruption is an error, never silently overwrite
        if (!current.complete) return old
        val events = (old.events + Diff.compare(old.snapshot, current)).takeLast(500)
        val o = JSONObject().apply {
            put("schema", 1); put("time", current.time)
            put("apps", JSONArray(current.apps.map { pack(it) }))
            put("events", JSONArray(events.map { JSONObject().put("time", it.time).put("kind", it.kind.name).put("pkg", it.pkg) }))
        }
        check(prefs.edit().putString("state", o.toString()).commit()) { "Local write failed" }
        return Saved(current, events)
    }
}
