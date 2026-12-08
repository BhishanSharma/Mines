package com.genoma.mines.userfeedback.data
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

data class FeedbackSubmission(
    val userId: String?,
    val userName: String,
    val userEmail: String,
    val description: String,
    val screenshotCount: Int,
    /** Shrunk JPEGs, Base64-encoded (see [ScreenshotEncoder]). */
    val screenshots: List<String> = emptyList()
)

class FirestoreFeedbackRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun submitFeedback(feedback: FeedbackSubmission) {
        val doc = hashMapOf(
            "userId" to feedback.userId,
            "userName" to feedback.userName,
            "userEmail" to feedback.userEmail,
            "description" to feedback.description,
            "screenshotCount" to feedback.screenshotCount,
            "screenshots" to feedback.screenshots,
            "createdAt" to FieldValue.serverTimestamp()
        )

        firestore.collection("feedback")
            .document()
            .set(doc)
            .await()
    }
}