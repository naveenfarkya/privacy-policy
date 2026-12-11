package com.example.data.remote

import com.example.data.model.ChatThreadStatus
import com.example.data.model.ChatTopicType
import com.example.data.model.Library
import com.example.data.model.LibraryChatMessage
import com.example.data.model.LibraryChatThread
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.domain.TextFormatHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LibraryChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google first.")

    fun observeStudentThreads(studentId: String): Flow<List<LibraryChatThread>> = flow {
        if (studentId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "libraryChats"
        emitAll(
            db.collection(path)
                .whereEqualTo("studentId", studentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LibraryChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, studentId) }
        )
    }

    fun observeOwnerThreads(ownerId: String): Flow<List<LibraryChatThread>> = flow {
        if (ownerId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "libraryChats"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LibraryChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, ownerId) }
        )
    }

    fun observeMessages(threadId: String): Flow<List<LibraryChatMessage>> = flow {
        if (threadId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val uid = requireUserId()
        val path = "libraryChats/$threadId/messages"
        emitAll(
            db.collection("libraryChats").document(threadId).collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LibraryChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun createThreadAndFirstMessage(
        student: UserProfile,
        library: Library,
        topicType: ChatTopicType,
        subject: String,
        firstMessage: String
    ): Result<String> {
        val path = "libraryChats"
        return try {
            val uid = requireUserId()
            val cleanSubject = TextFormatHelper.toProperTitleCase(subject).take(140)
            val cleanMsg = TextFormatHelper.toProperTitleCase(firstMessage).take(1000)
            val cleanStudentName = TextFormatHelper.toProperTitleCase(student.fullName).ifBlank { "Student" }.take(100)
            val cleanOwnerName = TextFormatHelper.toProperTitleCase(library.ownerName).ifBlank { "Library Owner" }.take(100)

            require(cleanSubject.length >= 2) { "Please enter a short subject (at least 2 characters)." }
            require(cleanMsg.isNotBlank()) { "Please write your message or query." }
            require(library.id.isNotBlank() && library.ownerId.isNotBlank()) { "Library details unavailable." }

            val threadRef = db.collection("libraryChats").document()
            val msgRef = threadRef.collection("messages").document()

            val threadPayload = mapOf(
                "libraryId" to library.id,
                "libraryName" to library.libraryName.trim().take(120),
                "ownerId" to library.ownerId,
                "ownerName" to cleanOwnerName,
                "studentId" to uid,
                "studentName" to cleanStudentName,
                "studentMobile" to student.mobileNumber.trim().take(20),
                "topicType" to topicType.name,
                "subject" to cleanSubject,
                "status" to ChatThreadStatus.OPEN.name,
                "lastMessageText" to cleanMsg,
                "lastSenderRole" to UserRole.STUDENT.name,
                "unreadByOwner" to true,
                "unreadByStudent" to false,
                "resolvedByOwnerId" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val msgPayload = mapOf(
                "threadId" to threadRef.id,
                "libraryId" to library.id,
                "ownerId" to library.ownerId,
                "studentId" to uid,
                "senderId" to uid,
                "senderName" to cleanStudentName,
                "senderRole" to UserRole.STUDENT.name,
                "text" to cleanMsg,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(threadRef, threadPayload)
            batch.set(msgRef, msgPayload)

            if (library.ownerId != uid) {
                val notifRef = db.collection("users").document(library.ownerId)
                    .collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "title" to "New Student ${topicType.label} • $cleanStudentName".take(120),
                        "message" to "$cleanSubject: $cleanMsg".take(500),
                        "category" to "CHAT_QUERY",
                        "read" to false,
                        "relatedEntityId" to threadRef.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(threadRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        thread: LibraryChatThread,
        senderName: String,
        senderRole: UserRole,
        rawText: String
    ): Result<Unit> {
        val path = "libraryChats/${thread.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = TextFormatHelper.toProperTitleCase(rawText).take(1000)
            require(cleanText.isNotBlank()) { "Please enter a message." }
            val cleanSender = TextFormatHelper.toProperTitleCase(senderName)
                .ifBlank { if (senderRole == UserRole.OWNER) "Library Owner" else "Student" }
                .take(100)

            val threadRef = db.collection("libraryChats").document(thread.id)
            val msgRef = threadRef.collection("messages").document()

            val msgPayload = mapOf(
                "threadId" to thread.id,
                "libraryId" to thread.libraryId,
                "ownerId" to thread.ownerId,
                "studentId" to thread.studentId,
                "senderId" to uid,
                "senderName" to cleanSender,
                "senderRole" to senderRole.name,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val threadUpdates = mutableMapOf<String, Any>(
                "lastMessageText" to cleanText,
                "lastSenderRole" to senderRole.name,
                "unreadByOwner" to (senderRole == UserRole.STUDENT),
                "unreadByStudent" to (senderRole != UserRole.STUDENT),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // If student replies on a previously resolved chat, reopen so owner sees it
            if (senderRole == UserRole.STUDENT && thread.isResolved) {
                threadUpdates["status"] = ChatThreadStatus.OPEN.name
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(threadRef, threadUpdates)

            val recipientId = if (senderRole == UserRole.STUDENT) thread.ownerId else thread.studentId
            if (recipientId.isNotBlank() && recipientId != uid && !recipientId.startsWith("walkin_")) {
                val notifRef = db.collection("users").document(recipientId)
                    .collection("notifications").document()
                val notifTitle = if (senderRole == UserRole.STUDENT) {
                    "New Message From ${thread.studentName}".take(120)
                } else {
                    "Reply From ${thread.libraryName}".take(120)
                }
                batch.set(
                    notifRef,
                    mapOf(
                        "title" to notifTitle,
                        "message" to cleanText.take(500),
                        "category" to if (senderRole == UserRole.STUDENT) "CHAT_QUERY" else "CHAT_REPLY",
                        "read" to false,
                        "relatedEntityId" to thread.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markThreadRead(thread: LibraryChatThread, isOwner: Boolean) {
        if (thread.id.isBlank()) return
        val needsUpdate = if (isOwner) thread.unreadByOwner else thread.unreadByStudent
        if (!needsUpdate) return
        try {
            requireUserId()
            val field = if (isOwner) "unreadByOwner" else "unreadByStudent"
            db.collection("libraryChats").document(thread.id)
                .update(
                    mapOf(
                        field to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (_: Exception) {
            // Non-fatal read receipt
        }
    }

    suspend fun updateThreadStatus(
        thread: LibraryChatThread,
        newStatus: ChatThreadStatus
    ): Result<Unit> {
        val path = "libraryChats/${thread.id}"
        return try {
            val ownerUid = requireUserId()
            val threadRef = db.collection("libraryChats").document(thread.id)
            val isResolved = newStatus == ChatThreadStatus.RESOLVED

            val updates = mutableMapOf<String, Any?>(
                "status" to newStatus.name,
                "resolvedByOwnerId" to if (isResolved) ownerUid else "",
                "resolvedAt" to if (isResolved) FieldValue.serverTimestamp() else null,
                "unreadByOwner" to false,
                "unreadByStudent" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.update(threadRef, updates)

            if (isResolved && thread.studentId.isNotBlank() && thread.studentId != ownerUid && !thread.studentId.startsWith("walkin_")) {
                val notifRef = db.collection("users").document(thread.studentId)
                    .collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "title" to "Query Marked As Resolved • ${thread.libraryName}".take(120),
                        "message" to "Your ${thread.parsedTopicType.label} \"${thread.subject}\" Has Been Marked As Resolved By ${thread.libraryName}.".take(500),
                        "category" to "CHAT_RESOLVED",
                        "read" to false,
                        "relatedEntityId" to thread.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logAndRethrow(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }
}
