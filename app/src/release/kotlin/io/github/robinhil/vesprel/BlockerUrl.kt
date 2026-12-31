package io.github.robinhil.vesprel

import android.content.Intent

/** Only the debug build installs another package than Mozilla's latest. */
val Intent.blockerUrl: String? get() = null
