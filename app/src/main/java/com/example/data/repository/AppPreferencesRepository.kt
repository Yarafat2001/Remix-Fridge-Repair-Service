package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.TimeSlot
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.i18n.AppLanguage
import com.google.firebase.Timestamp
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

data class RegisteredAccount(
  val contactKey: String,
  val displayName: String,
  val phone: String,
  val saltHex: String,
  val passwordHashHex: String,
  val role: UserRole = UserRole.CUSTOMER,
)

data class ApprovedTechnician(
  val contactKey: String = "",
  val displayName: String = "",
  val rawContact: String = "",
  val phoneNumber: String = "",
  val photoUrl: String = "",
  val grantedBy: String = "",
  val active: Boolean = true,
  val updatedAtMillis: Long = 0L,
) {
  fun resolvedPhoneNumber(): String {
    val explicit = phoneNumber.trim()
    if (explicit.isNotEmpty()) return explicit
    val fallback = rawContact.trim()
    return if (!fallback.contains("@") && fallback.any { it.isDigit() }) fallback else ""
  }
}

sealed class LoginValidationResult {
  data class Success(val account: RegisteredAccount) : LoginValidationResult()
  data object AccountNotFound : LoginValidationResult()
  data object WrongPassword : LoginValidationResult()
}

data class RememberedCredentials(
  val rememberMe: Boolean = false,
  val contact: String = "",
  val password: String = "",
  val role: UserRole = UserRole.CUSTOMER,
)

private val Context.appPreferencesDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "parvez_fridge_prefs")

class AppPreferencesRepository(private val context: Context) {

  private object Keys {
    val LANGUAGE = stringPreferencesKey("app_language")
    val CUSTOM_AREAS = stringPreferencesKey("custom_service_areas")
    val REMEMBER_ME = booleanPreferencesKey("remember_me")
    val REMEMBERED_EMAIL = stringPreferencesKey("remembered_email")
    val REMEMBERED_PHONE = stringPreferencesKey("remembered_phone")
    val REMEMBERED_PASSWORD = stringPreferencesKey("remembered_password_enc")
    val REMEMBERED_ROLE = stringPreferencesKey("remembered_role")
    val PENDING_AUTH_NAME = stringPreferencesKey("pending_auth_name")
    val PENDING_AUTH_PHONE = stringPreferencesKey("pending_auth_phone")

    val OTP_SESSION_ACTIVE = booleanPreferencesKey("otp_session_active")
    val OTP_SESSION_USER_ID = stringPreferencesKey("otp_session_user_id")
    val OTP_SESSION_NAME = stringPreferencesKey("otp_session_name")
    val OTP_SESSION_CONTACT = stringPreferencesKey("otp_session_contact")
    val OTP_SESSION_PHONE = stringPreferencesKey("otp_session_phone")
    val OTP_SESSION_ROLE = stringPreferencesKey("otp_session_role")
    val ACTIVE_GOOGLE_PROVIDER_MODE = booleanPreferencesKey("active_google_provider_mode")

    val PROVIDER_PIN_SALT = stringPreferencesKey("provider_pin_salt")
    val PROVIDER_PIN_HASH = stringPreferencesKey("provider_pin_hash")

    val LOCAL_PROFILES_JSON = stringPreferencesKey("local_profiles_json")
    val LOCAL_BOOKINGS_JSON = stringPreferencesKey("local_bookings_json")
    val LOCAL_ACCOUNTS_JSON = stringPreferencesKey("local_accounts_json")
    val APPROVED_TECHNICIANS_JSON = stringPreferencesKey("approved_technicians_json")
    val LEGACY_LOCAL_CANCELLED_CLEARED = booleanPreferencesKey("legacy_local_cancelled_cleared_v1")
    val LEGACY_CLOUD_CANCELLED_CLEARED = booleanPreferencesKey("legacy_cloud_cancelled_cleared_v1")
    val HIDDEN_CLOUD_CANCELLED_IDS = stringPreferencesKey("hidden_cloud_cancelled_ids_json")
    val ACKNOWLEDGED_BOOKING_ALERTS_JSON = stringPreferencesKey("acknowledged_booking_alerts_json")
  }

  val languageFlow: Flow<AppLanguage> =
    context.appPreferencesDataStore.data.map { prefs ->
      when (prefs[Keys.LANGUAGE]) {
        AppLanguage.EN.name -> AppLanguage.EN
        else -> AppLanguage.BN
      }
    }

  val customAreasFlow: Flow<List<String>> =
    context.appPreferencesDataStore.data.map { prefs ->
      decodeAreaList(prefs[Keys.CUSTOM_AREAS])
    }

