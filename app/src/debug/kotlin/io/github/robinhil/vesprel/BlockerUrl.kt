package io.github.robinhil.vesprel

import android.content.Intent

/**
 * Another uBlock Origin to install, such as an older one to try its update:
 * `am start ... --es blocker_url <address>`.
 */
val Intent.blockerUrl: String? get() = getStringExtra("blocker_url")
