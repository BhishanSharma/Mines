package com.genoma.mines

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug builds: emulators and sideloaded builds can't pass Play Integrity, so
 * use the debug provider. On first run it logs a debug token (Logcat, tag
 * "DebugAppCheckProvider"); register that token in Firebase console ->
 * App Check -> your app -> Manage debug tokens.
 */
object AppCheckInstaller {
    fun install() {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
    }
}