  val rememberMeFlow: Flow<Boolean> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.REMEMBER_ME] ?: false
    }

  val rememberedEmailFlow: Flow<String> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.REMEMBERED_EMAIL].orEmpty()
    }

  val rememberedPhoneFlow: Flow<String> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.REMEMBERED_PHONE].orEmpty()
    }

  val rememberedCredentialsFlow: Flow<RememberedCredentials> =
    context.appPreferencesDataStore.data.map { prefs ->
      val enabled = prefs[Keys.REMEMBER_ME] ?: false
      if (!enabled) {
        RememberedCredentials(rememberMe = false, contact = "", password = "", role = UserRole.CUSTOMER)
      } else {
        val role =
          UserRole.entries.firstOrNull { it.name == prefs[Keys.REMEMBERED_ROLE] } ?: UserRole.CUSTOMER
        RememberedCredentials(
          rememberMe = true,
          contact = prefs[Keys.REMEMBERED_EMAIL].orEmpty(),
          password = decryptRememberedSecret(prefs[Keys.REMEMBERED_PASSWORD].orEmpty()),
          role = role,
        )
      }
    }

  val pendingAuthNameFlow: Flow<String> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.PENDING_AUTH_NAME].orEmpty()
    }

  val pendingAuthPhoneFlow: Flow<String> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.PENDING_AUTH_PHONE].orEmpty()
    }

  val otpSessionActiveFlow: Flow<Boolean> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.OTP_SESSION_ACTIVE] ?: false
    }

  val otpSessionUserIdFlow: Flow<String> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.OTP_SESSION_USER_ID].orEmpty()
    }

  val otpSessionNameFlow: Flow<String> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.OTP_SESSION_NAME].orEmpty()
    }

  val otpSessionContactFlow: Flow<String> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.OTP_SESSION_CONTACT].orEmpty()
    }

  val otpSessionPhoneFlow: Flow<String> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.OTP_SESSION_PHONE].orEmpty()
    }

  val otpSessionRoleFlow: Flow<UserRole> =
    context.appPreferencesDataStore.data.map { prefs ->
      UserRole.entries.firstOrNull { it.name == prefs[Keys.OTP_SESSION_ROLE] } ?: UserRole.CUSTOMER
    }

  val googleProviderModeFlow: Flow<Boolean> =
    context.appPreferencesDataStore.data.map { prefs ->
      prefs[Keys.ACTIVE_GOOGLE_PROVIDER_MODE] ?: false
    }

  internal suspend fun clearAllForTesting() {
    context.appPreferencesDataStore.edit { it.clear() }
  }

  suspend fun saveOtpSession(
    name: String,
    contact: String,
    phone: String,
    role: UserRole = UserRole.CUSTOMER,
  ) {
    val cleanContact = contact.trim().take(150)
    val cleanPhone = phone.trim().take(30)
    val cleanName = name.trim().take(100)
    val stableUserId =
      if (role == UserRole.SERVICE_PROVIDER) {
        val seed = cleanPhone.ifBlank { cleanContact }
        if (ParvezServiceCatalog.isAuthorizedProviderContact(seed)) {
          "provider_parvez"
        } else {
          val clean = seed.lowercase().replace(Regex("[^a-z0-9]"), "").take(24)
          if (clean.isNotEmpty()) "provider_$clean" else "provider_local"
        }
      } else {
        buildLocalUserId(cleanPhone.ifBlank { cleanContact })
      }
    context.appPreferencesDataStore.edit { prefs ->
      prefs[Keys.OTP_SESSION_ACTIVE] = true
      prefs[Keys.OTP_SESSION_USER_ID] = stableUserId
      prefs[Keys.OTP_SESSION_NAME] = cleanName
      prefs[Keys.OTP_SESSION_CONTACT] = cleanContact
      prefs[Keys.OTP_SESSION_PHONE] = cleanPhone
      prefs[Keys.OTP_SESSION_ROLE] = role.name
    }
  }

  suspend fun clearOtpSession() {
    context.appPreferencesDataStore.edit { prefs ->
      prefs[Keys.OTP_SESSION_ACTIVE] = false
      prefs.remove(Keys.OTP_SESSION_USER_ID)
      prefs.remove(Keys.OTP_SESSION_NAME)
      prefs.remove(Keys.OTP_SESSION_CONTACT)
      prefs.remove(Keys.OTP_SESSION_PHONE)
      prefs.remove(Keys.OTP_SESSION_ROLE)
      prefs.remove(Keys.ACTIVE_GOOGLE_PROVIDER_MODE)
    }
  }

  suspend fun setGoogleProviderMode(enabled: Boolean) {
    context.appPreferencesDataStore.edit { prefs ->
      prefs[Keys.ACTIVE_GOOGLE_PROVIDER_MODE] = enabled
    }
  }

  val approvedTechniciansFlow: Flow<List<ApprovedTechnician>> =
    context.appPreferencesDataStore.data.map { prefs ->
      decodeApprovedTechniciansList(prefs[Keys.APPROVED_TECHNICIANS_JSON])
        .filter { it.active }
        .sortedByDescending { it.updatedAtMillis }
    }

  suspend fun getApprovedTechnicians(): List<ApprovedTechnician> {
    val prefs = context.appPreferencesDataStore.data.first()
    return decodeApprovedTechniciansList(prefs[Keys.APPROVED_TECHNICIANS_JSON])
      .filter { it.active }
      .sortedByDescending { it.updatedAtMillis }
  }

  suspend fun findApprovedTechnician(rawContact: String): ApprovedTechnician? {
    val key = normalizeContactKey(rawContact)
    if (key.isEmpty()) return null
    val prefs = context.appPreferencesDataStore.data.first()
    return decodeApprovedTechniciansList(prefs[Keys.APPROVED_TECHNICIANS_JSON])
      .firstOrNull { it.active && it.contactKey == key }
  }

  suspend fun isTechnicianAuthorized(rawContact: String): Boolean {
    if (ParvezServiceCatalog.isPrimaryProviderContact(rawContact)) return true
    return findApprovedTechnician(rawContact) != null
  }

  suspend fun grantTechnicianAccess(
    displayName: String,
    rawContact: String,
    phoneNumber: String = "",
    photoUrl: String = "",
    grantedBy: String = ParvezServiceCatalog.PROVIDER_EMAIL,
  ): ApprovedTechnician {
    val key = normalizeContactKey(rawContact)
    require(key.isNotEmpty()) { "Invalid technician contact." }
    val cleanName = displayName.trim().ifBlank { rawContact.trim() }.take(100)
    val explicitPhone = phoneNumber.trim().take(30)
    val resolvedPhone =
      if (explicitPhone.isNotEmpty()) {
        normalizeContactKey(explicitPhone)
      } else if (!rawContact.contains("@") && rawContact.any { it.isDigit() }) {
        key
      } else {
        ""
      }
    val cleanPhoto = photoUrl.trim().take(40_000)
    val entry = ApprovedTechnician(
      contactKey = key,
      displayName = cleanName,
      rawContact = rawContact.trim().take(150),
      phoneNumber = resolvedPhone,
      photoUrl = cleanPhoto,
      grantedBy = grantedBy.trim().ifBlank { ParvezServiceCatalog.PROVIDER_EMAIL }.take(150),
      active = true,
      updatedAtMillis = System.currentTimeMillis(),
    )
    context.appPreferencesDataStore.edit { prefs ->
      val existing = decodeApprovedTechniciansList(prefs[Keys.APPROVED_TECHNICIANS_JSON])
        .firstOrNull { it.contactKey == key }
      val finalEntry =
        if (cleanPhoto.isBlank() && existing != null && existing.photoUrl.isNotBlank()) {
          entry.copy(photoUrl = existing.photoUrl)
        } else {
          entry
        }
      val current = decodeApprovedTechniciansList(prefs[Keys.APPROVED_TECHNICIANS_JSON])
        .filterNot { it.contactKey == key }
      prefs[Keys.APPROVED_TECHNICIANS_JSON] = encodeApprovedTechniciansList(listOf(finalEntry) + current)
    }
    return entry
  }

  suspend fun updateTechnicianPhoto(
    rawContact: String,
    photoUrl: String,
    fallbackName: String = "",
  ): ApprovedTechnician? {
    val key = normalizeContactKey(rawContact)
    if (key.isEmpty()) return null
    val cleanPhoto = photoUrl.trim().take(40_000)
    var updatedEntry: ApprovedTechnician? = null
    context.appPreferencesDataStore.edit { prefs ->
      val current = decodeApprovedTechniciansList(prefs[Keys.APPROVED_TECHNICIANS_JSON])
      val existing = current.firstOrNull { it.contactKey == key }
      val entry =
        if (existing != null) {
          existing.copy(photoUrl = cleanPhoto, updatedAtMillis = System.currentTimeMillis())
        } else {
          val fallbackPhone =
            if (!rawContact.contains("@") && rawContact.any { it.isDigit() }) key else ""
          ApprovedTechnician(
            contactKey = key,
            displayName = fallbackName.trim().ifBlank { rawContact.trim() }.take(100),
            rawContact = rawContact.trim().take(150),
            phoneNumber = fallbackPhone,
            photoUrl = cleanPhoto,
            active = true,
            updatedAtMillis = System.currentTimeMillis(),
          )
        }
      updatedEntry = entry
      val merged = listOf(entry) + current.filterNot { it.contactKey == key }
      prefs[Keys.APPROVED_TECHNICIANS_JSON] = encodeApprovedTechniciansList(merged)
    }
    return updatedEntry
  }

  suspend fun revokeTechnicianAccess(rawContactOrKey: String) {
    val key = normalizeContactKey(rawContactOrKey)
    if (key.isEmpty() || ParvezServiceCatalog.isPrimaryProviderContact(key)) return
    context.appPreferencesDataStore.edit { prefs ->
      val updated = decodeApprovedTechniciansList(prefs[Keys.APPROVED_TECHNICIANS_JSON])
        .filterNot { it.contactKey == key }
      prefs[Keys.APPROVED_TECHNICIANS_JSON] = encodeApprovedTechniciansList(updated)

      val accountsMap = decodeAccountsMap(prefs[Keys.LOCAL_ACCOUNTS_JSON]).toMutableMap()
      accountsMap.remove(accountStorageKey(key, UserRole.SERVICE_PROVIDER))
      prefs[Keys.LOCAL_ACCOUNTS_JSON] = encodeAccountsMap(accountsMap)

      val activeRole = prefs[Keys.OTP_SESSION_ROLE]
      val activeContactKey = normalizeContactKey(prefs[Keys.OTP_SESSION_CONTACT].orEmpty())
      val activePhoneKey = normalizeContactKey(prefs[Keys.OTP_SESSION_PHONE].orEmpty())
      if (activeRole == UserRole.SERVICE_PROVIDER.name && (activeContactKey == key || activePhoneKey == key)) {
        prefs[Keys.OTP_SESSION_ACTIVE] = false
        prefs.remove(Keys.OTP_SESSION_USER_ID)
        prefs.remove(Keys.OTP_SESSION_NAME)
        prefs.remove(Keys.OTP_SESSION_CONTACT)
        prefs.remove(Keys.OTP_SESSION_PHONE)
        prefs.remove(Keys.OTP_SESSION_ROLE)
        prefs.remove(Keys.ACTIVE_GOOGLE_PROVIDER_MODE)
      }

      if (prefs[Keys.REMEMBERED_ROLE] == UserRole.SERVICE_PROVIDER.name &&
        normalizeContactKey(prefs[Keys.REMEMBERED_EMAIL].orEmpty()) == key
      ) {
        prefs[Keys.REMEMBER_ME] = false
        prefs.remove(Keys.REMEMBERED_EMAIL)
        prefs.remove(Keys.REMEMBERED_PHONE)
        prefs.remove(Keys.REMEMBERED_PASSWORD)
        prefs.remove(Keys.REMEMBERED_ROLE)
      }
    }
  }

  suspend fun syncApprovedTechniciansFromCloud(cloudEntries: List<ApprovedTechnician>) {
    context.appPreferencesDataStore.edit { prefs ->
      val normalized = cloudEntries
        .filter { it.active && it.contactKey.isNotBlank() && !ParvezServiceCatalog.isPrimaryProviderContact(it.contactKey) }
        .distinctBy { it.contactKey }
      prefs[Keys.APPROVED_TECHNICIANS_JSON] = encodeApprovedTechniciansList(normalized)
    }
  }

  suspend fun verifyProviderLogin(rawContact: String, pin: String): Boolean {
    if (!ParvezServiceCatalog.isPrimaryProviderContact(rawContact)) return false
    val cleanPin = pin.trim()
    if (cleanPin.length < 6) return false
    val prefs = context.appPreferencesDataStore.data.first()
    val storedSalt = prefs[Keys.PROVIDER_PIN_SALT]
    val storedHash = prefs[Keys.PROVIDER_PIN_HASH]
    return if (storedSalt.isNullOrBlank() || storedHash.isNullOrBlank()) {
      cleanPin == ParvezServiceCatalog.DEFAULT_PROVIDER_PIN
    } else {
      hashPassword(cleanPin, storedSalt) == storedHash
    }
  }

  suspend fun updateProviderPin(newPin: String) {
    val cleanPin = newPin.trim()
    require(cleanPin.length == 6 && cleanPin.all { it.isDigit() }) {
      "Provider PIN must be 6 digits."
    }
    savePrimaryProviderSecret(cleanPin)
  }

  suspend fun resetPrimaryProviderPassword(newSecret: String) {
    val cleanSecret = newSecret.trim()
    require(cleanSecret.length >= 6) {
      "Provider password or PIN must be at least 6 characters."
    }
    savePrimaryProviderSecret(cleanSecret)
  }

  private suspend fun savePrimaryProviderSecret(cleanSecret: String) {
    val salt = generateSaltHex()
    val hash = hashPassword(cleanSecret, salt)
    context.appPreferencesDataStore.edit { prefs ->
      prefs[Keys.PROVIDER_PIN_SALT] = salt
      prefs[Keys.PROVIDER_PIN_HASH] = hash
      // Keep primary technician contacts free of conflicting stale account hashes
      val map = decodeAccountsMap(prefs[Keys.LOCAL_ACCOUNTS_JSON]).toMutableMap()
      map.remove(accountStorageKey(ParvezServiceCatalog.PROVIDER_EMAIL, UserRole.SERVICE_PROVIDER))
      map.remove(accountStorageKey(ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY, UserRole.SERVICE_PROVIDER))
      map.remove(accountStorageKey(ParvezServiceCatalog.SHOP_PHONE_SECONDARY_DISPLAY, UserRole.SERVICE_PROVIDER))
      prefs[Keys.LOCAL_ACCOUNTS_JSON] = encodeAccountsMap(map)

      if (prefs[Keys.REMEMBERED_ROLE] == UserRole.SERVICE_PROVIDER.name && prefs[Keys.REMEMBER_ME] == true) {
        val remKey = normalizeContactKey(prefs[Keys.REMEMBERED_EMAIL].orEmpty())
        if (remKey.isEmpty() || ParvezServiceCatalog.isPrimaryProviderContact(remKey)) {
          prefs[Keys.REMEMBERED_PASSWORD] = encryptRememberedSecret(cleanSecret)
        }
      }
    }
  }

  suspend fun findAccountByContact(
    rawContact: String,
    role: UserRole = UserRole.CUSTOMER,
  ): RegisteredAccount? {
    val key = normalizeContactKey(rawContact)
    if (key.isEmpty()) return null
    val prefs = context.appPreferencesDataStore.data.first()
    val map = decodeAccountsMap(prefs[Keys.LOCAL_ACCOUNTS_JSON])
    return map[accountStorageKey(key, role)]
  }

  suspend fun findCustomerProfileByContact(rawContact: String): UserProfile? {
    val key = normalizeContactKey(rawContact)
    if (key.isEmpty()) return null
    val prefs = context.appPreferencesDataStore.data.first()
    val profiles = decodeProfilesMap(prefs[Keys.LOCAL_PROFILES_JSON]).values
    return profiles.firstOrNull { profile ->
      !profile.userId.startsWith("provider_") &&
        (normalizeContactKey(profile.phoneNumber) == key || normalizeContactKey(profile.email) == key)
    }
  }

  suspend fun registerAccount(
    name: String,
    contact: String,
    phone: String,
    password: String,
    role: UserRole = UserRole.CUSTOMER,
  ): RegisteredAccount {
    val key = normalizeContactKey(contact)
    val storageKey = accountStorageKey(key, role)
    val salt = generateSaltHex()
    val hash = hashPassword(password, salt)
    val account = RegisteredAccount(
      contactKey = key,
      displayName = name.trim().take(100),
      phone = phone.trim().take(30),
      saltHex = salt,
      passwordHashHex = hash,
      role = role,
    )
    context.appPreferencesDataStore.edit { prefs ->
      val map = decodeAccountsMap(prefs[Keys.LOCAL_ACCOUNTS_JSON]).toMutableMap()
      map[storageKey] = account
      prefs[Keys.LOCAL_ACCOUNTS_JSON] = encodeAccountsMap(map)
    }
    return account
  }

  suspend fun verifyLoginCredentials(
    rawContact: String,
    password: String,
    role: UserRole = UserRole.CUSTOMER,
  ): LoginValidationResult {
    val account = findAccountByContact(rawContact, role) ?: return LoginValidationResult.AccountNotFound
    val candidateHash = hashPassword(password, account.saltHex)
    return if (candidateHash == account.passwordHashHex) {
      LoginValidationResult.Success(account)
    } else {
      LoginValidationResult.WrongPassword
    }
  }

  suspend fun updateAccountPassword(
    rawContact: String,
    newPassword: String,
    role: UserRole = UserRole.CUSTOMER,
  ): RegisteredAccount? {
    val key = normalizeContactKey(rawContact)
    val storageKey = accountStorageKey(key, role)
    var updated: RegisteredAccount? = null
    context.appPreferencesDataStore.edit { prefs ->
      val map = decodeAccountsMap(prefs[Keys.LOCAL_ACCOUNTS_JSON]).toMutableMap()
      val existing = map[storageKey] ?: return@edit
      val salt = generateSaltHex()
      val hash = hashPassword(newPassword, salt)
      val next = existing.copy(saltHex = salt, passwordHashHex = hash, role = role)
      map[storageKey] = next
      prefs[Keys.LOCAL_ACCOUNTS_JSON] = encodeAccountsMap(map)
      updated = next
    }
    return updated
  }

  suspend fun upsertAccountPassword(
    name: String,
    rawContact: String,
    phone: String,
    newPassword: String,
    role: UserRole = UserRole.CUSTOMER,
  ): RegisteredAccount {
    val key = normalizeContactKey(rawContact)
    val storageKey = accountStorageKey(key, role)
    val salt = generateSaltHex()
    val hash = hashPassword(newPassword, salt)
    var saved: RegisteredAccount? = null
    context.appPreferencesDataStore.edit { prefs ->
      val map = decodeAccountsMap(prefs[Keys.LOCAL_ACCOUNTS_JSON]).toMutableMap()
      val existing = map[storageKey]
      val next =
        if (existing != null) {
          existing.copy(
            displayName = existing.displayName.ifBlank { name.trim().take(100) },
            phone = existing.phone.ifBlank { phone.trim().take(30) },
            saltHex = salt,
            passwordHashHex = hash,
            role = role,
          )
        } else {
          RegisteredAccount(
            contactKey = key,
            displayName = name.trim().ifBlank { rawContact.trim() }.take(100),
            phone = phone.trim().take(30),
            saltHex = salt,
            passwordHashHex = hash,
            role = role,
          )
        }
      map[storageKey] = next
      prefs[Keys.LOCAL_ACCOUNTS_JSON] = encodeAccountsMap(map)
      saved = next
    }
    return saved!!
  }

  suspend fun syncRememberedCredentialAfterReset(
    contact: String,
    role: UserRole,
    newPassword: String,
    rememberMeChecked: Boolean,
  ) {
    if (rememberMeChecked) {
      saveRememberedLogin(rememberMe = true, email = contact, password = newPassword, role = role)
      return
    }
    val key = normalizeContactKey(contact)
    context.appPreferencesDataStore.edit { prefs ->
      val storedRole = prefs[Keys.REMEMBERED_ROLE]
      val storedKey = normalizeContactKey(prefs[Keys.REMEMBERED_EMAIL].orEmpty())
      if (storedRole == role.name && (storedKey == key || (ParvezServiceCatalog.isPrimaryProviderContact(key) && ParvezServiceCatalog.isPrimaryProviderContact(storedKey)))) {
        if (prefs[Keys.REMEMBER_ME] == true) {
          prefs[Keys.REMEMBERED_PASSWORD] = encryptRememberedSecret(newPassword)
        } else {
          prefs.remove(Keys.REMEMBERED_EMAIL)
          prefs.remove(Keys.REMEMBERED_PHONE)
          prefs.remove(Keys.REMEMBERED_PASSWORD)
          prefs.remove(Keys.REMEMBERED_ROLE)
        }
      }
    }
  }

  suspend fun savePendingAuthContact(name: String, phone: String) {
    context.appPreferencesDataStore.edit { prefs ->
      prefs[Keys.PENDING_AUTH_NAME] = name.trim().take(100)
      prefs[Keys.PENDING_AUTH_PHONE] = phone.trim().take(30)
    }
  }

  suspend fun clearPendingAuthContact() {
    context.appPreferencesDataStore.edit { prefs ->
      prefs.remove(Keys.PENDING_AUTH_NAME)
      prefs.remove(Keys.PENDING_AUTH_PHONE)
    }
  }

  suspend fun saveRememberedLogin(
    rememberMe: Boolean,
    email: String,
    password: String = "",
    role: UserRole = UserRole.CUSTOMER,
  ) {
    val cleanContact = email.trim().take(150)
    val shouldRemember = rememberMe && cleanContact.isNotEmpty()
    val encryptedSecret =
      if (shouldRemember && password.isNotEmpty()) encryptRememberedSecret(password) else ""
    context.appPreferencesDataStore.edit { prefs ->
      prefs[Keys.REMEMBER_ME] = shouldRemember
      if (shouldRemember) {
        prefs[Keys.REMEMBERED_EMAIL] = cleanContact
        prefs[Keys.REMEMBERED_ROLE] = role.name
        if (encryptedSecret.isNotEmpty()) {
          prefs[Keys.REMEMBERED_PASSWORD] = encryptedSecret
        } else {
          prefs.remove(Keys.REMEMBERED_PASSWORD)
        }
      } else {
        prefs.remove(Keys.REMEMBERED_EMAIL)
        prefs.remove(Keys.REMEMBERED_PHONE)
        prefs.remove(Keys.REMEMBERED_PASSWORD)
        prefs.remove(Keys.REMEMBERED_ROLE)
      }
    }
  }

  suspend fun saveRememberedPhone(rememberMe: Boolean, phone: String) {
    context.appPreferencesDataStore.edit { prefs ->
      prefs[Keys.REMEMBER_ME] = rememberMe
      prefs[Keys.REMEMBERED_PHONE] = if (rememberMe) phone.trim().take(30) else ""
    }
  }

  suspend fun setLanguage(language: AppLanguage) {
    context.appPreferencesDataStore.edit { prefs ->
      prefs[Keys.LANGUAGE] = language.name
    }
  }

  suspend fun addCustomArea(name: String) {
    val clean = name.trim().take(60)
    if (clean.isBlank()) return
    context.appPreferencesDataStore.edit { prefs ->
      val current = decodeAreaList(prefs[Keys.CUSTOM_AREAS])
      val updated = listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }
      prefs[Keys.CUSTOM_AREAS] = encodeAreaList(updated.take(20))
    }
  }

  suspend fun removeCustomArea(name: String) {
    val clean = name.trim()
    context.appPreferencesDataStore.edit { prefs ->
      val current = decodeAreaList(prefs[Keys.CUSTOM_AREAS])
      val updated = current.filterNot { it.equals(clean, ignoreCase = true) }
      prefs[Keys.CUSTOM_AREAS] = encodeAreaList(updated)
    }
  }

  fun observeLocalProfile(userId: String): Flow<UserProfile?> =
    context.appPreferencesDataStore.data.map { prefs ->
      decodeProfilesMap(prefs[Keys.LOCAL_PROFILES_JSON])[userId]
    }

  suspend fun ensureLocalProfileExists(
    userId: String,
    displayName: String,
    email: String,
    phoneNumber: String,
  ) {
    val cleanName = displayName.trim().take(100)
    val cleanEmail = email.trim().take(150)
    val cleanPhone = phoneNumber.trim().take(30)
    context.appPreferencesDataStore.edit { prefs ->
      val map = decodeProfilesMap(prefs[Keys.LOCAL_PROFILES_JSON]).toMutableMap()
      val existing = map[userId]
      val nowTs = millisToTimestamp(System.currentTimeMillis())
      if (existing == null) {
        map[userId] = UserProfile(
          userId = userId,
          displayName = cleanName.ifBlank { "Customer" },
          email = cleanEmail,
          phoneNumber = cleanPhone,
          defaultAddress = "",
          defaultLat = ParvezServiceCatalog.DEFAULT_CUSTOMER_LAT,
          defaultLng = ParvezServiceCatalog.DEFAULT_CUSTOMER_LNG,
          createdAt = nowTs,
          updatedAt = nowTs,
        )
      } else {
        val nextName =
          if ((existing.displayName.isBlank() || existing.displayName == "Customer") && cleanName.isNotBlank()) {
            cleanName
          } else {
            existing.displayName
          }
        val nextPhone = existing.phoneNumber.ifBlank { cleanPhone }
        val nextEmail = existing.email.ifBlank { cleanEmail }
        if (nextName != existing.displayName || nextPhone != existing.phoneNumber || nextEmail != existing.email) {
          map[userId] = existing.copy(
            displayName = nextName,
            phoneNumber = nextPhone,
            email = nextEmail,
            updatedAt = nowTs,
          )
        }
      }
      prefs[Keys.LOCAL_PROFILES_JSON] = encodeProfilesMap(map)
    }
  }

  suspend fun updateLocalProfile(
    userId: String,
    displayName: String,
    phoneNumber: String,
    defaultAddress: String,
    defaultLat: Double,
    defaultLng: Double,
  ) {
    context.appPreferencesDataStore.edit { prefs ->
      val map = decodeProfilesMap(prefs[Keys.LOCAL_PROFILES_JSON]).toMutableMap()
      val existing = map[userId]
      val nowTs = millisToTimestamp(System.currentTimeMillis())
      map[userId] = UserProfile(
        userId = userId,
        displayName = displayName.trim().ifBlank { "Customer" }.take(100),
        email = existing?.email.orEmpty(),
        phoneNumber = phoneNumber.trim().take(30),
        defaultAddress = defaultAddress.trim().take(300),
        defaultLat = defaultLat,
        defaultLng = defaultLng,
        createdAt = existing?.createdAt ?: nowTs,
        updatedAt = nowTs,
      )
      prefs[Keys.LOCAL_PROFILES_JSON] = encodeProfilesMap(map)
    }
  }

  val hiddenCloudCancelledIdsFlow: Flow<Set<String>> =
    context.appPreferencesDataStore.data.map { prefs ->
      decodeAreaList(prefs[Keys.HIDDEN_CLOUD_CANCELLED_IDS]).toSet()
    }

  val acknowledgedBookingAlertIdsFlow: Flow<Set<String>> =
    context.appPreferencesDataStore.data.map { prefs ->
      decodeAreaList(prefs[Keys.ACKNOWLEDGED_BOOKING_ALERTS_JSON]).toSet()
    }

  suspend fun acknowledgeBookingAlert(bookingId: String) {
    val cleanId = bookingId.trim()
    if (cleanId.isBlank()) return
    context.appPreferencesDataStore.edit { prefs ->
      val current = decodeAreaList(prefs[Keys.ACKNOWLEDGED_BOOKING_ALERTS_JSON])
      if (cleanId !in current) {
        val updated = (listOf(cleanId) + current).distinct().take(250)
        prefs[Keys.ACKNOWLEDGED_BOOKING_ALERTS_JSON] = encodeAreaList(updated)
      }
    }
  }

  suspend fun acknowledgeBookingAlerts(bookingIds: Collection<String>) {
    val cleanIds = bookingIds.map { it.trim() }.filter { it.isNotBlank() }
    if (cleanIds.isEmpty()) return
    context.appPreferencesDataStore.edit { prefs ->
      val current = decodeAreaList(prefs[Keys.ACKNOWLEDGED_BOOKING_ALERTS_JSON])
      val updated = (cleanIds + current).distinct().take(250)
      prefs[Keys.ACKNOWLEDGED_BOOKING_ALERTS_JSON] = encodeAreaList(updated)
    }
  }

  suspend fun clearExistingLocalCancelledOnce() {
    context.appPreferencesDataStore.edit { prefs ->
      if (prefs[Keys.LEGACY_LOCAL_CANCELLED_CLEARED] == true) return@edit
      val currentLocal = decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON])
      val cleanedLocal = currentLocal.filterNot { it.status == BookingStatus.CANCELLED.name }
      if (cleanedLocal.size != currentLocal.size) {
        prefs[Keys.LOCAL_BOOKINGS_JSON] = encodeBookingsList(cleanedLocal)
      }
      prefs[Keys.LEGACY_LOCAL_CANCELLED_CLEARED] = true
    }
  }

  suspend fun captureExistingCloudCancelledOnce(bookings: List<RepairBooking>) {
    context.appPreferencesDataStore.edit { prefs ->
      if (prefs[Keys.LEGACY_CLOUD_CANCELLED_CLEARED] == true) return@edit
      val cancelledIds = bookings
        .filter { it.status == BookingStatus.CANCELLED.name && it.bookingId.isNotBlank() }
        .map { it.bookingId }
        .distinct()
      prefs[Keys.HIDDEN_CLOUD_CANCELLED_IDS] = encodeAreaList(cancelledIds)
      prefs[Keys.LEGACY_CLOUD_CANCELLED_CLEARED] = true
    }
  }

  fun observeLocalBookings(userId: String): Flow<List<RepairBooking>> =
    context.appPreferencesDataStore.data.map { prefs ->
      decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON])
        .filter { it.userId == userId }
        .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

  fun observeAllLocalBookings(): Flow<List<RepairBooking>> =
    context.appPreferencesDataStore.data.map { prefs ->
      decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON])
        .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

  fun observeLocalBookingAnyUser(bookingId: String): Flow<RepairBooking?> =
    context.appPreferencesDataStore.data.map { prefs ->
      decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON])
        .firstOrNull { it.bookingId == bookingId }
    }

  suspend fun getLocalBookingById(userId: String, bookingId: String): RepairBooking? {
    val prefs = context.appPreferencesDataStore.data.first()
    return decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON])
      .firstOrNull { it.userId == userId && it.bookingId == bookingId }
  }

  suspend fun addLocalBooking(booking: RepairBooking) {
    context.appPreferencesDataStore.edit { prefs ->
      val list = decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON]).toMutableList()
      list.removeAll { it.bookingId == booking.bookingId }
      list.add(0, booking)
      prefs[Keys.LOCAL_BOOKINGS_JSON] = encodeBookingsList(list.take(100))
    }
  }

  suspend fun cancelLocalBooking(userId: String, bookingId: String) {
    context.appPreferencesDataStore.edit { prefs ->
      val list = decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON]).map { item ->
        if (item.userId == userId && item.bookingId == bookingId) {
          item.copy(
            status = BookingStatus.CANCELLED.name,
            updatedAt = millisToTimestamp(System.currentTimeMillis()),
          )
        } else {
          item
        }
      }
      prefs[Keys.LOCAL_BOOKINGS_JSON] = encodeBookingsList(list)
    }
  }

  suspend fun updateLocalBookingByProvider(
    ownerUserId: String,
    bookingId: String,
    nextStatus: BookingStatus,
    etaMinutes: Long? = null,
    technicianLat: Double? = null,
    technicianLng: Double? = null,
    technicianName: String? = null,
    technicianPhone: String? = null,
    technicianPhotoUrl: String? = null,
    actingTechnicianKey: String = "",
    isPrimaryProvider: Boolean = true,
  ): Boolean {
    var updated = false
    val nowMillis = System.currentTimeMillis()
    context.appPreferencesDataStore.edit { prefs ->
      val currentList = decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON])
      val list = currentList.map { item ->
        if (item.bookingId == bookingId && (ownerUserId.isBlank() || item.userId == ownerUserId)) {
          val prevStatus = BookingStatus.fromName(item.status)
          if (prevStatus == BookingStatus.COMPLETED || prevStatus == BookingStatus.CANCELLED) {
            throw IllegalStateException("Booking is already finalized.")
          }
          val existingKey = ParvezServiceCatalog.normalizePhoneKey(item.assignedTechnicianKey)
          val normalizedActingKey = ParvezServiceCatalog.normalizePhoneKey(
            actingTechnicianKey.ifBlank {
              if (isPrimaryProvider) {
                ParvezServiceCatalog.PROVIDER_EMAIL
              } else {
                technicianPhone.orEmpty()
              }
            }
          )
          if (!isPrimaryProvider && prevStatus != BookingStatus.PENDING) {
            val isOwnedByActing =
              if (existingKey.isNotBlank()) {
                existingKey == normalizedActingKey
              } else {
                val legacyPhoneKey = ParvezServiceCatalog.normalizePhoneKey(item.technicianPhone)
                legacyPhoneKey.isNotBlank() &&
                  !ParvezServiceCatalog.isPrimaryProviderContact(legacyPhoneKey) &&
                  legacyPhoneKey == normalizedActingKey
              }
            if (!isOwnedByActing) {
              throw BookingAlreadyClaimedException()
            }
          }

          val preserveAddedTechAttribution =
            isPrimaryProvider &&
              prevStatus != BookingStatus.PENDING &&
              existingKey.isNotBlank() &&
              !ParvezServiceCatalog.isPrimaryProviderContact(existingKey)

          val nextAssignedKey =
            when {
              prevStatus == BookingStatus.PENDING -> normalizedActingKey.ifBlank {
                if (isPrimaryProvider) ParvezServiceCatalog.PROVIDER_EMAIL else existingKey
              }
              existingKey.isNotBlank() -> existingKey
              else -> normalizedActingKey.ifBlank {
                if (isPrimaryProvider) ParvezServiceCatalog.PROVIDER_EMAIL else ""
              }
            }
          val nextReceivedAtMillis =
            if (item.receivedAtMillis > 0L) {
              item.receivedAtMillis
            } else if (nextStatus != BookingStatus.PENDING && nextStatus != BookingStatus.CANCELLED) {
              nowMillis
            } else {
              0L
            }
          val nextCompletedAtMillis =
            if (nextStatus == BookingStatus.COMPLETED) {
              nowMillis
            } else {
              item.completedAtMillis
            }

          updated = true
          item.copy(
            status = nextStatus.name,
            etaMinutes = etaMinutes?.coerceIn(0L, 600L) ?: item.etaMinutes,
            technicianLat = technicianLat ?: item.technicianLat,
            technicianLng = technicianLng ?: item.technicianLng,
            technicianName =
              if (preserveAddedTechAttribution) {
                item.technicianName
              } else {
                technicianName?.takeIf { it.isNotBlank() } ?: item.technicianName
              },
            technicianPhone =
              if (preserveAddedTechAttribution) {
                item.technicianPhone
              } else {
                technicianPhone?.takeIf { it.isNotBlank() } ?: item.technicianPhone
              },
            technicianPhotoUrl =
              if (preserveAddedTechAttribution) {
                item.technicianPhotoUrl
              } else {
                technicianPhotoUrl ?: item.technicianPhotoUrl
              },
            assignedTechnicianKey = nextAssignedKey,
            receivedAtMillis = nextReceivedAtMillis,
            completedAtMillis = nextCompletedAtMillis,
            updatedAt = millisToTimestamp(nowMillis),
          )
        } else {
          item
        }
      }
      if (updated) {
        prefs[Keys.LOCAL_BOOKINGS_JSON] = encodeBookingsList(list)
      }
    }
    return updated
  }

  suspend fun updateLocalBookingServices(
    ownerUserId: String,
    bookingId: String,
    selectedServices: List<ServiceCatalogItem>,
    isPrimaryProvider: Boolean,
  ): Boolean {
    if (!isPrimaryProvider) {
      throw SecurityException("Only primary technician Parvez Hossain can edit booked services.")
    }
    val uniqueServices = selectedServices.distinctBy { it.id }.take(10)
    require(uniqueServices.isNotEmpty()) { "At least one service must be selected." }
    val newServiceIds = uniqueServices.map { it.id }
    val newTitlesEn = uniqueServices.joinToString(", ") { it.titleEn }.take(300)
    val newTitlesBn = uniqueServices.joinToString(", ") { it.titleBn }.take(400)
    val newMin = uniqueServices.sumOf { it.estimatedMinBdt }.coerceIn(0L, 100000L)
    val newMax = uniqueServices.sumOf { it.estimatedMaxBdt }.coerceIn(newMin, 100000L)
    val allowedIds = newServiceIds.toSet()

    var updated = false
    val nowMillis = System.currentTimeMillis()
    context.appPreferencesDataStore.edit { prefs ->
      val list = decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON]).map { item ->
        if (item.bookingId == bookingId && (ownerUserId.isBlank() || item.userId == ownerUserId)) {
          if (BookingStatus.fromName(item.status) == BookingStatus.CANCELLED) {
            throw IllegalStateException("Cancelled booking cannot have its services edited.")
          }
          val scopedItems = item.serviceItemBillsBdt.filterKeys { it in allowedIds }
          val nextFinalBill =
            if (allowedIds != item.serviceIds.toSet()) {
              scopedItems.values.filter { it > 0L }.sum().coerceIn(0L, 100000L)
            } else {
              item.finalBillBdt
            }
          updated = true
          item.copy(
            serviceIds = newServiceIds,
            serviceTitlesEn = newTitlesEn,
            serviceTitlesBn = newTitlesBn,
            estimatedMinBdt = newMin,
            estimatedMaxBdt = newMax,
            serviceItemBillsBdt = scopedItems,
            finalBillBdt = nextFinalBill,
            updatedAt = millisToTimestamp(nowMillis),
          )
        } else {
          item
        }
      }
      if (updated) {
        prefs[Keys.LOCAL_BOOKINGS_JSON] = encodeBookingsList(list)
      }
    }
    return updated
  }

  suspend fun updateLocalBookingVisitSchedule(
    ownerUserId: String,
    bookingId: String,
    preferredDate: String,
    timeSlot: TimeSlot,
    isPrimaryProvider: Boolean,
  ): Boolean {
    if (!isPrimaryProvider) {
      throw SecurityException("Only primary technician Parvez Hossain can edit the visit schedule.")
    }
    val cleanDate = preferredDate.trim().take(40)
    require(cleanDate.length in 4..40) { "Invalid preferred date." }

    var updated = false
    val nowMillis = System.currentTimeMillis()
    context.appPreferencesDataStore.edit { prefs ->
      val list = decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON]).map { item ->
        if (item.bookingId == bookingId && (ownerUserId.isBlank() || item.userId == ownerUserId)) {
          if (BookingStatus.fromName(item.status) == BookingStatus.CANCELLED) {
            throw IllegalStateException("Cancelled booking cannot have its visit schedule edited.")
          }
          updated = true
          item.copy(
            preferredDate = cleanDate,
            timeSlot = timeSlot.name,
            updatedAt = millisToTimestamp(nowMillis),
          )
        } else {
          item
        }
      }
      if (updated) {
        prefs[Keys.LOCAL_BOOKINGS_JSON] = encodeBookingsList(list)
      }
    }
    return updated
  }

  suspend fun updateLocalBookingFinalBill(
    ownerUserId: String,
    bookingId: String,
    finalBillBdt: Long,
    serviceItemBillsBdt: Map<String, Long> = emptyMap(),
    isPrimaryProvider: Boolean,
  ): Boolean {
    if (!isPrimaryProvider) {
      throw SecurityException("Only primary technician Parvez Hossain can set or edit the final bill.")
    }
    val sanitizedItems = serviceItemBillsBdt.entries
      .mapNotNull { (key, value) ->
        val cleanKey = key.trim()
        if (cleanKey.isNotEmpty() && value in 1L..100000L) cleanKey to value else null
      }
      .toMap()
    val effectiveTotal =
      if (finalBillBdt > 0L) finalBillBdt else sanitizedItems.values.sum()
    require(effectiveTotal in 0L..100000L) { "Final bill must be between 0 and 100000 BDT." }
    var updated = false
    val nowMillis = System.currentTimeMillis()
    context.appPreferencesDataStore.edit { prefs ->
      val list = decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON]).map { item ->
        if (item.bookingId == bookingId && (ownerUserId.isBlank() || item.userId == ownerUserId)) {
          if (BookingStatus.fromName(item.status) == BookingStatus.CANCELLED) {
            throw IllegalStateException("Cancelled booking cannot have its bill edited.")
          }
          val allowedIds = item.serviceIds.toSet()
          val scopedItems = sanitizedItems.filterKeys { it in allowedIds }
          val resolvedItems =
            if (scopedItems.isNotEmpty()) {
              scopedItems
            } else if (item.serviceIds.size == 1 && effectiveTotal > 0L) {
              mapOf(item.serviceIds.first() to effectiveTotal)
            } else {
              emptyMap()
            }
          updated = true
          item.copy(
            finalBillBdt = effectiveTotal,
            serviceItemBillsBdt = resolvedItems,
            updatedAt = millisToTimestamp(nowMillis),
          )
        } else {
          item
        }
      }
      if (updated) {
        prefs[Keys.LOCAL_BOOKINGS_JSON] = encodeBookingsList(list)
      }
    }
    return updated
  }

  suspend fun rescheduleLocalBooking(
    userId: String,
    bookingId: String,
    preferredDate: String,
    timeSlot: TimeSlot,
    phoneNumber: String,
    landmarkNote: String,
    issueNotes: String,
  ) {
    context.appPreferencesDataStore.edit { prefs ->
      val list = decodeBookingsList(prefs[Keys.LOCAL_BOOKINGS_JSON]).map { item ->
        if (item.userId == userId && item.bookingId == bookingId) {
          item.copy(
            preferredDate = preferredDate.trim().take(40),
            timeSlot = timeSlot.name,
            phoneNumber = phoneNumber.trim().take(30),
            landmarkNote = landmarkNote.trim().take(250),
            issueNotes = issueNotes.trim().take(500),
            updatedAt = millisToTimestamp(System.currentTimeMillis()),
          )
        } else {
          item
        }
      }
      prefs[Keys.LOCAL_BOOKINGS_JSON] = encodeBookingsList(list)
    }
  }

  private fun buildLocalUserId(seed: String): String {
    val clean = seed.lowercase().replace(Regex("[^a-z0-9]"), "").take(24)
    return if (clean.isNotEmpty()) "otp_$clean" else "otp_customer"
  }

  private fun millisToTimestamp(millis: Long): Timestamp {
    val safeMillis = millis.coerceAtLeast(0L)
    return Timestamp(safeMillis / 1000L, ((safeMillis % 1000L) * 1_000_000L).toInt())
  }

  private fun timestampToMillis(ts: Timestamp?): Long {
    if (ts == null) return System.currentTimeMillis()
    return ts.seconds * 1000L + (ts.nanoseconds / 1_000_000L)
  }

  private fun decodeProfilesMap(raw: String?): Map<String, UserProfile> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching {
      val root = JSONObject(raw)
      buildMap {
        val keys = root.keys()
        while (keys.hasNext()) {
          val key = keys.next()
          val obj = root.optJSONObject(key) ?: continue
          put(
            key,
            UserProfile(
              userId = obj.optString("userId", key),
              displayName = obj.optString("displayName", ""),
              email = obj.optString("email", ""),
              phoneNumber = obj.optString("phoneNumber", ""),
              defaultAddress = obj.optString("defaultAddress", ""),
              defaultLat = obj.optDouble("defaultLat", ParvezServiceCatalog.DEFAULT_CUSTOMER_LAT),
              defaultLng = obj.optDouble("defaultLng", ParvezServiceCatalog.DEFAULT_CUSTOMER_LNG),
              createdAt = millisToTimestamp(obj.optLong("createdAtMillis", System.currentTimeMillis())),
              updatedAt = millisToTimestamp(obj.optLong("updatedAtMillis", System.currentTimeMillis())),
            ),
          )
        }
      }
    }.getOrDefault(emptyMap())
  }

  private fun encodeProfilesMap(map: Map<String, UserProfile>): String {
    val root = JSONObject()
    map.forEach { (key, profile) ->
      root.put(
        key,
        JSONObject().apply {
          put("userId", profile.userId)
          put("displayName", profile.displayName)
          put("email", profile.email)
          put("phoneNumber", profile.phoneNumber)
          put("defaultAddress", profile.defaultAddress)
          put("defaultLat", profile.defaultLat)
          put("defaultLng", profile.defaultLng)
          put("createdAtMillis", timestampToMillis(profile.createdAt))
          put("updatedAtMillis", timestampToMillis(profile.updatedAt))
        },
      )
    }
    return root.toString()
  }

  private fun decodeBookingsList(raw: String?): List<RepairBooking> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val serviceIdsArr = obj.optJSONArray("serviceIds") ?: JSONArray()
          val serviceIds = buildList {
            for (j in 0 until serviceIdsArr.length()) {
              val id = serviceIdsArr.optString(j).trim()
              if (id.isNotEmpty()) add(id)
            }
          }
          val serviceItemBillsObj = obj.optJSONObject("serviceItemBillsBdt")
          val serviceItemBills = buildMap {
            if (serviceItemBillsObj != null) {
              val itemKeys = serviceItemBillsObj.keys()
              while (itemKeys.hasNext()) {
                val itemKey = itemKeys.next().trim()
                val amount = serviceItemBillsObj.optLong(itemKey, 0L)
                if (itemKey.isNotEmpty() && amount > 0L) {
                  put(itemKey, amount)
                }
              }
            }
          }
          add(
            RepairBooking(
              bookingId = obj.optString("bookingId", ""),
              userId = obj.optString("userId", ""),
              serviceIds = serviceIds,
              serviceTitlesEn = obj.optString("serviceTitlesEn", ""),
              serviceTitlesBn = obj.optString("serviceTitlesBn", ""),
              applianceType = obj.optString("applianceType", ApplianceType.DOUBLE_DOOR.name),
              fridgeBrand = obj.optString("fridgeBrand", ""),
              serviceArea = obj.optString("serviceArea", ""),
              estimatedMinBdt = obj.optLong("estimatedMinBdt", 0L),
              estimatedMaxBdt = obj.optLong("estimatedMaxBdt", 0L),
              finalBillBdt = obj.optLong("finalBillBdt", 0L),
              serviceItemBillsBdt = serviceItemBills,
              customerName = obj.optString("customerName", ""),
              phoneNumber = obj.optString("phoneNumber", ""),
              addressLine = obj.optString("addressLine", ""),
              landmarkNote = obj.optString("landmarkNote", ""),
              customerLat = obj.optDouble("customerLat", ParvezServiceCatalog.DEFAULT_CUSTOMER_LAT),
              customerLng = obj.optDouble("customerLng", ParvezServiceCatalog.DEFAULT_CUSTOMER_LNG),
              preferredDate = obj.optString("preferredDate", ""),
              timeSlot = obj.optString("timeSlot", TimeSlot.MORNING.name),
              issueNotes = obj.optString("issueNotes", ""),
              status = obj.optString("status", BookingStatus.PENDING.name),
              technicianName = obj.optString("technicianName", ParvezServiceCatalog.TECHNICIAN_NAME_EN),
              technicianPhone = obj.optString("technicianPhone", ParvezServiceCatalog.TECHNICIAN_PHONE),
              technicianPhotoUrl = obj.optString("technicianPhotoUrl", ""),
              technicianLat = obj.optDouble("technicianLat", ParvezServiceCatalog.HUB_LAT),
              technicianLng = obj.optDouble("technicianLng", ParvezServiceCatalog.HUB_LNG),
              etaMinutes = obj.optLong("etaMinutes", 30L),
              assignedTechnicianKey = obj.optString("assignedTechnicianKey", ""),
              receivedAtMillis = obj.optLong("receivedAtMillis", 0L),
              completedAtMillis = obj.optLong("completedAtMillis", 0L),
              createdAt = millisToTimestamp(obj.optLong("createdAtMillis", System.currentTimeMillis())),
              updatedAt = millisToTimestamp(obj.optLong("updatedAtMillis", System.currentTimeMillis())),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun encodeBookingsList(list: List<RepairBooking>): String {
    val array = JSONArray()
    list.forEach { b ->
      val serviceIdsArr = JSONArray()
      b.serviceIds.forEach { serviceIdsArr.put(it) }
      val serviceItemBillsJson = JSONObject()
      b.serviceItemBillsBdt.forEach { (serviceId, amount) ->
        if (serviceId.isNotBlank() && amount > 0L) {
          serviceItemBillsJson.put(serviceId, amount)
        }
      }
      array.put(
        JSONObject().apply {
          put("bookingId", b.bookingId)
          put("userId", b.userId)
          put("serviceIds", serviceIdsArr)
          put("serviceTitlesEn", b.serviceTitlesEn)
          put("serviceTitlesBn", b.serviceTitlesBn)
          put("applianceType", b.applianceType)
          put("fridgeBrand", b.fridgeBrand)
          put("serviceArea", b.serviceArea)
          put("estimatedMinBdt", b.estimatedMinBdt)
          put("estimatedMaxBdt", b.estimatedMaxBdt)
          put("finalBillBdt", b.finalBillBdt)
          put("serviceItemBillsBdt", serviceItemBillsJson)
          put("customerName", b.customerName)
          put("phoneNumber", b.phoneNumber)
          put("addressLine", b.addressLine)
          put("landmarkNote", b.landmarkNote)
          put("customerLat", b.customerLat)
          put("customerLng", b.customerLng)
          put("preferredDate", b.preferredDate)
          put("timeSlot", b.timeSlot)
          put("issueNotes", b.issueNotes)
          put("status", b.status)
          put("technicianName", b.technicianName)
          put("technicianPhone", b.technicianPhone)
          put("technicianPhotoUrl", b.technicianPhotoUrl)
          put("technicianLat", b.technicianLat)
          put("technicianLng", b.technicianLng)
          put("etaMinutes", b.etaMinutes)
          put("assignedTechnicianKey", b.assignedTechnicianKey)
          put("receivedAtMillis", b.receivedAtMillis)
          put("completedAtMillis", b.completedAtMillis)
          put("createdAtMillis", timestampToMillis(b.createdAt))
          put("updatedAtMillis", timestampToMillis(b.updatedAt))
        },
      )
    }
    return array.toString()
  }

  private fun decodeAreaList(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val value = array.optString(i).trim()
          if (value.isNotEmpty()) add(value)
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun encodeAreaList(areas: List<String>): String {
    val array = JSONArray()
    areas.forEach { array.put(it) }
    return array.toString()
  }

  private fun normalizeContactKey(raw: String): String {
    val trimmed = raw.trim()
    val compact = trimmed.replace(Regex("[\\s\\-()]"), "")
    return when {
      Regex("^01[3-9]\\d{8}$").matches(compact) -> compact
      Regex("^\\+?8801[3-9]\\d{8}$").matches(compact) -> compact.substring(compact.indexOf("01"))
      else -> trimmed.lowercase()
    }
  }

  private fun generateSaltHex(): String {
    val bytes = ByteArray(16)
    SecureRandom().nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
  }

  private fun hashPassword(password: String, saltHex: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest("$saltHex:$password".toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }

  private fun encryptRememberedSecret(plainText: String): String {
    if (plainText.isEmpty()) return ""
    val keyStoreCipher = runCatching {
      val key = getOrCreateRememberKey()
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE, key)
      val iv = cipher.iv
      val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
      val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
      val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
      "v1_ks:$ivB64:$dataB64"
    }.getOrNull()
    if (keyStoreCipher != null) return keyStoreCipher

    val rawBytes = plainText.toByteArray(Charsets.UTF_8)
    val mask = obfuscationMaskBytes(rawBytes.size)
    val xored = ByteArray(rawBytes.size) { idx -> (rawBytes[idx].toInt() xor mask[idx].toInt()).toByte() }
    return "v1_obf:" + Base64.encodeToString(xored, Base64.NO_WRAP)
  }

  private fun decryptRememberedSecret(encoded: String): String {
    if (encoded.isBlank()) return ""
    return when {
      encoded.startsWith("v1_ks:") -> {
        runCatching {
          val parts = encoded.removePrefix("v1_ks:").split(":", limit = 2)
          if (parts.size != 2) return@runCatching ""
          val iv = Base64.decode(parts[0], Base64.NO_WRAP)
          val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
          val key = getOrCreateRememberKey()
          val cipher = Cipher.getInstance("AES/GCM/NoPadding")
          cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
          String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrDefault("")
      }
      encoded.startsWith("v1_obf:") -> {
        runCatching {
          val decoded = Base64.decode(encoded.removePrefix("v1_obf:"), Base64.NO_WRAP)
          val mask = obfuscationMaskBytes(decoded.size)
          val plain = ByteArray(decoded.size) { idx -> (decoded[idx].toInt() xor mask[idx].toInt()).toByte() }
          String(plain, Charsets.UTF_8)
        }.getOrDefault("")
      }
      else -> ""
    }
  }

  private fun getOrCreateRememberKey(): SecretKey {
    val alias = "parvez_fridge_remember_key_v1"
    val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    val existing = ks.getKey(alias, null) as? SecretKey
    if (existing != null) return existing
    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    keyGenerator.init(
      KeyGenParameterSpec.Builder(
        alias,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    )
    return keyGenerator.generateKey()
  }

  private fun obfuscationMaskBytes(length: Int): ByteArray {
    val seed = "${context.packageName}:parvez_remember_v1".toByteArray(Charsets.UTF_8)
    val digest = MessageDigest.getInstance("SHA-256").digest(seed)
    return ByteArray(length) { idx -> digest[idx % digest.size] }
  }

  private fun accountStorageKey(contactKey: String, role: UserRole): String =
    "${role.name}:${normalizeContactKey(contactKey)}"

  private fun decodeAccountsMap(raw: String?): Map<String, RegisteredAccount> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching {
      val root = JSONObject(raw)
      buildMap {
        val keys = root.keys()
        while (keys.hasNext()) {
          val key = keys.next()
          val obj = root.optJSONObject(key) ?: continue
          val roleStr = obj.optString("role", "")
          val parsedRole = UserRole.entries.firstOrNull { it.name == roleStr }
            ?: if (key.startsWith("${UserRole.SERVICE_PROVIDER.name}:")) UserRole.SERVICE_PROVIDER else UserRole.CUSTOMER
          val rawContactKey = obj.optString("contactKey", key.substringAfter(":"))
          val normalizedKey = normalizeContactKey(rawContactKey)
          val storageKey = accountStorageKey(normalizedKey, parsedRole)
          put(
            storageKey,
            RegisteredAccount(
              contactKey = normalizedKey,
              displayName = obj.optString("displayName", ""),
              phone = obj.optString("phone", ""),
              saltHex = obj.optString("saltHex", ""),
              passwordHashHex = obj.optString("passwordHashHex", ""),
              role = parsedRole,
            ),
          )
        }
      }
    }.getOrDefault(emptyMap())
  }

  private fun encodeAccountsMap(map: Map<String, RegisteredAccount>): String {
    val root = JSONObject()
    map.forEach { (key, account) ->
      root.put(
        key,
        JSONObject().apply {
          put("contactKey", account.contactKey)
          put("displayName", account.displayName)
          put("phone", account.phone)
          put("saltHex", account.saltHex)
          put("passwordHashHex", account.passwordHashHex)
          put("role", account.role.name)
        },
      )
    }
    return root.toString()
  }

  private fun decodeApprovedTechniciansList(raw: String?): List<ApprovedTechnician> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val contactKey = normalizeContactKey(obj.optString("contactKey", ""))
          if (contactKey.isBlank()) continue
          add(
            ApprovedTechnician(
              contactKey = contactKey,
              displayName = obj.optString("displayName", ""),
              rawContact = obj.optString("rawContact", contactKey),
              phoneNumber = obj.optString("phoneNumber", ""),
              photoUrl = obj.optString("photoUrl", ""),
              grantedBy = obj.optString("grantedBy", ParvezServiceCatalog.PROVIDER_EMAIL),
              active = obj.optBoolean("active", true),
              updatedAtMillis = obj.optLong("updatedAtMillis", 0L),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private fun encodeApprovedTechniciansList(list: List<ApprovedTechnician>): String {
    val array = JSONArray()
    list.forEach { entry ->
      array.put(
        JSONObject().apply {
          put("contactKey", entry.contactKey)
          put("displayName", entry.displayName)
          put("rawContact", entry.rawContact)
          put("phoneNumber", entry.phoneNumber)
          put("photoUrl", entry.photoUrl)
          put("grantedBy", entry.grantedBy)
          put("active", entry.active)
          put("updatedAtMillis", entry.updatedAtMillis)
        }
      )
    }
    return array.toString()
  }
}
