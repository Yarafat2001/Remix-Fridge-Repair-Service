package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ApplianceType
import com.example.data.model.FridgeBrand
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.ServiceZone
import com.example.data.model.TimeSlot
import com.example.data.model.UserProfile
import com.example.data.repository.AppPreferencesRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.NewBookingRequest
import com.example.ui.i18n.AppStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BookingDraftState(
  val currentStep: Int = 0,
  val selectedServiceIds: Set<String> = setOf("checkup_diagnosis"),
  val fridgeBrand: FridgeBrand = FridgeBrand.WALTON,
  val applianceType: ApplianceType = ApplianceType.DOUBLE_DOOR,
  val selectedZoneId: String = "gulshan_banani",
  val customZones: List<ServiceZone> = emptyList(),
  val isAddingCustomArea: Boolean = false,
  val customAreaInput: String = "",
  val issueNotes: String = "",
  val attachedPhotoUri: Uri? = null,
  val customerName: String = "",
  val phoneNumber: String = "",
  val addressLine: String = "",
  val liveLocationAddress: String = "",
  val landmarkNote: String = "",
  val customerLat: Double = 23.7925,
  val customerLng: Double = 90.4078,
  val hasPickedMapPin: Boolean = false,
  val hasLiveGpsFix: Boolean = false,
  val outsideBangladeshGpsDetected: Boolean = false,
  val preferredDate: String = defaultDateChoices().first(),
  val timeSlot: TimeSlot = TimeSlot.MORNING,
  val validationError: String? = null,
  val submitError: String? = null,
  val isSubmitting: Boolean = false,
  val createdBookingId: String? = null,
  val syncedProfileName: String = "",
  val syncedProfilePhone: String = "",
  val syncedProfileAddress: String = "",
)

fun defaultDateChoices(): List<String> {
  val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
  return (0..2).map { offset ->
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, offset)
    fmt.format(cal.time)
  }
}

