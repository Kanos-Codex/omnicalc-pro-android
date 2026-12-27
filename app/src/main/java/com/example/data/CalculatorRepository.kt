package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CalculatorRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String = requireUserId()): Flow<UserProfile?> {
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                if (error is Exception) handleFirestoreError(error, OperationType.GET, path)
                throw error
            }
    }

    suspend fun ensureOrSaveUserProfile(profile: UserProfile): Result<UserProfile> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        return try {
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName.take(100).ifBlank { "Math Explorer" },
                    "totalCalculations" to profile.totalCalculations.coerceAtLeast(0L),
                    "scientificCount" to profile.scientificCount.coerceAtLeast(0L),
                    "conversionCount" to profile.conversionCount.coerceAtLeast(0L),
                    "voiceCommandCount" to profile.voiceCommandCount.coerceAtLeast(0L),
                    "streakDays" to profile.streakDays.coerceAtLeast(1L),
                    "isProSubscriber" to profile.isProSubscriber,
                    "subscriptionTier" to profile.subscriptionTier,
                    "languageCode" to profile.languageCode,
                    "darkMode" to profile.darkMode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(profile.copy(id = uid, userId = uid))
            } else {
                val existing = snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                Result.success(existing ?: profile.copy(id = uid, userId = uid))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        totalCalculations: Long,
        scientificCount: Long,
        conversionCount: Long,
        voiceCommandCount: Long,
        streakDays: Long,
        isProSubscriber: Boolean,
        subscriptionTier: String,
        languageCode: String,
        darkMode: Boolean
    ): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        return try {
            val updates = mapOf(
                "displayName" to displayName.take(100).ifBlank { "Math Explorer" },
                "totalCalculations" to totalCalculations.coerceAtLeast(0L),
                "scientificCount" to scientificCount.coerceAtLeast(0L),
                "conversionCount" to conversionCount.coerceAtLeast(0L),
                "voiceCommandCount" to voiceCommandCount.coerceAtLeast(0L),
                "streakDays" to streakDays.coerceAtLeast(1L),
                "isProSubscriber" to isProSubscriber,
                "subscriptionTier" to subscriptionTier,
                "languageCode" to languageCode,
                "darkMode" to darkMode,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeCalculations(userId: String = ""): Flow<List<CalculationRecord>> = flow {
        val uid = userId.ifBlank { requireUserId() }
        val path = "users/$uid/calculations"
        emitAll(
            db.collection("users").document(uid).collection("calculations")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CalculationRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addCalculation(
        expression: String,
        result: String,
        category: String = "standard",
        isFavorite: Boolean = false
    ): Result<String> {
        val uid = requireUserId()
        val calcId = "calc_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val docRef = db.collection("users").document(uid).collection("calculations").document(calcId)
        return try {
            val safeCategory = if (category in listOf("standard", "scientific", "conversion", "voice")) {
                category
            } else {
                "standard"
            }
            val payload = mapOf(
                "userId" to uid,
                "expression" to expression.take(500).ifBlank { "0" },
                "result" to result.take(200).ifBlank { "0" },
                "category" to safeCategory,
                "isFavorite" to isFavorite,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(calcId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun getUserCalculations(): Result<List<CalculationRecord>> {
        val uid = requireUserId()
        val path = "users/$uid/calculations"
        return try {
            val snapshot = db.collection("users").document(uid).collection("calculations")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            val records = snapshot.toObjects(
                CalculationRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(records)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun getCalculationForOwner(ownerUid: String, calcId: String): Result<CalculationRecord?> {
        val docRef = db.collection("users").document(ownerUid).collection("calculations").document(calcId)
        return try {
            val snapshot = docRef.get().await()
            Result.success(
                snapshot.toObject(
                    CalculationRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(calcId: String, isFavorite: Boolean): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("calculations").document(calcId)
        return try {
            docRef.update(
                mapOf(
                    "isFavorite" to isFavorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCalculation(calcId: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("calculations").document(calcId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }
}
