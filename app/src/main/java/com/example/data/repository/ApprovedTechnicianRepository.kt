package com.example.data.repository

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.model.ParvezServiceCatalog
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class ApprovedTechnicianCloudDoc(
  @DocumentId val contactId: String = "",
  val contactKey: String = "",
  val displayName: String = "",
  val rawContact: String = "",
  val phoneNumber: String = "",
  val photoUrl: String = "",
  val grantedBy: String = "",
  val active: Boolean = true,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TechnicianDirectoryCloudDoc(
  @DocumentId val contactId: String = "",
  val contactKey: String = "",
  val displayName: String = "",
  val phoneNumber: String = "",
  val rawContact: String = "",
  val photoUrl: String = "",
  val active: Boolean = true,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

class ApprovedTechnicianRepository(
  private val db: FirebaseFirestore? = null,
  private val preferencesRepository: AppPreferencesRepository,
) {
  constructor(context: Context) : this(
    db = FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    ),
    preferencesRepository = AppPreferencesRepository(context.applicationContext),
  )

  private fun collection() = db?.collection(COLLECTION_APPROVED_TECHNICIANS)

  private fun directoryCollection() = db?.collection(COLLECTION_TECHNICIAN_DIRECTORY)

  fun observeApprovedTechnicians(isPrimaryOwner: Boolean): Flow<List<ApprovedTechnician>> {
    val localFlow = preferencesRepository.approvedTechniciansFlow
    val firebaseUser = Firebase.auth.currentUser
    val colRef = collection()
    if (!isPrimaryOwner || colRef == null || firebaseUser == null || !ParvezServiceCatalog.isPrimaryProviderEmail(firebaseUser.email)) {
      return localFlow
    }

    val cloudFlow = colRef
      .snapshots()
      .mapToDomain()
      .onEach { cloudEntries ->
        if (cloudEntries != null) {
          preferencesRepository.syncApprovedTechniciansFromCloud(cloudEntries)
        }
      }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          emit(null)
          return@catch
        }
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null) {
          handleFirestoreError(ex, OperationType.LIST, COLLECTION_APPROVED_TECHNICIANS)
        }
        emit(null)
      }

    return combine(localFlow, cloudFlow) { local, cloud ->
      val base = cloud ?: local
      base.filter { it.active }.sortedByDescending { it.updatedAtMillis }
    }
  }

  fun observeCustomerVisibleTechnicians(): Flow<List<ApprovedTechnician>> {
    val localFlow = preferencesRepository.approvedTechniciansFlow
    val firebaseUser = Firebase.auth.currentUser
    val dirRef = directoryCollection()
    if (dirRef == null || firebaseUser == null) {
      return localFlow
    }

    val cloudDirectoryFlow = dirRef
      .snapshots()
      .mapDirectoryToDomain()
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          emit(null)
          return@catch
        }
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null) {
          handleFirestoreError(ex, OperationType.LIST, COLLECTION_TECHNICIAN_DIRECTORY)
        }
        emit(null)
      }

    return combine(localFlow, cloudDirectoryFlow) { local, cloud ->
      val cloudList = cloud.orEmpty()
      val seen = HashSet<String>(cloudList.size + local.size)
      buildList {
        cloudList.filter { it.active && !ParvezServiceCatalog.isPrimaryProviderContact(it.contactKey) }.forEach {
          if (seen.add(it.contactKey)) add(it)
        }
        local.filter { it.active && !ParvezServiceCatalog.isPrimaryProviderContact(it.contactKey) }.forEach {
          if (seen.add(it.contactKey)) add(it)
        }
      }.sortedByDescending { it.updatedAtMillis }
    }
  }

  private fun Flow<com.google.firebase.firestore.QuerySnapshot>.mapToDomain(): Flow<List<ApprovedTechnician>?> =
    kotlinx.coroutines.flow.flow {
      collect { snapshot ->
        val items = snapshot.documents.mapNotNull { doc ->
          val parsed = doc.toObject(ApprovedTechnicianCloudDoc::class.java) ?: return@mapNotNull null
          val key = ParvezServiceCatalog.normalizePhoneKey(parsed.contactKey.ifBlank { doc.id })
          if (key.isBlank() || !parsed.active) return@mapNotNull null
          ApprovedTechnician(
            contactKey = key,
            displayName = parsed.displayName.ifBlank { parsed.rawContact.ifBlank { key } },
            rawContact = parsed.rawContact.ifBlank { key },
            phoneNumber = parsed.phoneNumber,
            photoUrl = parsed.photoUrl,
            grantedBy = parsed.grantedBy.ifBlank { ParvezServiceCatalog.PROVIDER_EMAIL },
            active = parsed.active,
            updatedAtMillis = parsed.updatedAt?.let { it.seconds * 1000L + it.nanoseconds / 1_000_000L } ?: System.currentTimeMillis(),
          )
        }
        emit(items)
      }
    }

  private fun Flow<com.google.firebase.firestore.QuerySnapshot>.mapDirectoryToDomain(): Flow<List<ApprovedTechnician>?> =
    kotlinx.coroutines.flow.flow {
      collect { snapshot ->
        val items = snapshot.documents.mapNotNull { doc ->
          val parsed = doc.toObject(TechnicianDirectoryCloudDoc::class.java) ?: return@mapNotNull null
          val key = ParvezServiceCatalog.normalizePhoneKey(parsed.contactKey.ifBlank { doc.id })
          if (key.isBlank() || !parsed.active) return@mapNotNull null
          ApprovedTechnician(
            contactKey = key,
            displayName = parsed.displayName.ifBlank { parsed.rawContact.ifBlank { key } },
            rawContact = parsed.rawContact.ifBlank { key },
            phoneNumber = parsed.phoneNumber,
            photoUrl = parsed.photoUrl,
            grantedBy = ParvezServiceCatalog.PROVIDER_EMAIL,
            active = parsed.active,
            updatedAtMillis = parsed.updatedAt?.let { it.seconds * 1000L + it.nanoseconds / 1_000_000L } ?: System.currentTimeMillis(),
          )
        }
        emit(items)
      }
    }

  suspend fun grantTechnicianAccess(
    displayName: String,
    rawContact: String,
    phoneNumber: String = "",
    photoUrl: String = "",
    grantedBy: String = ParvezServiceCatalog.PROVIDER_EMAIL,
  ): Result<ApprovedTechnician> {
    val entry = preferencesRepository.grantTechnicianAccess(
      displayName = displayName,
      rawContact = rawContact,
      phoneNumber = phoneNumber,
      photoUrl = photoUrl,
      grantedBy = grantedBy,
    )
    val firebaseUser = Firebase.auth.currentUser
    val colRef = collection()
    val dirRef = directoryCollection()
    if (colRef != null && firebaseUser != null && ParvezServiceCatalog.isPrimaryProviderEmail(firebaseUser.email)) {
      val docRef = colRef.document(entry.contactKey)
      val resolvedPhone = entry.resolvedPhoneNumber()
      val payload = buildMap<String, Any> {
        put("contactKey", entry.contactKey)
        put("displayName", entry.displayName)
        put("rawContact", entry.rawContact)
        put("phoneNumber", resolvedPhone)
        if (entry.photoUrl.isNotBlank()) put("photoUrl", entry.photoUrl)
        put("grantedBy", firebaseUser.email ?: ParvezServiceCatalog.PROVIDER_EMAIL)
        put("active", true)
        put("updatedAt", FieldValue.serverTimestamp())
      }
      try {
        docRef.set(payload).await()
        if (dirRef != null) {
          val dirDocRef = dirRef.document(entry.contactKey)
          val dirPayload = buildMap<String, Any> {
            put("contactKey", entry.contactKey)
            put("displayName", entry.displayName)
            put("phoneNumber", resolvedPhone)
            put("rawContact", entry.rawContact)
            if (entry.photoUrl.isNotBlank()) put("photoUrl", entry.photoUrl)
            put("active", true)
            put("updatedAt", FieldValue.serverTimestamp())
          }
          dirDocRef.set(dirPayload).await()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, docRef.path)
        return Result.failure(e)
      }
    }
    return Result.success(entry)
  }

  suspend fun updateTechnicianPhoto(
    rawContact: String,
    photoUrl: String,
    fallbackName: String = "",
  ): Result<ApprovedTechnician?> {
    val updated = preferencesRepository.updateTechnicianPhoto(
      rawContact = rawContact,
      photoUrl = photoUrl,
      fallbackName = fallbackName,
    )
    return Result.success(updated)
  }

  suspend fun revokeTechnicianAccess(rawContactOrKey: String): Result<Unit> {
    val key = ParvezServiceCatalog.normalizePhoneKey(rawContactOrKey)
    if (key.isBlank() || ParvezServiceCatalog.isPrimaryProviderContact(key)) {
      return Result.success(Unit)
    }
    preferencesRepository.revokeTechnicianAccess(key)
    val firebaseUser = Firebase.auth.currentUser
    val colRef = collection()
    val dirRef = directoryCollection()
    if (colRef != null && firebaseUser != null && ParvezServiceCatalog.isPrimaryProviderEmail(firebaseUser.email)) {
      val docRef = colRef.document(key)
      try {
        docRef.delete().await()
        dirRef?.document(key)?.delete()?.await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, docRef.path)
        return Result.failure(e)
      }
    }
    return Result.success(Unit)
  }

  suspend fun isGoogleEmailAuthorizedInCloudOrLocal(
    rawEmail: String?,
    fallbackPhotoUrl: String = "",
  ): Boolean {
    val normalized = ParvezServiceCatalog.normalizePhoneKey(rawEmail.orEmpty())
    if (normalized.isBlank()) return false
    if (ParvezServiceCatalog.isPrimaryProviderEmail(normalized)) return true
    if (preferencesRepository.isTechnicianAuthorized(normalized)) {
      val existing = preferencesRepository.findApprovedTechnician(normalized)
      if (existing != null && existing.photoUrl.isBlank() && fallbackPhotoUrl.isNotBlank()) {
        preferencesRepository.updateTechnicianPhoto(normalized, fallbackPhotoUrl, existing.displayName)
      }
      return true
    }

    val colRef = collection() ?: return false
    val currentUser = Firebase.auth.currentUser ?: return false
    if (!ParvezServiceCatalog.normalizePhoneKey(currentUser.email.orEmpty()).equals(normalized, ignoreCase = true)) {
      return false
    }
    return try {
      val snapshot = colRef.document(normalized).get().await()
      val active = snapshot.exists() && (snapshot.getBoolean("active") == true)
      if (active) {
        val displayName = snapshot.getString("displayName").orEmpty().ifBlank { normalized }
        val phone = snapshot.getString("phoneNumber").orEmpty()
        val photo = snapshot.getString("photoUrl").orEmpty().ifBlank { fallbackPhotoUrl }
        val grantedBy = snapshot.getString("grantedBy").orEmpty().ifBlank { ParvezServiceCatalog.PROVIDER_EMAIL }
        preferencesRepository.grantTechnicianAccess(
          displayName = displayName,
          rawContact = normalized,
          phoneNumber = phone,
          photoUrl = photo,
          grantedBy = grantedBy,
        )
      }
      active
    } catch (_: Exception) {
      false
    }
  }

  companion object {
    const val COLLECTION_APPROVED_TECHNICIANS = "approved_technicians"
    const val COLLECTION_TECHNICIAN_DIRECTORY = "technician_directory"
  }
}
