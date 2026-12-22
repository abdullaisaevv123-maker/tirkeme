package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class FsTraining(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val description: String = "",
    val priceSom: Double = 0.0,
    val lessonCount: Long = 1L,
    val durationText: String = "",
    val paymentInfo: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsTrainingContent(
    @DocumentId val id: String = "",
    val trainingId: String = "",
    val ownerId: String = "",
    val lessonText: String = "",
    val contentUrl: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsEnrollment(
    @DocumentId val id: String = "",
    val trainingId: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val grantedBy: String = "",
    @ServerTimestamp val grantedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsTrainingOrder(
    @DocumentId val id: String = "",
    val trainingId: String = "",
    val trainingTitle: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val priceSom: Double = 0.0,
    val paymentNote: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class TrainingCloudRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing trainings." }
        return uid
    }

    private fun handleStreamError(error: Throwable, operation: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    fun observePublishedTrainings(uid: String): Flow<List<FsTraining>> = flow {
        val path = "trainings"
        emitAll(
            db.collection("trainings")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsTraining::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeUserEnrollments(uid: String): Flow<Set<String>> = flow {
        val path = "enrollments"
        emitAll(
            db.collection("enrollments")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsEnrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.trainingId }
                        .filter { it.isNotBlank() }
                        .toSet()
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeUserOrders(uid: String): Flow<List<FsTrainingOrder>> = flow {
        val path = "trainingOrders"
        emitAll(
            db.collection("trainingOrders")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsTrainingOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeAllOrdersForAdmin(uid: String): Flow<List<FsTrainingOrder>> = flow {
        val path = "trainingOrders"
        emitAll(
            db.collection("trainingOrders")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsTrainingOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<FsTrainingOrder> {
                                when (it.status) {
                                    "PENDING" -> 0
                                    "APPROVED" -> 1
                                    else -> 2
                                }
                            }.thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                        )
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    suspend fun getTrainingContent(trainingId: String): Result<FsTrainingContent?> {
        val docPath = "trainingContents/$trainingId"
        return try {
            requireUserId()
            val snap = db.collection("trainingContents").document(trainingId).get().await()
            val dto = if (snap.exists()) {
                snap.toObject(FsTrainingContent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(dto)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun createTraining(
        title: String,
        subtitle: String,
        description: String,
        priceSom: Double,
        lessonCount: Int,
        durationText: String,
        paymentInfo: String,
        lessonText: String,
        contentUrl: String
    ): Result<Unit> {
        var docPath = "trainings"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanSub = subtitle.trim().take(200)
            val cleanDesc = description.trim().take(1000)
            val cleanDuration = durationText.trim().take(60)
            val cleanPayment = paymentInfo.trim().take(400)
            val cleanLesson = lessonText.trim().take(20000)
            val cleanUrl = contentUrl.trim().take(1000)

            require(cleanTitle.isNotEmpty() && cleanDesc.isNotEmpty() && cleanLesson.isNotEmpty())
            require(priceSom > 0.0 && priceSom <= 1_000_000.0)
            require(lessonCount in 1..500)
            if (cleanUrl.isNotEmpty()) {
                require(cleanUrl.startsWith("https://") && cleanUrl.length >= 8)
            }

            val trRef = db.collection("trainings").document()
            val contentRef = db.collection("trainingContents").document(trRef.id)
            docPath = trRef.path

            val trPayload = mutableMapOf<String, Any>(
                "ownerId" to uid,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "priceSom" to priceSom,
                "lessonCount" to lessonCount.toLong(),
                "published" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanSub.isNotEmpty()) trPayload["subtitle"] = cleanSub
            if (cleanDuration.isNotEmpty()) trPayload["durationText"] = cleanDuration
            if (cleanPayment.isNotEmpty()) trPayload["paymentInfo"] = cleanPayment

            val contentPayload = mutableMapOf<String, Any>(
                "trainingId" to trRef.id,
                "ownerId" to uid,
                "lessonText" to cleanLesson,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanUrl.isNotEmpty()) contentPayload["contentUrl"] = cleanUrl

            val batch = db.batch()
            batch.set(trRef, trPayload)
            batch.set(contentRef, contentPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTraining(trainingId: String): Result<Unit> {
        val docPath = "trainings/$trainingId"
        return try {
            requireUserId()
            require(trainingId.isNotBlank())
            val batch = db.batch()
            batch.delete(db.collection("trainings").document(trainingId))
            batch.delete(db.collection("trainingContents").document(trainingId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitTrainingOrder(
        training: FsTraining,
        userEmail: String,
        userName: String,
        paymentNote: String
    ): Result<Unit> {
        var docPath = "trainingOrders"
        return try {
            val uid = requireUserId()
            val orderId = "${training.id}_$uid"
            val ref = db.collection("trainingOrders").document(orderId)
            docPath = ref.path
            val existing = ref.get().await()
            val cleanNote = paymentNote.trim().take(300)

            if (existing.exists() && existing.getString("status") == "REJECTED") {
                val updates = mutableMapOf<String, Any>(
                    "status" to "PENDING",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNote.isNotEmpty()) updates["paymentNote"] = cleanNote
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "trainingId" to training.id,
                    "trainingTitle" to training.title.take(120),
                    "userId" to uid,
                    "userEmail" to userEmail.ifBlank { auth.currentUser?.email.orEmpty() }.take(160),
                    "priceSom" to training.priceSom,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val cleanName = userName.trim().take(120)
                if (cleanName.isNotEmpty()) payload["userName"] = cleanName
                if (cleanNote.isNotEmpty()) payload["paymentNote"] = cleanNote
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun approveTrainingOrder(order: FsTrainingOrder): Result<Unit> {
        val docPath = "trainingOrders/${order.id}"
        return try {
            val adminUid = requireUserId()
            val orderRef = db.collection("trainingOrders").document(order.id)
            val enrollmentId = "${order.trainingId}_${order.userId}"
            val enrollRef = db.collection("enrollments").document(enrollmentId)

            val enrollPayload = mutableMapOf<String, Any>(
                "trainingId" to order.trainingId,
                "userId" to order.userId,
                "grantedBy" to adminUid,
                "grantedAt" to FieldValue.serverTimestamp()
            )
            if (order.userEmail.isNotBlank()) {
                enrollPayload["userEmail"] = order.userEmail.take(160)
            }

            val batch = db.batch()
            batch.update(
                orderRef,
                mapOf(
                    "status" to "APPROVED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(enrollRef, enrollPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rejectTrainingOrder(order: FsTrainingOrder): Result<Unit> {
        val docPath = "trainingOrders/${order.id}"
        return try {
            requireUserId()
            db.collection("trainingOrders").document(order.id).update(
                mapOf(
                    "status" to "REJECTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
