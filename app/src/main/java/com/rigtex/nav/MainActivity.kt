package com.rigtex.nav

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var tvPostNotifStatus: TextView
    private lateinit var tvListenerStatus: TextView
    private lateinit var tvBatteryStatus: TextView
    private lateinit var tvStyleValue: TextView
    private lateinit var tvAutoDismissValue: TextView
    private lateinit var tvCooldownValue: TextView
    private lateinit var tvLastMapsValue: TextView
    private var testSampleIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        NavigationNotificationHelper.ensureChannel(this)

        tvPostNotifStatus = findViewById(R.id.tvPostNotifStatus)
        tvListenerStatus = findViewById(R.id.tvListenerStatus)
        tvBatteryStatus = findViewById(R.id.tvBatteryStatus)
        tvStyleValue = findViewById(R.id.tvStyleValue)
        tvAutoDismissValue = findViewById(R.id.tvAutoDismissValue)
        tvCooldownValue = findViewById(R.id.tvCooldownValue)
        tvLastMapsValue = findViewById(R.id.tvLastMapsValue)

        val app = getString(R.string.app_name)
        val device = getString(R.string.device_name)
        findViewById<TextView>(R.id.tvSubtitle).text = getString(R.string.subtitle, device)
        findViewById<TextView>(R.id.tvGuide).text = getString(R.string.guide_steps, app, device)

        val switchForwarding = findViewById<Switch>(R.id.switchForwarding)
        switchForwarding.isChecked = NavPreferences.isForwardingEnabled(this)
        switchForwarding.setOnCheckedChangeListener { _, isChecked ->
            NavPreferences.setForwardingEnabled(this, isChecked)
            if (!isChecked) {
                NavigationNotificationHelper.cancelNavigationNotification(this)
            }
        }

        findViewById<Button>(R.id.btnRequestPostNotif).setOnClickListener {
            handlePostNotificationPermission()
        }

        findViewById<Button>(R.id.btnOpenListenerSettings).setOnClickListener {
            openSettings(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                "Buka Pengaturan HP, cari \"Akses notifikasi\", lalu aktifkan ${getString(R.string.app_name)}"
            )
        }

        findViewById<Button>(R.id.btnBatterySettings).setOnClickListener {
            openSettings(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                "Buka Pengaturan Baterai HP dan pilih Tanpa Pembatasan untuk ${getString(R.string.app_name)}"
            )
        }

        // Efek sentuh baris pertama dan terakhir mengikuti sudut kartu yang membulat
        findViewById<View>(R.id.cardSettings).clipToOutline = true

        findViewById<View>(R.id.rowStyle).setOnClickListener {
            cycleArrowStyle()
        }

        val rowAutoDismiss = findViewById<View>(R.id.rowAutoDismiss)
        rowAutoDismiss.setOnClickListener {
            NavPreferences.cycleAutoDismissSeconds(this)
            updateStatusViews()
        }
        rowAutoDismiss.setOnLongClickListener {
            showSecondsInputDialog(
                title = "Durasi Auto-Hapus (detik)",
                hint = "Masukkan angka detik (0 = Tetap Tampil)",
                currentValue = NavPreferences.getAutoDismissSeconds(this)
            ) { seconds ->
                NavPreferences.setAutoDismissSeconds(this, seconds)
                updateStatusViews()
            }
            true
        }

        val rowCooldown = findViewById<View>(R.id.rowCooldown)
        rowCooldown.setOnClickListener {
            NavPreferences.cycleCooldownSeconds(this)
            updateStatusViews()
        }
        rowCooldown.setOnLongClickListener {
            showSecondsInputDialog(
                title = "Anti-Spam Jarak (detik)",
                hint = "Masukkan jeda detik (0 = Tanpa Jeda)",
                currentValue = NavPreferences.getCooldownSeconds(this)
            ) { seconds ->
                NavPreferences.setCooldownSeconds(this, seconds)
                updateStatusViews()
            }
            true
        }

        findViewById<View>(R.id.rowLastMaps).setOnClickListener {
            showLastMapsNotice()
        }

        findViewById<Button>(R.id.btnTestBand).setOnClickListener {
            sendTestBandNotification()
        }

        updateStatusViews()
    }

    override fun onResume() {
        super.onResume()
        updateStatusViews()
    }

    private fun handlePostNotificationPermission() {
        if (NavigationNotificationHelper.hasPostNotificationPermission(this)) {
            toast("Izin notifikasi sudah aktif")
            updateStatusViews()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_POST_NOTIFICATIONS)
        } else {
            openAppNotificationSettings()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_POST_NOTIFICATIONS) return

        updateStatusViews()
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            toast("Izin notifikasi diaktifkan")
            return
        }
        toast("Izin notifikasi ditolak")
        // Setelah dua kali ditolak, Android tidak menampilkan pertanyaan lagi
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            openAppNotificationSettings()
        }
    }

    private fun openAppNotificationSettings() {
        openSettings(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            "Buka Pengaturan HP dan izinkan notifikasi untuk ${getString(R.string.app_name)}"
        )
    }

    /** Membuka halaman pengaturan; bila HP tidak punya halaman itu, tampilkan petunjuk manual. */
    private fun openSettings(intent: Intent, fallbackHint: String) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast(fallbackHint, Toast.LENGTH_LONG)
        } catch (_: SecurityException) {
            toast(fallbackHint, Toast.LENGTH_LONG)
        }
    }

    private fun sendTestBandNotification() {
        if (!NavigationNotificationHelper.hasPostNotificationPermission(this)) {
            toast("Aktifkan izin notifikasi terlebih dahulu")
            return
        }

        val samples = listOf(
            Triple("200 m", DirectionArt.Type.LEFT, "Jl. Jend. Sudirman"),
            Triple("50 m", DirectionArt.Type.U_TURN, "Jl. Sudirman"),
            Triple("300 m", DirectionArt.Type.ROUNDABOUT, "Jl. Merdeka"),
            Triple("150 m", DirectionArt.Type.RIGHT, "Jl. Gatot Subroto"),
            Triple("500 m", DirectionArt.Type.STRAIGHT, "Jl. Thamrin")
        )
        val (distance, direction, road) = samples[testSampleIndex % samples.size]
        testSampleIndex++

        val (title, body) = DirectionArt.formatNotification(
            context = this,
            distance = distance,
            direction = direction,
            roadOrDetail = road
        )
        val sent = NavigationNotificationHelper.showNavigationNotification(
            context = this,
            title = title,
            body = body
        )

        toast(
            if (sent) "Notifikasi tes dikirim ke ${getString(R.string.device_name)}" else "Gagal mengirim notifikasi tes"
        )
    }

    private fun updateStatusViews() {
        val postGranted = NavigationNotificationHelper.hasPostNotificationPermission(this)
        val listenerEnabled = isNotificationListenerEnabled()
        val batteryUnrestricted = isIgnoringBatteryOptimizations()

        tvPostNotifStatus.text = if (postGranted) "Aktif ✓" else "Belum Aktif ✕"
        tvListenerStatus.text = if (listenerEnabled) "Aktif ✓" else "Belum Aktif ✕"
        tvBatteryStatus.text = if (batteryUnrestricted) "Tanpa Batas ✓" else "Dibatasi ✕"

        tvStyleValue.text = DirectionArt.getSelectedStyle(this).label
        tvAutoDismissValue.text = NavPreferences.formatAutoDismissLabel(
            NavPreferences.getAutoDismissSeconds(this)
        )
        tvCooldownValue.text = NavPreferences.formatCooldownLabel(
            NavPreferences.getCooldownSeconds(this)
        )
        tvLastMapsValue.text = LastMapsNotice.current?.summary ?: "Belum ada"
    }

    /** Isi notifikasi Google Maps terakhir, untuk dicek atau disalin bila arahnya tidak sesuai. */
    private fun showLastMapsNotice() {
        val last = LastMapsNotice.current
        if (last == null) {
            toast("Mulai navigasi di Google Maps dulu, lalu buka lagi menu ini", Toast.LENGTH_LONG)
            return
        }

        val details = last.details() +
            "\nAndroid ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}"
        val padding = dp(20)
        val content = TextView(this).apply {
            text = details
            typeface = Typeface.MONOSPACE
            textSize = 11f
            setTextIsSelectable(true)
            setPadding(padding, dp(12), padding, 0)
        }
        AlertDialog.Builder(this)
            .setTitle("Data Maps Terakhir")
            .setView(ScrollView(this).apply { addView(content) })
            .setPositiveButton("Salin") { _, _ ->
                getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("Data Maps", details))
                toast("Data disalin")
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showSecondsInputDialog(
        title: String,
        hint: String,
        currentValue: Int,
        onSave: (Int) -> Unit
    ) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(currentValue.toString())
            setSelection(text.length)
        }

        val container = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(input)
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(hint)
            .setView(container)
            .setPositiveButton("Simpan") { _, _ ->
                val value = input.text?.toString()?.trim()?.toIntOrNull()
                if (value == null) {
                    toast("Masukkan angka yang valid")
                } else {
                    onSave(value)
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun cycleArrowStyle() {
        val styles = NavPreferences.getAvailableStyles(this)
        val current = DirectionArt.getSelectedStyle(this)
        val next = styles[(styles.indexOf(current) + 1) % styles.size]
        DirectionArt.setSelectedStyle(this, next)
        updateStatusViews()
        sendTestBandNotification()
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java) ?: return false
        return powerManager.isIgnoringBatteryOptimizations(packageName)
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        ) ?: return false

        val expected = ComponentName(this, MapsNotificationListener::class.java)
        return enabledListeners.split(":").any { ComponentName.unflattenFromString(it) == expected }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(message: String, duration: Int = Toast.LENGTH_SHORT) {
        Toast.makeText(this, message, duration).show()
    }

    companion object {
        private const val REQUEST_POST_NOTIFICATIONS = 10
    }
}
