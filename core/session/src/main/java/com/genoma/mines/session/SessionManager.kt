package com.genoma.mines.session
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.callbackFlow

class SessionManager(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance(),
    accountAccessInitiallyEnabled: Boolean = true
) {
    private val accountAccessEnabled = MutableStateFlow(accountAccessInitiallyEnabled)

    fun setAccountAccessEnabled(enabled: Boolean) {
        accountAccessEnabled.value = enabled
    }


    val currentSession: UserSession
        get() = firebaseAuth.currentUser?.uid?.takeIf { accountAccessEnabled.value }
            ?.let { UserSession.Authenticated(it) }
            ?: UserSession.Guest

    private val authSessions: Flow<UserSession> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val session = auth.currentUser?.uid
                ?.let { UserSession.Authenticated(it) }
                ?: UserSession.Guest

            trySend(session)
        }

        firebaseAuth.addAuthStateListener(listener)

        awaitClose {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }

    val sessionFlow: Flow<UserSession> = authSessions.combine(accountAccessEnabled) { session, enabled ->
        if (enabled) session else UserSession.Guest
    }.distinctUntilChanged()

    fun signOut() {
        firebaseAuth.signOut()
    }
}