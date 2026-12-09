package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Date

data class UnreadCatchUpSummary(
    val unreadCount: Int,
    val chatCount: Int,
    val latestMessageAtMs: Long,
    val singleTargetUrl: String?,
)

class PushTokenRepository(
    private val db: FirebaseFirestore,
    private val prefs: AppPreferences,
    private val webOrigin: String,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
        prefs = AppPreferences(context.applicationContext),
        webOrigin = context.applicationContext.getString(R.string.airhub_web_origin),
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun syncPushToken(
        explicitFcmToken: String? = null,
        permissionState: String,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pushTokens"
        return try {
            val uid = requireUserId()
            val tokenId = prefs.getOrCreateDeviceTokenId()
            val fcmToken = (explicitFcmToken?.takeIf { it.isNotBlank() }
                ?: FirebaseMessaging.getInstance().token.await())
                .trim()
                .take(512)
            require(fcmToken.isNotBlank()) { "FCM registration token is empty" }
            val normalizedPerm = if (permissionState in ALLOWED_PERMISSION_STATES) permissionState else "default"

            val docRef = db.collection("users")
                .document(uid)
                .collection("pushTokens")
                .document(tokenId)
            docPath = docRef.path

            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = mapOf(
                    "tokenType" to "fcm",
                    "fcmToken" to fcmToken,
                    "platform" to "android",
                    "permissionState" to normalizedPerm,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "id" to tokenId,
                    "uid" to uid,
                    "tokenType" to "fcm",
                    "fcmToken" to fcmToken,
                    "platform" to "android",
                    "permissionState" to normalizedPerm,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(createPayload).await()
            }

            prefs.setCachedFcmToken(fcmToken)
            prefs.setLastSyncedUid(uid)
            Result.success(tokenId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unregisterDeviceToken(): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val tokenId = prefs.getOrCreateDeviceTokenId()
        val docPath = "users/$uid/pushTokens/$tokenId"
        return try {
            db.collection("users")
                .document(uid)
                .collection("pushTokens")
                .document(tokenId)
                .delete()
                .await()
            prefs.setLastSyncedUid(null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun checkUnreadSince(sinceMs: Long): Result<UnreadCatchUpSummary> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.success(UnreadCatchUpSummary(0, 0, sinceMs, null))

        var currentPath = "conversations"
        return try {
            var totalUnread = 0
            var chatsWithUnread = 0
            var latestAtMs = sinceMs
            var singleTargetUrl: String? = null

            val convSnapshots = db.collection("conversations")
                .whereArrayContains("participants", uid)
                .get()
                .await()

            for (convDoc in convSnapshots.documents) {
                val updatedAtMs = convDoc.getTimestamp(
                    "updatedAt",
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.toDate()?.time ?: 0L
                if (updatedAtMs <= sinceMs) continue

                val msgPath = "conversations/${convDoc.id}/messages"
                currentPath = msgPath
                val incomingMsgs = db.collection("conversations")
                    .document(convDoc.id)
                    .collection("messages")
                    .whereEqualTo("recipientId", uid)
                    .get()
                    .await()

                var convUnread = 0
                var peerUidForConv = ""
                for (msgDoc in incomingMsgs.documents) {
                    val createdAtMs = msgDoc.getTimestamp(
                        "createdAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )?.toDate()?.time ?: 0L
                    if (createdAtMs > sinceMs) {
                        convUnread += 1
                        if (createdAtMs > latestAtMs) latestAtMs = createdAtMs
                        if (peerUidForConv.isBlank()) {
                            peerUidForConv = msgDoc.getString("senderId").orEmpty()
                        }
                    }
                }
                if (convUnread > 0) {
                    totalUnread += convUnread
                    chatsWithUnread += 1
                    val targetUid = peerUidForConv.ifBlank {
                        val pA = convDoc.getString("participantA").orEmpty()
                        val pB = convDoc.getString("participantB").orEmpty()
                        if (pA == uid) pB else pA
                    }
                    singleTargetUrl = if (chatsWithUnread == 1 && targetUid.isNotBlank()) {
                        "$webOrigin/?chatId=${Uri.encode(targetUid)}"
                    } else {
                        null
                    }
                }
            }

            currentPath = "groups"
            val groupSnapshots = db.collection("groups")
                .whereArrayContains("memberIds", uid)
                .get()
                .await()

            val sinceTimestamp = Timestamp(Date(sinceMs))
            for (groupDoc in groupSnapshots.documents) {
                val updatedAtMs = groupDoc.getTimestamp(
                    "updatedAt",
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.toDate()?.time ?: 0L
                if (updatedAtMs <= sinceMs) continue

                val msgPath = "groups/${groupDoc.id}/messages"
                currentPath = msgPath
                val recentGroupMsgs = db.collection("groups")
                    .document(groupDoc.id)
                    .collection("messages")
                    .whereGreaterThan("createdAt", sinceTimestamp)
                    .get()
                    .await()

                var groupUnread = 0
                for (msgDoc in recentGroupMsgs.documents) {
                    val senderId = msgDoc.getString("senderId").orEmpty()
                    if (senderId == uid) continue
                    val createdAtMs = msgDoc.getTimestamp(
                        "createdAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )?.toDate()?.time ?: 0L
                    if (createdAtMs > sinceMs) {
                        groupUnread += 1
                        if (createdAtMs > latestAtMs) latestAtMs = createdAtMs
                    }
                }
                if (groupUnread > 0) {
                    totalUnread += groupUnread
                    chatsWithUnread += 1
                    singleTargetUrl = if (chatsWithUnread == 1) {
                        "$webOrigin/?group=${Uri.encode(groupDoc.id)}"
                    } else {
                        null
                    }
                }
            }

            Result.success(
                UnreadCatchUpSummary(
                    unreadCount = totalUnread,
                    chatCount = chatsWithUnread,
                    latestMessageAtMs = latestAtMs,
                    singleTargetUrl = singleTargetUrl,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }

    private companion object {
        val ALLOWED_PERMISSION_STATES = setOf("granted", "default", "denied", "unsupported")
    }
}
