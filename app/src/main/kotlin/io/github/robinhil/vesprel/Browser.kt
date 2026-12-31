package io.github.robinhil.vesprel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log

private const val TAG = "Vesprel"

/**
 * Shows [address], an http or https one that a page chose, in the browser of the phone. Nothing
 * else is taken from the page: no component, no extra, no `intent:` address.
 */
fun Context.openInBrowser(address: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(address).normalizeScheme())
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(intent)
    } catch (e: RuntimeException) {
        // No browser, or an address too long for Android to carry: the page must not crash the app.
        // The message is left out of the log: it may hold the address.
        Log.w(TAG, "Link not opened: ${e.javaClass.simpleName}")
    }
}
