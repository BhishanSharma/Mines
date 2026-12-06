package com.genoma.mines.auth.data
import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await
import com.genoma.mines.auth.domain.UserProfile

sealed class GoogleSignInResult {
    data class Success(val profile: UserProfile) : GoogleSignInResult()
    data class Failure(val message: String) : GoogleSignInResult()
    object Cancelled : GoogleSignInResult()
}

sealed class AccountDeletionResult {
    object Success : AccountDeletionResult()
    data class Failure(val message: String) : AccountDeletionResult()
}

class GoogleAuthManager(
    private val context: Context,
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private val credentialManager by lazy {
        CredentialManager.create(context)
    }

    suspend fun signIn(
        webClientId: String,
        activity: Activity
    ): GoogleSignInResult {

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {

            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )

            val credential = response.credential

            if (
                credential is CustomCredential &&
                credential.type ==
                GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {

                val googleIdTokenCredential =
                    GoogleIdTokenCredential.createFrom(credential.data)

                val firebaseCredential =
                    GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)

                val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
                val firebaseUser = authResult.user

                if (firebaseUser == null) {
                    return GoogleSignInResult.Failure("Firebase sign-in returned no user")
                }

                GoogleSignInResult.Success(
                    UserProfile(
                        id = firebaseUser.uid,
                        displayName = googleIdTokenCredential.displayName
                            ?: firebaseUser.displayName,
                        email = firebaseUser.email,
                        photoUrl =
                            googleIdTokenCredential.profilePictureUri?.toString()
                                ?: firebaseUser.photoUrl?.toString()
                    )
                )

            } else {
                GoogleSignInResult.Failure(
                    "Unexpected credential type"
                )
            }

        } catch (e: GoogleIdTokenParsingException) {

            GoogleSignInResult.Failure(
                "Could not parse Google ID token"
            )

        } catch (e: GetCredentialException) {

            GoogleSignInResult.Failure(
                e.message ?: "Sign-in failed"
            )

        } catch (e: Exception) {

            GoogleSignInResult.Failure(
                e.message ?: "Firebase sign-in failed"
            )
        }
    }

    suspend fun signOut() {

        try {
            firebaseAuth.signOut()

            credentialManager.clearCredentialState(
                ClearCredentialStateRequest()
            )

        } catch (e: Exception) {
            // Nothing to clear.
        }
    }

    /**
     * Permanently deletes the signed-in account and its data, in this order:
     *
     * 1. **Re-authenticate as the current account.** Firebase only allows
     *    deleting an account shortly after sign-in, and the Google account
     *    chooser lets the person pick *any* account. Using `reauthenticate`
     *    (instead of signing in again) means a different account is rejected
     *    rather than silently becoming the one that gets deleted.
     * 2. **Delete the account's data** via [deleteData] - this needs the
     *    still-valid credentials, so it must come before step 3.
     * 3. **Delete the Firebase Auth user.**
     *
     * Because nothing is deleted until re-authentication has succeeded,
     * cancelling or choosing the wrong account leaves everything untouched.
     * If step 3 fails after step 2, the data is already gone; running the
     * deletion again is safe and finishes the job.
     */
    suspend fun deleteAccount(
        webClientId: String,
        activity: Activity,
        deleteData: suspend (uid: String) -> Unit
    ): AccountDeletionResult {

        val user = firebaseAuth.currentUser
            ?: return AccountDeletionResult.Failure("No signed-in user")
        val uid = user.uid

        reauthenticate(user, webClientId, activity)?.let { return it }

        try {
            deleteData(uid)
        } catch (e: Exception) {
            return AccountDeletionResult.Failure(
                e.message ?: "Couldn't delete your data. Please try again."
            )
        }

        return try {
            user.delete().await()
            clearLocalCredentialState()
            AccountDeletionResult.Success
        } catch (e: Exception) {
            AccountDeletionResult.Failure(
                "Your data was removed, but the sign-in itself couldn't be " +
                        "deleted yet. Please tap Delete account again."
            )
        }
    }

    /**
     * Asks the person to confirm with Google and re-authenticates [user].
     * Returns `null` on success, or the failure to report.
     */
    private suspend fun reauthenticate(
        user: FirebaseUser,
        webClientId: String,
        activity: Activity
    ): AccountDeletionResult.Failure? {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val credential = credentialManager.getCredential(
                context = activity,
                request = request
            ).credential

            if (
                credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
                null
            } else {
                AccountDeletionResult.Failure("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            AccountDeletionResult.Failure("Account deletion cancelled")
        } catch (e: FirebaseAuthException) {
            // Typically ERROR_USER_MISMATCH: a different Google account was picked.
            AccountDeletionResult.Failure(
                "Please choose the same Google account you are signed in with."
            )
        } catch (e: Exception) {
            AccountDeletionResult.Failure(
                e.message ?: "Couldn't confirm your account. Please try again."
            )
        }
    }

    private suspend fun clearLocalCredentialState() {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            // Nothing to clear.
        }
    }
}
