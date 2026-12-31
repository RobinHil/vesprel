package io.github.robinhil.vesprel

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.Switch

/** Opened by the shortcut of the app icon. */
class SettingsActivity : Activity() {
    private val blocker get() = (application as VesprelApp).blocker
    private lateinit var blockAds: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        window.setBackgroundDrawableResource(R.color.background)
        findViewById<View>(R.id.settings).fitBetweenBars()
        blockAds = findViewById(R.id.block_ads)
    }

    override fun onResume() {
        super.onResume()
        blocker.read(::show)
    }

    /** The switch cannot be used while the engine has no uBlock Origin to tell about. */
    private fun show(ublock: Extension?) {
        blockAds.setOnCheckedChangeListener(null)
        blockAds.isEnabled = ublock != null
        blockAds.isChecked = ublock?.enabled == true
        blockAds.setOnCheckedChangeListener { _, checked ->
            blockAds.isEnabled = false
            blocker.setEnabled(checked, ::show)
        }
    }
}
