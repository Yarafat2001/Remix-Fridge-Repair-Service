package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserProfileRepository(
  private val db: FirebaseFirestore,
  private val preferencesRepository: AppPreferencesRepository? = null,
  private val localUserId: String? = null,
) {

  constructor(context: Context) : this(
    db = FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    ),
    preferencesRepository = AppPreferencesRepository(context.applicationContext),
  )

  private fun useLocalStore(userId: String): Boolean =
    preferencesRepository != null && localUserId == userId && Firebase.auth.currentUser == null

  private fun userDocRef(userId: String) = db.collection("users").document(userId)

  fun observeUserProfile(userId: String): Flow<UserProfile?> {
    if (useLocalStore(userId)) {
      return preferencesRepository!!.observeLocalProfile(userId)
    }
    val docRef = userDocRef(userId)
    return docRef
      .snapshots()
      .map { snapshot ->
        if (snapshot.exists()) {
          snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && Firebase.auth.currentUser?.uid == userId) {
          handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
        }
        throw error
      }
  }

  suspend fun ensureProfileExists(
    userId: String,
    displayName: String,
    email: String,
    phoneNumber: String = "",
  ): Result<Unit> {
    if (useLocalStore(userId)) {
      return runCatching {
        preferencesRepository!!.ensureLocalProfileExists(userId, displayName, email, phoneNumber)
      }
    }
    val docRef = userDocRef(userId)
    return try {
      val snapshot = docRef.get().await()
      val cleanPhone = phoneNumber.trim().take(30)
      val cleanName = displayName.trim().take(100)
      if (!snapshot.exists()) {
        val safeName = cleanName.ifBlank { "Customer" }
        val payload = mapOf(
          "userId" to userId,
          "displayName" to safeName,
          "email" to email.trim().take(150),
          "phoneNumber" to cleanPhone,
          "defaultAddress" to "",
          "defaultLat" to ParvezServiceCatalog.DEFAULT_CUSTOMER_LAT,
          "defaultLng" to ParvezServiceCatalog.DEFAULT_CUSTOMER_LNG,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        docRef.set(payload).await()
      } else if (cleanPhone.isNotBlank()) {
        val existingPhone = snapshot.getString("phoneNumber").orEmpty()
        val existingName = snapshot.getString("displayName").orEmpty()
        val updates = mutableMapOf<String, Any>()
        if (existingPhone.isBlank()) {
          updates["phoneNumber"] = cleanPhone
        }
        if ((existingName.isBlank() || existingName == "Customer") && cleanName.isNotBlank()) {
          updates["displayName"] = cleanName
        }
        if (updates.isNotEmpty()) {
          updates["updatedAt"] = FieldValue.serverTimestamp()
          docRef.update(updates).await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateContactAndAddress(
    userId: String,
    displayName: String,
    phoneNumber: String,
    defaultAddress: String,
    defaultLat: Double,
    defaultLng: Double,
  ): Result<Unit> {
    if (useLocalStore(userId)) {
      return runCatching {
        preferencesRepository!!.updateLocalProfile(
          userId = userId,
          displayName = displayName,
          phoneNumber = phoneNumber,
          defaultAddress = defaultAddress,
          defaultLat = defaultLat,
          defaultLng = defaultLng,
        )
      }
    }
    val docRef = userDocRef(userId)
    return try {
      val snapshot = docRef.get().await()
      val safeName = displayName.trim().ifBlank { "Customer" }.take(100)
      val cleanPhone = phoneNumber.trim().take(30)
      val cleanAddress = defaultAddress.trim().take(300)
      if (!snapshot.exists()) {
        val email = Firebase.auth.currentUser?.email.orEmpty().trim().take(150)
        val createPayload = mapOf(
          "userId" to userId,
          "displayName" to safeName,
          "email" to email,
          "phoneNumber" to cleanPhone,
          "defaultAddress" to cleanAddress,
          "defaultLat" to defaultLat,
          "defaultLng" to defaultLng,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        docRef.set(createPayload).await()
      } else {
        val payload = mapOf(
          "displayName" to safeName,
          "phoneNumber" to cleanPhone,
          "defaultAddress" to cleanAddress,
          "defaultLat" to defaultLat,
          "defaultLng" to defaultLng,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        docRef.update(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }
}
