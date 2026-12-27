package com.archimede.drivesecurity

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import java.security.MessageDigest

@Suppress("DEPRECATION")
class Inventory(private val context: Context) {
    private val pm = context.packageManager
    private fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
    fun scan(): Snapshot {
        val listed = pm.getInstalledPackages(0)
        val rows = mutableListOf<AppRecord>()
        var complete = listed.size <= 3000
        for (entry in listed.take(3000)) {
            try {
                val sigFlag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
                val info = pm.getPackageInfo(entry.packageName, sigFlag or PackageManager.GET_PERMISSIONS)
                val app = info.applicationInfo ?: throw IllegalStateException("ApplicationInfo missing")
                val current = if (Build.VERSION.SDK_INT >= 28)
                    info.signingInfo?.apkContentsSigners.orEmpty() else info.signatures.orEmpty()
                val history = if (Build.VERSION.SDK_INT >= 28)
                    info.signingInfo?.signingCertificateHistory.orEmpty() else emptyArray()
                val installer = try {
                    if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(info.packageName).installingPackageName
                    else pm.getInstallerPackageName(info.packageName)
                } catch (_: Exception) { null }
                rows.add(AppRecord(
                    info.packageName, pm.getApplicationLabel(app).toString().take(200),
                    if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong(),
                    info.versionName.orEmpty().take(200), info.firstInstallTime, info.lastUpdateTime,
                    current.map { digest(it.toByteArray()) }.toSet(), history.map { digest(it.toByteArray()) }.toSet(),
                    installer, (app.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0,
                    info.requestedPermissions.orEmpty().contains("android.permission.REQUEST_INSTALL_PACKAGES"),
                    pm.checkPermission("android.permission.INSTALL_PACKAGES", info.packageName) == PackageManager.PERMISSION_GRANTED
                ))
            } catch (_: Exception) { complete = false }
        }
        return Snapshot(System.currentTimeMillis(), rows.sortedBy { it.pkg }, complete && rows.any { it.pkg == context.packageName })
    }
    private fun setting(key: String): Observation = try {
        when (Settings.Global.getInt(context.contentResolver, key)) {
            0 -> Observation.DISABLED
            1 -> Observation.ENABLED
            else -> Observation.UNKNOWN
        }
    } catch (_: Exception) { Observation.UNKNOWN }
    fun diagnostics(): Diagnostics {
        val network = try {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            val active = cm.activeNetwork
            if (active == null) "Nessuna rete predefinita" else {
                val c = cm.getNetworkCapabilities(active)
                when {
                    c == null -> "Sconosciuta"
                    c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                    c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                    c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile"
                    else -> "Altro trasporto"
                }
            }
        } catch (_: Exception) { "Sconosciuta" }
        val owner = try { context.getSystemService(DevicePolicyManager::class.java).isDeviceOwnerApp(context.packageName) }
            catch (_: Exception) { null }
        return Diagnostics(setting(Settings.Global.ADB_ENABLED), setting("adb_wifi_enabled"), network, owner)
    }
}
