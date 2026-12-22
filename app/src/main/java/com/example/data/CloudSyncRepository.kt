package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.ui.theme.ThemeMode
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
data class FsUserProfilePrefs(
    @DocumentId val id: String = "",
    val userId: String = "",
    val language: String = "KY",
    val themeMode: String = "SYSTEM",
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val readerFontSizeSp: Double = 16.0,
    val readerTheme: String = "LIGHT",
    val readerUseSerif: Boolean = true,
    val readerLineSpacing: String = "COMFORT",
    val lastReadChapterId: String = "intro",
    val disclaimerAccepted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsCompletedDay(
    @DocumentId val id: String = "",
    val userId: String = "",
    val weekNumber: Long = 1L,
    val dayIndex: Long = 0L,
    @ServerTimestamp val completedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsMeasurement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val lengthCm: Double = 0.0,
    val girthCm: Double = 0.0,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    @ServerTimestamp val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsReadingProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val lastBlockIndex: Long = 0L,
    val totalBlocks: Long = 1L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSharedBook(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val pdfUrl: String = "",
    val description: String = "",
    val publicBook: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class CloudSyncRepository(private val db: FirebaseFirestore) {
    companion object {
        const val ADMIN_EMAIL = "abdullaisaevv123@gmail.com"
    }
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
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

    fun observePrefs(uid: String): Flow<UserPrefs?> = flow {
        val path = "users/$uid/profile/settings"
        emitAll(
            db.collection("users").document(uid)
                .collection("profile").document("settings")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(FsUserProfilePrefs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let { dto ->
                        UserPrefs(
                            language = enumValues<AppLanguage>().firstOrNull { it.name == dto.language } ?: AppLanguage.KY,
                            themeMode = enumValues<ThemeMode>().firstOrNull { it.name == dto.themeMode } ?: ThemeMode.SYSTEM,
                            soundEnabled = dto.soundEnabled,
                            vibrationEnabled = dto.vibrationEnabled,
                            readerFontSizeSp = dto.readerFontSizeSp.toFloat().coerceIn(13f, 24f),
                            readerTheme = enumValues<ReaderThemeMode>().firstOrNull { it.name == dto.readerTheme } ?: ReaderThemeMode.LIGHT,
                            readerUseSerif = dto.readerUseSerif,
                            readerLineSpacing = enumValues<ReaderLineSpacing>().firstOrNull { it.name == dto.readerLineSpacing } ?: ReaderLineSpacing.COMFORT,
                            lastReadChapterId = dto.lastReadChapterId.ifBlank { "intro" },
                            disclaimerAccepted = dto.disclaimerAccepted
                        )
                    }
                }
                .catch { handleStreamError(it, OperationType.GET, path, uid) }
        )
    }

    fun observeCompletedDays(uid: String): Flow<List<FsCompletedDay>> = flow {
        val path = "users/$uid/completedDays"
        emitAll(
            db.collection("users").document(uid).collection("completedDays")
                .snapshots()
                .map { snap -> snap.toObjects(FsCompletedDay::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeMeasurements(uid: String): Flow<List<FsMeasurement>> = flow {
        val path = "users/$uid/measurements"
        emitAll(
            db.collection("users").document(uid).collection("measurements")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsMeasurement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeBookmarks(uid: String): Flow<List<FsBookmark>> = flow {
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snap -> snap.toObjects(FsBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeReadingProgress(uid: String): Flow<List<FsReadingProgress>> = flow {
        val path = "users/$uid/readingProgress"
        emitAll(
            db.collection("users").document(uid).collection("readingProgress")
                .snapshots()
                .map { snap -> snap.toObjects(FsReadingProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    suspend fun saveFullPrefsIfMissing(prefs: UserPrefs): Result<Unit> {
        var docPath = "users/unknown/profile/settings"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("profile").document("settings")
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "language" to prefs.language.name,
                    "themeMode" to prefs.themeMode.name,
                    "soundEnabled" to prefs.soundEnabled,
                    "vibrationEnabled" to prefs.vibrationEnabled,
                    "readerFontSizeSp" to prefs.readerFontSizeSp.coerceIn(13f, 24f).toDouble(),
                    "readerTheme" to prefs.readerTheme.name,
                    "readerUseSerif" to prefs.readerUseSerif,
                    "readerLineSpacing" to prefs.readerLineSpacing.name,
                    "lastReadChapterId" to prefs.lastReadChapterId.ifBlank { "intro" }.take(64),
                    "disclaimerAccepted" to prefs.disclaimerAccepted,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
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

    suspend fun updatePrefsField(fields: Map<String, Any>, fallbackPrefs: UserPrefs): Result<Unit> {
        var docPath = "users/unknown/profile/settings"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("profile").document("settings")
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                saveFullPrefsIfMissing(fallbackPrefs)
            }
            val safeUpdates = HashMap(fields)
            safeUpdates["updatedAt"] = FieldValue.serverTimestamp()
            ref.update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setCompletedDay(dayKey: String, weekNumber: Int, dayIndex: Int, completed: Boolean): Result<Unit> {
        var docPath = "users/unknown/completedDays/$dayKey"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("completedDays").document(dayKey)
            docPath = ref.path
            if (completed) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "weekNumber" to weekNumber.coerceIn(1, 5),
                        "dayIndex" to dayIndex.coerceIn(0, 6),
                        "completedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (completed) OperationType.WRITE else OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMeasurement(lengthCm: Float, girthCm: Float, note: String): Result<Unit> {
        var docPath = "users/unknown/measurements"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("measurements").document()
            docPath = ref.path
            val cleanNote = note.trim().take(300)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "lengthCm" to lengthCm.toDouble().coerceIn(0.1, 100.0),
                "girthCm" to girthCm.toDouble().coerceIn(0.1, 100.0),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (cleanNote.isNotEmpty()) {
                payload["note"] = cleanNote
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMeasurement(docId: String): Result<Unit> {
        var docPath = "users/unknown/measurements/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("measurements").document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setBookmark(chapterId: String, bookmarked: Boolean): Result<Unit> {
        var docPath = "users/unknown/bookmarks/$chapterId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(chapterId)
            docPath = ref.path
            if (bookmarked) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (bookmarked) OperationType.WRITE else OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveReadingProgress(chapterId: String, lastBlockIndex: Int, totalBlocks: Int): Result<Unit> {
        var docPath = "users/unknown/readingProgress/$chapterId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("readingProgress").document(chapterId)
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "lastBlockIndex" to lastBlockIndex.coerceIn(0, 10000),
                    "totalBlocks" to totalBlocks.coerceIn(1, 10000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllUserData(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            listOf("completedDays", "measurements", "bookmarks", "readingProgress").forEach { col ->
                path = "users/$uid/$col"
                val snap = userRef.collection(col).get().await()
                if (!snap.isEmpty) {
                    val batch = db.batch()
                    snap.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSharedBooks(uid: String): Flow<List<FsSharedBook>> = flow {
        val path = "sharedBooks"
        emitAll(
            db.collection("sharedBooks")
                .whereEqualTo("publicBook", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsSharedBook::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    suspend fun addSharedBook(title: String, pdfUrl: String, description: String): Result<Unit> {
        var docPath = "sharedBooks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanUrl = pdfUrl.trim().take(1000)
            val cleanDesc = description.trim().take(300)
            require(cleanTitle.isNotEmpty()) { "Title is required." }
            require(cleanUrl.startsWith("https://") && cleanUrl.length >= 8) { "Valid https:// PDF link required." }
            val ref = db.collection("sharedBooks").document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "ownerId" to uid,
                "title" to cleanTitle,
                "pdfUrl" to cleanUrl,
                "publicBook" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanDesc.isNotEmpty()) {
                payload["description"] = cleanDesc
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedBook(bookId: String): Result<Unit> {
        var docPath = "sharedBooks/$bookId"
        return try {
            requireUserId()
            require(bookId.isNotBlank())
            val ref = db.collection("sharedBooks").document(bookId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