class BookingFlowViewModel(
  private val bookingRepository: BookingRepository,
  private val preferencesRepository: AppPreferencesRepository? = null,
) : ViewModel() {

  private val _state = MutableStateFlow(BookingDraftState())
  val state: StateFlow<BookingDraftState> = _state.asStateFlow()

  init {
    preferencesRepository?.let { repo ->
      viewModelScope.launch {
        repo.customAreasFlow.collect { names ->
          _state.update { current ->
            val zones = names.map { name ->
              val existing = current.customZones.firstOrNull { it.titleEn.equals(name, ignoreCase = true) }
              val resolved = ParvezServiceCatalog.findBangladeshLocationByHint(name)
              ParvezServiceCatalog.buildCustomZone(
                name = name,
                lat = resolved?.first ?: existing?.lat ?: current.customerLat,
                lng = resolved?.second ?: existing?.lng ?: current.customerLng,
              )
            }
            current.copy(customZones = zones)
          }
        }
      }
    }
  }

  fun applySelectedServices(serviceIds: Set<String>) {
    if (serviceIds.isNotEmpty()) {
      _state.update { it.copy(selectedServiceIds = serviceIds, currentStep = 0, validationError = null) }
    }
  }

  fun prefillFromProfile(profile: UserProfile?, fallbackName: String) {
    _state.update { current ->
      val rawProfileName = profile?.displayName?.trim().orEmpty()
      val resolvedName =
        if (rawProfileName.isNotBlank() && rawProfileName != "Customer") {
          rawProfileName
        } else {
          fallbackName.trim()
        }
      val resolvedPhone = profile?.phoneNumber?.trim().orEmpty()
      val resolvedAddress = profile?.defaultAddress?.trim().orEmpty()

      val shouldUpdateName =
        resolvedName.isNotBlank() && (
          current.customerName.isBlank() ||
            current.customerName == "Customer" ||
            current.customerName == current.syncedProfileName ||
            resolvedName != current.syncedProfileName
          )
      val shouldUpdatePhone =
        resolvedPhone.isNotBlank() && (
          current.phoneNumber.isBlank() ||
            current.phoneNumber == current.syncedProfilePhone ||
            resolvedPhone != current.syncedProfilePhone
          )
      val shouldUpdateAddress =
        resolvedAddress.isNotBlank() && (
          current.addressLine.isBlank() ||
            current.addressLine == current.syncedProfileAddress ||
            resolvedAddress != current.syncedProfileAddress
          )

      val hasValidProfileCoords =
        profile != null && ParvezServiceCatalog.isWithinBangladesh(profile.defaultLat, profile.defaultLng)
      current.copy(
        customerName = if (shouldUpdateName) resolvedName else current.customerName,
        phoneNumber = if (shouldUpdatePhone) resolvedPhone else current.phoneNumber,
        addressLine = if (shouldUpdateAddress) resolvedAddress else current.addressLine,
        customerLat = if (!current.hasPickedMapPin && hasValidProfileCoords) profile!!.defaultLat else current.customerLat,
        customerLng = if (!current.hasPickedMapPin && hasValidProfileCoords) profile!!.defaultLng else current.customerLng,
        syncedProfileName = resolvedName.ifBlank { current.syncedProfileName },
        syncedProfilePhone = resolvedPhone.ifBlank { current.syncedProfilePhone },
        syncedProfileAddress = resolvedAddress.ifBlank { current.syncedProfileAddress },
      )
    }
  }

  fun toggleService(serviceId: String) {
    _state.update { current ->
      val updated =
        if (serviceId in current.selectedServiceIds) {
          current.selectedServiceIds - serviceId
        } else {
          if (current.selectedServiceIds.size >= 10) current.selectedServiceIds
          else current.selectedServiceIds + serviceId
        }
      current.copy(selectedServiceIds = updated, validationError = null)
    }
  }

  fun selectAppliance(type: ApplianceType) {
    _state.update { it.copy(applianceType = type) }
  }

  fun selectFridgeBrand(brand: FridgeBrand) {
    _state.update { it.copy(fridgeBrand = brand) }
  }

  fun selectServiceZone(zone: ServiceZone, isBengali: Boolean) {
    _state.update { current ->
      val areaLabel = if (isBengali) zone.titleBn else zone.titleEn
      val safeCoords = ParvezServiceCatalog.sanitizeCustomerLocation(zone.lat, zone.lng, zone.titleEn)
      current.copy(
        selectedZoneId = zone.id,
        isAddingCustomArea = false,
        customerLat = safeCoords.first,
        customerLng = safeCoords.second,
        hasPickedMapPin = true,
        outsideBangladeshGpsDetected = false,
        liveLocationAddress = areaLabel,
        validationError = null,
      )
    }
  }

  fun toggleAddCustomArea(show: Boolean? = null) {
    _state.update { current ->
      val next = show ?: !current.isAddingCustomArea
      current.copy(isAddingCustomArea = next, validationError = null)
    }
  }

  fun updateCustomAreaInput(input: String) {
    _state.update { it.copy(customAreaInput = input.take(60), validationError = null) }
  }

  fun addAndSelectCustomArea(rawName: String, isBengali: Boolean) {
    val cleanName = rawName.trim().take(60)
    if (cleanName.isBlank()) return
    val current = _state.value
    val existingPreset = ParvezServiceCatalog.dhakaZones.firstOrNull {
      it.titleBn.equals(cleanName, ignoreCase = true) || it.titleEn.equals(cleanName, ignoreCase = true)
    }
    if (existingPreset != null) {
      selectServiceZone(existingPreset, isBengali)
      _state.update { it.copy(customAreaInput = "", isAddingCustomArea = false) }
      return
    }

    val resolvedCoords = ParvezServiceCatalog.findBangladeshLocationByHint(cleanName)
      ?: (current.customerLat to current.customerLng)
    val newZone = ParvezServiceCatalog.buildCustomZone(
      name = cleanName,
      lat = resolvedCoords.first,
      lng = resolvedCoords.second,
    )
    _state.update { stateNow ->
      val updatedCustom = listOf(newZone) + stateNow.customZones.filterNot {
        it.titleEn.equals(cleanName, ignoreCase = true)
      }
      stateNow.copy(
        customZones = updatedCustom,
        selectedZoneId = newZone.id,
        isAddingCustomArea = false,
        customAreaInput = "",
        customerLat = newZone.lat,
        customerLng = newZone.lng,
        hasPickedMapPin = true,
        outsideBangladeshGpsDetected = false,
        liveLocationAddress = cleanName,
        validationError = null,
      )
    }
    viewModelScope.launch {
      preferencesRepository?.addCustomArea(cleanName)
    }
  }

  fun updateCustomZoneLocation(areaName: String, lat: Double, lng: Double) {
    if (!ParvezServiceCatalog.isWithinBangladesh(lat, lng)) return
    val cleanName = areaName.trim().take(60)
    if (cleanName.isBlank()) return
    _state.update { current ->
      val updatedCustom = current.customZones.map { zone ->
        if (zone.isCustom && zone.titleEn.equals(cleanName, ignoreCase = true)) {
          zone.copy(lat = lat, lng = lng)
        } else {
          zone
        }
      }
      val isStillSelected = current.selectedZoneId == "custom_$cleanName"
      current.copy(
        customZones = updatedCustom,
        customerLat = if (isStillSelected) lat else current.customerLat,
        customerLng = if (isStillSelected) lng else current.customerLng,
        hasPickedMapPin = if (isStillSelected) true else current.hasPickedMapPin,
        outsideBangladeshGpsDetected = if (isStillSelected) false else current.outsideBangladeshGpsDetected,
      )
    }
  }

  fun removeCustomArea(zone: ServiceZone) {
    if (!zone.isCustom) return
    _state.update { current ->
      val remaining = current.customZones.filterNot { it.id == zone.id }
      val fallbackZone = remaining.firstOrNull() ?: ParvezServiceCatalog.dhakaZones.first()
      val nextSelectedId = if (current.selectedZoneId == zone.id) fallbackZone.id else current.selectedZoneId
      current.copy(
        customZones = remaining,
        selectedZoneId = nextSelectedId,
      )
    }
    viewModelScope.launch {
      preferencesRepository?.removeCustomArea(zone.titleEn)
    }
  }

  fun updateIssueNotes(notes: String) {
    _state.update { it.copy(issueNotes = notes.take(500)) }
  }

  fun updateAttachedPhoto(uri: Uri?) {
    _state.update { it.copy(attachedPhotoUri = uri) }
  }

  fun updateCustomerName(name: String) {
    _state.update { it.copy(customerName = name.take(100), validationError = null) }
  }

  fun updatePhone(phone: String) {
    _state.update { it.copy(phoneNumber = phone.take(30), validationError = null) }
  }

  fun updateAddressLine(address: String) {
    _state.update { it.copy(addressLine = address.take(300), validationError = null) }
  }

  fun updateLandmark(landmark: String) {
    _state.update { it.copy(landmarkNote = landmark.take(250)) }
  }

  fun updateMapLocation(
    lat: Double,
    lng: Double,
    geocodedAddress: String? = null,
    isLiveGps: Boolean = false,
    isBengali: Boolean = true,
  ): Boolean {
    if (!ParvezServiceCatalog.isWithinBangladesh(lat, lng)) {
      _state.update { current ->
        val allZones = current.customZones + ParvezServiceCatalog.dhakaZones
        val activeZone = allZones.firstOrNull { it.id == current.selectedZoneId }
          ?: ParvezServiceCatalog.dhakaZones.first()
        val safeCoords = ParvezServiceCatalog.sanitizeCustomerLocation(
          lat = current.customerLat,
          lng = current.customerLng,
          areaHint = activeZone.titleEn,
        )
        current.copy(
          customerLat = safeCoords.first,
          customerLng = safeCoords.second,
          hasLiveGpsFix = false,
          outsideBangladeshGpsDetected = true,
        )
      }
      return false
    }

    _state.update { current ->
      val allZones = current.customZones + ParvezServiceCatalog.dhakaZones
      val activeZone = allZones.firstOrNull { it.id == current.selectedZoneId }
      val matchedZone =
        if (isLiveGps && !current.isAddingCustomArea && activeZone?.isCustom != true) {
          ParvezServiceCatalog.nearestDhakaZone(lat, lng, maxDistanceKm = 6.0)
        } else {
          null
        }
      val fallbackZoneLabel = matchedZone?.let { if (isBengali) it.titleBn else it.titleEn }
      val nextLiveLocation =
        when {
          !geocodedAddress.isNullOrBlank() -> geocodedAddress.trim().take(300)
          !fallbackZoneLabel.isNullOrBlank() -> fallbackZoneLabel
          else -> current.liveLocationAddress
        }
      current.copy(
        customerLat = lat,
        customerLng = lng,
        selectedZoneId = matchedZone?.id ?: current.selectedZoneId,
        hasPickedMapPin = true,
        hasLiveGpsFix = current.hasLiveGpsFix || isLiveGps,
        outsideBangladeshGpsDetected = false,
        liveLocationAddress = nextLiveLocation,
      )
    }
    return true
  }

  fun updateLiveLocationAddress(address: String) {
    if (address.isNotBlank()) {
      _state.update { it.copy(liveLocationAddress = address.trim().take(300)) }
    }
  }

  fun selectDate(date: String) {
    _state.update { it.copy(preferredDate = date) }
  }

  fun selectTimeSlot(slot: TimeSlot) {
    _state.update { it.copy(timeSlot = slot) }
  }

  fun nextStep(strings: AppStrings, isBengali: Boolean = false) {
    val current = _state.value
    when (current.currentStep) {
      0 -> {
        if (current.selectedServiceIds.isEmpty()) {
          _state.update { it.copy(validationError = strings.validationServiceError) }
          return
        }
        _state.update { it.copy(currentStep = 1, validationError = null) }
      }
      1 -> {
        if (current.isAddingCustomArea && current.customAreaInput.isNotBlank()) {
          addAndSelectCustomArea(current.customAreaInput, isBengali = isBengali)
        }
        val refreshed = _state.value
        if (refreshed.phoneNumber.trim().length < 6) {
          _state.update { it.copy(validationError = strings.validationPhoneError) }
          return
        }
        if (refreshed.addressLine.trim().length < 3) {
          _state.update { it.copy(validationError = strings.validationAddressError) }
          return
        }
        _state.update { it.copy(currentStep = 2, validationError = null) }
      }
    }
  }

  fun previousStep() {
    _state.update { current ->
      if (current.currentStep > 0) {
        current.copy(currentStep = current.currentStep - 1, validationError = null, submitError = null)
      } else {
        current
      }
    }
  }

  fun submitBooking(strings: AppStrings, isBengali: Boolean = false) {
    if (_state.value.isAddingCustomArea && _state.value.customAreaInput.isNotBlank()) {
      addAndSelectCustomArea(_state.value.customAreaInput, isBengali = isBengali)
    }
    val current = _state.value
    val selectedItems = ParvezServiceCatalog.services.filter { it.id in current.selectedServiceIds }
    if (selectedItems.isEmpty()) {
      _state.update { it.copy(validationError = strings.validationServiceError) }
      return
    }
    if (current.phoneNumber.trim().length < 6) {
      _state.update { it.copy(validationError = strings.validationPhoneError) }
      return
    }
    if (current.addressLine.trim().length < 3) {
      _state.update { it.copy(validationError = strings.validationAddressError) }
      return
    }

    val allZones = current.customZones + ParvezServiceCatalog.dhakaZones
    val selectedZone = allZones.firstOrNull { it.id == current.selectedZoneId }
      ?: ParvezServiceCatalog.dhakaZones.first()
    val safeCoords = ParvezServiceCatalog.sanitizeCustomerLocation(
      lat = current.customerLat,
      lng = current.customerLng,
      areaHint = selectedZone.titleEn,
    )
    val cleanUserNotes = current.issueNotes.trim().take(500)
    val distanceKm = ParvezServiceCatalog.haversineKm(
      ParvezServiceCatalog.HUB_LAT,
      ParvezServiceCatalog.HUB_LNG,
      safeCoords.first,
      safeCoords.second,
    )
    val distanceEta = ParvezServiceCatalog.estimateDhakaTravelMinutes(distanceKm)
    val computedEta =
      if (current.timeSlot == TimeSlot.URGENT) {
        minOf(selectedZone.etaMinutes, distanceEta).coerceAtMost(35L)
      } else {
        distanceEta
      }

    viewModelScope.launch {
      _state.update { it.copy(isSubmitting = true, submitError = null, validationError = null) }
      val result =
        bookingRepository.createBooking(
          NewBookingRequest(
            selectedServices = selectedItems,
            applianceType = current.applianceType,
            fridgeBrand = current.fridgeBrand.displayName,
            serviceArea = selectedZone.titleEn,
            customerName = current.customerName.ifBlank { "Customer" },
            phoneNumber = current.phoneNumber,
            addressLine = current.addressLine,
            landmarkNote = current.landmarkNote,
            customerLat = safeCoords.first,
            customerLng = safeCoords.second,
            preferredDate = current.preferredDate,
            timeSlot = current.timeSlot,
            issueNotes = cleanUserNotes,
            etaMinutes = computedEta,
          )
        )
      result.fold(
        onSuccess = { newId ->
          _state.update {
            it.copy(
              isSubmitting = false,
              createdBookingId = newId,
              currentStep = 0,
              issueNotes = "",
              isAddingCustomArea = false,
              customAreaInput = "",
              attachedPhotoUri = null,
            )
          }
        },
        onFailure = { error ->
          _state.update {
            it.copy(
              isSubmitting = false,
              submitError = error.localizedMessage ?: "Failed to create booking",
            )
          }
        },
      )
    }
  }

  fun consumeCreatedBooking() {
    _state.update { it.copy(createdBookingId = null) }
  }
}
