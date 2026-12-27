package com.archimede.drivesecurity

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors

class MainActivity : Activity() {
    companion object {
        private val worker = Executors.newSingleThreadExecutor()
        private const val EXPORT_REQUEST = 14
    }
    private val handler = Handler(Looper.getMainLooper())
    private var active = false
    private var registered = false
    private var scanning = false
    private var rescan = false
    private var tab = 0
    private var filter = ""
    private var page = 0
    private var current: Snapshot? = null
    private var events = emptyList<Change>()
    private var diagnostics: Diagnostics? = null
    private var message = "Nessuna scansione acquisita"
    private lateinit var body: LinearLayout
    private val prefs by lazy { getSharedPreferences("ui_settings", MODE_PRIVATE) }
    private val day get() = when (prefs.getString("theme","system")) {
        "light" -> true
        "dark" -> false
        else -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
    }
    private val bg get() = Color.parseColor(if (day) "#E5E8ED" else "#07080A")
    private val surface get() = Color.parseColor(if (day) "#F9FAFB" else "#101215")
    private val fg get() = Color.parseColor(if (day) "#202126" else "#F1F1F4")
    private val muted get() = Color.parseColor(if (day) "#555961" else "#B7B9BE")
    private val accent get() = Color.parseColor(if (day) "#C5122B" else "#FF1633")
    private val delayedScan = Runnable { if (active) scan() }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // Only a trigger; no event or package is trusted from the intent.
            handler.removeCallbacks(delayedScan)
            if (active) handler.postDelayed(delayedScan, 400)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt("tab")?.coerceIn(0, 3) ?: 0
        filter = savedInstanceState?.getString("filter").orEmpty()
        render()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("tab", tab); outState.putString("filter", filter)
        super.onSaveInstanceState(outState)
    }
    override fun onStart() {
        super.onStart()
        active = true
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED); addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        try {
            // System-only protected broadcast filter.
            if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_EXPORTED)
            else @Suppress("DEPRECATION") registerReceiver(receiver, f)
            registered = true
        } catch (_: Exception) { registered = false }
        scan()
    }
    override fun onStop() {
        active = false
        handler.removeCallbacks(delayedScan)
        if (registered) { unregisterReceiver(receiver); registered = false }
        super.onStop()
    }
    private fun scan() {
        if (scanning) { rescan = true; return }
        scanning = true; message = "Scansione in corso…"; render()
        val app = applicationContext
        worker.execute {
            try {
                val inventory = Inventory(app)
                val result = inventory.scan()
                val diag = inventory.diagnostics()
                val saved = LocalStore(app).reconcile(result)
                handler.post {
                    if (isDestroyed) return@post
                    current = result; events = saved.events; diagnostics = diag
                    message = if (result.complete) "Scansione completata per l’utente corrente" else
                        "Scansione parziale: riferimento precedente conservato"
                    scanning = false
                    render()
                    if (rescan && active) { rescan = false; scan() }
                }
            } catch (_: Exception) {
                handler.post {
                    if (isDestroyed) return@post
                    message = "Errore di scansione o archivio; dati precedenti non sovrascritti"
                    scanning = false
                    render()
                    if (rescan && active) { rescan = false; scan() }
                }
            }
        }
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
    private fun column() = LinearLayout(this).also { it.orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).also { it.orientation = LinearLayout.HORIZONTAL }
    private fun text(value: String, size: Float, color: Int = fg, bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0,dp(3),0,dp(3))
        }
    private fun outline(fill: Int, stroke: Int = Color.parseColor("#777981")) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(12).toFloat(); setStroke(dp(1),stroke)
    }
    private fun card(title: String): LinearLayout = column().apply {
        background = outline(surface); setPadding(dp(14),dp(12),dp(14),dp(12))
        if (title.isNotEmpty()) addView(text(title,18f,fg,true))
    }
    private fun add(parent: LinearLayout, view: View) {
        parent.addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
    }
    private fun action(label: String, primary: Boolean = false, callback: () -> Unit) =
        Button(this).apply {
            text = label; isAllCaps = false; textSize = 15f; minHeight = dp(48)
            setTextColor(if (primary) Color.WHITE else fg)
            background = outline(if (primary) Color.parseColor("#C5122B") else surface)
            setPadding(dp(8),dp(8),dp(8),dp(8))
            setOnClickListener { callback() }
        }
    private fun stamp(epoch: Long) = DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(epoch))
    private fun render() {
        if (isDestroyed) return
        window.statusBarColor = bg; window.navigationBarColor = bg
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (day)
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0
        val root = column().apply { setBackgroundColor(bg) }
        val header = column().apply {
            setPadding(dp(16),dp(10),dp(16),dp(8))
            addView(text("///  Archimede Security",23f,accent,true))
            addView(text("DriveSecurity · Monitoraggio locale",13f,muted))
        }
        root.addView(header)
        val scroll = ScrollView(this).apply { isFillViewport = true }
        body = column().apply { setPadding(dp(12),dp(4),dp(12),dp(8)) }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        when (tab) { 0 -> dashboard(); 1 -> apps(); 2 -> log(); else -> settings() }
        val labels = listOf("Sicurezza","App","Registro","Impostazioni")
        val dock = column().apply { setBackgroundColor(surface); setPadding(dp(4),dp(4),dp(4),dp(4)) }
        val columns = if (resources.configuration.screenWidthDp < 350 || resources.configuration.fontScale > 1.3f) 2 else 4
        labels.chunked(columns).forEachIndexed { rr, group ->
            val line = row()
            group.forEachIndexed { cc, label ->
                val i = rr * columns + cc
                val item = action(label, tab == i) { tab = i; render() }
                line.addView(item, LinearLayout.LayoutParams(0,-2,1f).apply { marginEnd = dp(3) })
            }
            dock.addView(line)
        }
        root.addView(dock)
        setContentView(root)
    }
    private fun status(value: Observation?) = when(value) {
        Observation.ENABLED -> "Flag attivo"
        Observation.DISABLED -> "Flag disattivo"
        else -> "Sconosciuto"
    }
    private fun dashboard() {
        val scan = current; val diag = diagnostics
        val hero = card("Modalità operativa")
        hero.addView(text("ANALISI",30f,accent,true))
        hero.addView(text("Protezioni non attive",17f,fg,true))
        hero.addView(text(message,14f,muted))
        hero.addView(text(scan?.let { "Ultima acquisizione: " + stamp(it.time) } ?: "Ultima acquisizione: nessuna",13f,muted))
        hero.addView(action(if (scanning) "Scansione in corso…" else "Avvia scansione",true) { scan() }.apply { isEnabled = !scanning })
        add(body,hero)
        val cards = listOf(
            card("App e firme").apply {
                addView(text(scan?.let { "${it.apps.size} app visibili" } ?: "Non acquisito",22f,fg,true))
                addView(text(scan?.let { "${it.apps.count { a -> a.signers.isNotEmpty() }} con certificato rilevato" } ?: "Copertura sconosciuta",14f,muted))
            },
            card("Origini APK").apply {
                addView(text(scan?.let { "${it.apps.count { a -> a.installer != null }} installer noti" } ?: "Non acquisito",17f,fg,true))
                addView(text("Permessi per singola origine non verificati",14f,muted))
            },
            card("Debug USB / Wi-Fi").apply {
                addView(text("USB: " + status(diag?.usb),16f)); addView(text("Wi-Fi: " + status(diag?.wireless),16f))
                addView(text("Flag, non prova di sessione ADB",13f,muted))
            },
            card("Servizi e rete").apply {
                addView(text(diag?.network ?: "Sconosciuta",17f,fg,true))
                addView(text(scan?.let { "${it.apps.count { a -> a.installGranted }} app con INSTALL_PACKAGES" } ?: "Installatori: non acquisiti",14f,muted))
                addView(text("Nessuna ispezione connessioni di altre app",13f,muted))
            }
        )
        if (resources.configuration.screenWidthDp >= 520 && resources.configuration.fontScale <= 1.2f) {
            cards.chunked(2).forEach { pair ->
                val line = row()
                pair.forEachIndexed { i,v -> line.addView(v,LinearLayout.LayoutParams(0,-1,1f).apply { if(i==0) marginEnd=dp(8) }) }
                add(body,line)
            }
        } else cards.forEach { add(body,it) }
        val recent = card("Registro recente")
        if (events.isEmpty()) recent.addView(text("Nessun cambiamento registrato",15f,muted))
        else events.takeLast(3).asReversed().forEach { recent.addView(text("${eventName(it.kind)} · ${it.pkg}",14f)) }
        add(body,recent)
        add(body,card("Amministrazione").apply {
            addView(text("Non disponibile nella versione diagnostica",15f,muted))
            addView(text("Device Owner di DriveSecurity: " + when(diag?.owner) { true -> "rilevato (nessuna policy attiva nell’app)"; false -> "no"; null -> "sconosciuto" },14f))
        })
    }
    private fun eventName(kind: ChangeKind) = when(kind) {
        ChangeKind.ADDED -> "Nuova app rilevata"
        ChangeKind.REMOVED -> "App non più visibile"
        ChangeKind.UPDATED -> "Aggiornamento rilevato"
        ChangeKind.SIGNER_CHANGED -> "Certificato cambiato"
        ChangeKind.REINSTALLED -> "Installazione cambiata"
    }
    private fun apps() {
        add(body,text("Applicazioni visibili",22f,fg,true))
        val input = EditText(this).apply {
            setSingleLine(true); hint = "Cerca nome o pacchetto"; setTextColor(fg); setHintTextColor(muted)
            setText(filter); minHeight = dp(48)
        }
        body.addView(input)
        val list = column(); body.addView(list)
        fun update() {
            list.removeAllViews()
            val found = current?.apps.orEmpty().filter {
                it.pkg.contains(filter,true) || it.label.contains(filter,true)
            }.sortedWith(compareBy({ it.label.lowercase() },{ it.pkg }))
            val pages = maxOf(1,(found.size+29)/30); page = page.coerceIn(0,pages-1)
            list.addView(text("${found.size} risultati · pagina ${page+1}/$pages",14f,muted))
            for (record in found.drop(page*30).take(30)) {
                val item = card(record.label.ifBlank { record.pkg })
                item.addView(text(record.pkg,13f,muted))
                item.addView(text("v${record.versionName.ifBlank { record.version.toString() }} · " + if(record.system) "Sistema" else "Utente",14f))
                item.addView(action("Dettagli firma e origine") { details(record) })
                add(list,item)
            }
            if (page>0) add(list,action("Pagina precedente") { page--; update() })
            if (page+1<pages) add(list,action("Pagina successiva") { page++; update() })
        }
        input.addTextChangedListener(object: TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filter=s?.toString().orEmpty(); page=0; update()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        update()
    }
    private fun details(a: AppRecord) {
        val content = column().apply {
            setPadding(dp(18),dp(10),dp(18),dp(12))
            addView(text(a.pkg,14f))
            addView(text("Versione: ${a.versionName} (${a.version})",14f))
            addView(text("Installer: ${a.installer ?: "non noto"}",14f))
            addView(text("Richiede origini sconosciute: ${if(a.requestsInstall) "sì (non prova autorizzazione)" else "no"}",14f))
            addView(text("INSTALL_PACKAGES concesso: ${if(a.installGranted) "sì" else "no"}",14f))
            addView(text("Certificati correnti SHA-256",16f,fg,true))
            addView(text(a.signers.sorted().joinToString("\n").ifBlank { "Non disponibili" },13f).apply { setTextIsSelectable(true) })
            addView(text("Storia certificati SHA-256",16f,fg,true))
            addView(text(a.history.sorted().joinToString("\n").ifBlank { "Non disponibile" },13f).apply { setTextIsSelectable(true) })
            addView(text("Identità riferita dal PackageManager. Non è verifica indipendente dell'APK o giudizio di affidabilità.",13f,muted))
        }
        val scroll=ScrollView(this).apply { setBackgroundColor(surface); addView(content) }
        AlertDialog.Builder(this,if(day) android.R.style.Theme_Material_Light_Dialog_Alert else android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(a.label.take(100)).setView(scroll).setPositiveButton("Chiudi",null).show()
    }
    private fun log() {
        add(body,text("Registro locale",22f,fg,true))
        add(body,text("Differenze fra acquisizioni complete. Non è un audit continuo; un’app non più visibile non prova una disinstallazione. Ultimi 500 eventi conservati.",14f,muted))
        add(body,action("Esporta riepilogo anonimo",true) { export() })
        if(events.isEmpty()) add(body,card("Nessun cambiamento acquisito"))
        events.takeLast(100).asReversed().forEach {
            add(body,card(eventName(it.kind)).apply { addView(text(it.pkg,14f)); addView(text(stamp(it.time),13f,muted)) })
        }
        if (events.size>100) add(body,text("Visualizzazione degli ultimi 100 eventi.",13f,muted))
    }
    private fun settings() {
        add(body,text("Impostazioni",22f,fg,true))
        add(body,card("Tema").apply {
            val current=prefs.getString("theme","system")
            listOf("system" to "Sistema","light" to "Chiaro","dark" to "Scuro").forEach { (key,label) ->
                addView(action(label,current==key) { prefs.edit().putString("theme",key).apply(); render() })
            }
        })
        add(body,card("Privacy e limiti").apply {
            addView(text("Nessun permesso Internet. Inventario e registro nello spazio privato dell’app. Esportazione esplicita e senza identificativi delle app.",15f))
            addView(text("Non osserva ogni utente, connessione o installazione. Nessuna policy, PIN amministrativo o blocco installazioni in questa fase.",15f,muted))
            addView(text("Ricezione eventi in primo piano: " + if(registered) "registrata" else "non disponibile",14f))
        })
        add(body,card("Versione").apply { addView(text("0.1.0-dev · Diagnostica",15f)) })
    }
    private fun export() {
        val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type="text/plain"
            putExtra(Intent.EXTRA_TITLE,"DriveSecurity-report.txt")
        }
        try { startActivityForResult(intent,EXPORT_REQUEST) }
        catch (_: Exception) { Toast.makeText(this,"Selettore documenti non disponibile",Toast.LENGTH_LONG).show() }
    }
    @Deprecated("Activity result used with platform document picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode!=EXPORT_REQUEST || resultCode!=RESULT_OK) return
        val uri=data?.data ?: return
        val s=current; val d=diagnostics; val changes=events
        val content=buildString {
            appendLine("DriveSecurity 0.1.0-dev — ANALISI, protezioni non attive")
            appendLine("Acquisizione: " + (s?.let { stamp(it.time) } ?: "nessuna"))
            appendLine("Copertura: " + when(s?.complete){true->"elenco visibile utente corrente";false->"parziale";null->"sconosciuta"})
            appendLine("App visibili: " + (s?.apps?.size?.toString() ?: "sconosciuto"))
            appendLine("Flag USB: " + status(d?.usb)); appendLine("Flag Wi-Fi: " + status(d?.wireless))
            appendLine("Connessione predefinita: " + (d?.network ?: "sconosciuta"))
            appendLine("Eventi conservati: ${changes.size}")
            for(kind in ChangeKind.entries) appendLine("${eventName(kind)}: ${changes.count { it.kind==kind }}")
            appendLine("Non contiene nomi pacchetto, certificati, IP o identificativi. Nessuna prova di sessioni remote o inventario completo del dispositivo.")
        }
        worker.execute {
            val success=try {
                (contentResolver.openOutputStream(uri,"wt") ?: error("No stream")).use { it.write(content.toByteArray(Charsets.UTF_8)) }; true
            } catch (_: Exception) { false }
            handler.post { if(!isDestroyed) Toast.makeText(this,if(success) "Riepilogo esportato" else "Esportazione non riuscita",Toast.LENGTH_LONG).show() }
        }
    }
}
