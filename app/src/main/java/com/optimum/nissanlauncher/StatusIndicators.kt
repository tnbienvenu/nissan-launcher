package com.optimum.nissanlauncher

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView

/**
 * Icônes d'état réelles : Wi-Fi, données mobiles, Bluetooth (activé ou non).
 * Une icône d'état inactive est estompée ; aucune valeur n'est simulée.
 * [onOnlineChanged] signale la présence d'une connexion Internet (état « Hors connexion » de la carte).
 */
class StatusIndicators(private val activity: Activity, private val onOnlineChanged: (Boolean) -> Unit) {

    private val handler = Handler(Looper.getMainLooper())
    private val wifi: ImageView? = activity.findViewById(R.id.statusWifi)
    private val mobile: ImageView? = activity.findViewById(R.id.statusMobile)
    private val bt: ImageView? = activity.findViewById(R.id.statusBt)
    private val cm = activity.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = post()
        override fun onLost(network: Network) = post()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = post()
    }

    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = post()
    }

    private fun post() {
        handler.post { render() }
    }

    fun start() {
        try {
            cm?.registerDefaultNetworkCallback(callback)
            activity.registerReceiver(btReceiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED))
            registered = true
        } catch (e: Exception) {
            // service absent : les icônes restent estompées
        }
        render()
    }

    fun stop() {
        if (!registered) return
        try {
            cm?.unregisterNetworkCallback(callback)
            activity.unregisterReceiver(btReceiver)
        } catch (e: Exception) {
            // ignoré
        }
        registered = false
    }

    private fun render() {
        val caps = try {
            cm?.getNetworkCapabilities(cm.activeNetwork)
        } catch (e: Exception) {
            null
        }
        val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val onMobile = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        wifi?.let { dim(it, onWifi) }
        mobile?.let { dim(it, onMobile) }
        bt?.let { dim(it, bluetoothOn()) }
        onOnlineChanged(online)
    }

    @Suppress("DEPRECATION", "MissingPermission")
    private fun bluetoothOn(): Boolean = try {
        BluetoothAdapter.getDefaultAdapter()?.isEnabled == true
    } catch (e: SecurityException) {
        false
    }

    private fun dim(view: View, active: Boolean) {
        view.alpha = if (active) 1f else 0.3f
    }
}
