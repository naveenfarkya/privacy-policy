package com.example.data.remote

import com.example.data.model.LibraryExpense
import com.example.data.model.LibraryExpenseCategory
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

class OwnerExpenseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {

    fun observeOwnerExpenses(ownerId: String): Flow<List<LibraryExpense>> = flow {
        if (ownerId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$ownerId/libraryExpenses"
        emitAll(
            db.collection("users").document(ownerId)
                .collection("libraryExpenses")
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(LibraryExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == ownerId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveExpense(
        ownerId: String,
        libraryId: String,
        existingExpenseId: String?,
        expenseMonth: String,
        category: LibraryExpenseCategory,
        title: String,
        amount: Long,
        note: String,
        recurring: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Please sign in first."))
        if (uid != ownerId) {
            return Result.failure(IllegalStateException("You can only edit your own library expenses."))
        }
        if (amount <= 0L || amount > 10_000_000L) {
            return Result.failure(IllegalArgumentException("Please enter a valid expense amount (₹1 - ₹1,00,00,000)."))
        }
        if (!Regex("^[0-9]{4}-[0-9]{2}$").matches(expenseMonth)) {
            return Result.failure(IllegalArgumentException("Invalid expense month format."))
        }

        val cleanTitle = title.trim().take(100)
        val cleanNote = note.trim().take(300)
        val col = db.collection("users").document(ownerId).collection("libraryExpenses")
        val docRef = if (existingExpenseId.isNullOrBlank()) col.document() else col.document(existingExpenseId)
        val path = "users/$ownerId/libraryExpenses/${docRef.id}"

        return try {
            if (existingExpenseId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "ownerId" to ownerId,
                        "libraryId" to libraryId.trim().take(128),
                        "expenseMonth" to expenseMonth,
                        "category" to category.name,
                        "title" to cleanTitle,
                        "amount" to amount,
                        "note" to cleanNote,
                        "recurring" to recurring,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "libraryId" to libraryId.trim().take(128),
                        "expenseMonth" to expenseMonth,
                        "category" to category.name,
                        "title" to cleanTitle,
                        "amount" to amount,
                        "note" to cleanNote,
                        "recurring" to recurring,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(ownerId: String, expenseId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Please sign in first."))
        if (uid != ownerId) {
            return Result.failure(IllegalStateException("You can only delete your own expenses."))
        }
        val path = "users/$ownerId/libraryExpenses/$expenseId"
        return try {
            db.collection("users").document(ownerId)
                .collection("libraryExpenses").document(expenseId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Copies recurring fixed expenses (Rent, Safai, Pani, Wi-Fi, etc.) from a source month
     * into [targetMonth], skipping any entry whose category+title already exists in [targetMonth].
     */
    suspend fun copyRecurringExpensesToMonth(
        ownerId: String,
        libraryId: String,
        sourceExpenses: List<LibraryExpense>,
        existingTargetExpenses: List<LibraryExpense>,
        targetMonth: String
    ): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Please sign in first."))
        if (uid != ownerId) {
            return Result.failure(IllegalStateException("Not authorized."))
        }
        if (!Regex("^[0-9]{4}-[0-9]{2}$").matches(targetMonth)) {
            return Result.failure(IllegalArgumentException("Invalid target month."))
        }

        val existingKeys = existingTargetExpenses.map {
            "${it.category}|${it.title.trim().lowercase()}"
        }.toSet()

        val toCopy = sourceExpenses.filter { exp ->
            exp.recurring &&
                exp.amount > 0L &&
                "${exp.category}|${exp.title.trim().lowercase()}" !in existingKeys
        }
        if (toCopy.isEmpty()) {
            return Result.success(0)
        }

        val col = db.collection("users").document(ownerId).collection("libraryExpenses")
        return try {
            val batch = db.batch()
            toCopy.forEach { src ->
                val ref = col.document()
                batch.set(
                    ref,
                    mapOf(
                        "ownerId" to ownerId,
                        "libraryId" to libraryId.ifBlank { src.libraryId }.take(128),
                        "expenseMonth" to targetMonth,
                        "category" to src.parsedCategory.name,
                        "title" to src.title.trim().take(100),
                        "amount" to src.amount.coerceIn(1L, 10_000_000L),
                        "note" to src.note.trim().take(300),
                        "recurring" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(toCopy.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$ownerId/libraryExpenses")
            Result.failure(e)
        }
    }
}
