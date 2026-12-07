package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutGoogle
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.repository.AppPreferencesRepository
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.TechnicianAvatarPhoto
import com.example.ui.components.dialPhoneNumber
import com.example.ui.components.encodePickedTechnicianPhotoToDataUrl
import com.example.ui.components.openWhatsAppChat
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.appColors
import com.example.ui.viewmodel.TechnicianViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun TechnicianProfileScreen(
  viewModel: TechnicianViewModel,
  isLocalPinSession: Boolean,
  isPrimaryTechnician: Boolean = true,
  providerDisplayName: String = "",
  providerEmailOrPhone: String,
  language: AppLanguage,
  strings: AppStrings,
  onToggleLanguage: () -> Unit,
  onSignedOut: () -> Unit,
  onNavigateBack: () -> Unit = {},
) {
  BackHandler(onBack = onNavigateBack)

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val colors = appColors()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val prefsRepo = remember(context) { AppPreferencesRepository(context.applicationContext) }

  val isBusy by viewModel.isActionBusy.collectAsStateWithLifecycle()
  val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
  val approvedTechnicians by viewModel.approvedTechnicians.collectAsStateWithLifecycle()
  val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
  val accessMessage by viewModel.accessMessage.collectAsStateWithLifecycle()
  val accessError by viewModel.accessError.collectAsStateWithLifecycle()
  val allOrders: List<RepairBooking> = (ordersState as? UiState.Success)?.data.orEmpty()

  var techAccessName by remember { mutableStateOf("") }
  var techAccessContact by remember { mutableStateOf("") }
  var techAccessPhone by remember { mutableStateOf("") }
  var techAccessPhotoUrl by remember { mutableStateOf("") }
  var techAccessLocalError by remember { mutableStateOf<String?>(null) }

  val ownApprovedEntry = remember(approvedTechnicians, providerEmailOrPhone, isPrimaryTechnician) {
    if (isPrimaryTechnician) null
    else {
      val key = ParvezServiceCatalog.normalizePhoneKey(providerEmailOrPhone)
      approvedTechnicians.firstOrNull { it.contactKey == key }
    }
  }
  val ownPhotoUrl = remember(ownApprovedEntry, isPrimaryTechnician) {
    if (isPrimaryTechnician) ""
    else {
      ownApprovedEntry?.photoUrl.orEmpty()
        .ifBlank { Firebase.auth.currentUser?.photoUrl?.toString().orEmpty() }
    }
  }

  val ownerPhotoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val encoded = encodePickedTechnicianPhotoToDataUrl(context, uri)
        if (!encoded.isNullOrBlank()) {
          techAccessPhotoUrl = encoded
        }
      }
    }
  }

  val ownPhotoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val encoded = encodePickedTechnicianPhotoToDataUrl(context, uri)
        if (!encoded.isNullOrBlank()) {
          viewModel.updateOwnTechnicianPhoto(
            photoUrl = encoded,
            successMessage = strings.techAccessPhotoAddedLabel,
          )
        }
      }
    }
  }

  var newPin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }
  var localError by remember { mutableStateOf<String?>(null) }
  var isSigningOut by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onNavigateBack,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("tech_profile_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = strings.backBtn,
        )
      }
      Text(
        text = if (isPrimaryTechnician) strings.techProfileTitle else strings.techCustomProfileTitle,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {

    val resolvedProfileName =
      if (isPrimaryTechnician) {
        if (language == AppLanguage.BN) {
          ParvezServiceCatalog.TECHNICIAN_NAME_BN
        } else {
          ParvezServiceCatalog.TECHNICIAN_NAME_EN
        }
      } else {
        providerDisplayName.trim().ifBlank { strings.serviceTechnicianRole }
      }

    Card(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("tech_profile_header_card"),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (isPrimaryTechnician) {
          Image(
            painter = painterResource(id = R.drawable.technician_parvez),
            contentDescription = resolvedProfileName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(60.dp).clip(CircleShape),
          )
        } else {
          TechnicianAvatarPhoto(
            photoUrl = ownPhotoUrl,
            contentDescription = resolvedProfileName,
            size = 60.dp,
            modifier = Modifier.testTag("tech_custom_avatar_icon"),
          )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = resolvedProfileName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            if (isPrimaryTechnician) {
              Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          Text(
            text = strings.serviceTechnicianRole,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
          if (providerEmailOrPhone.isNotBlank() && (!isPrimaryTechnician || providerEmailOrPhone.contains("@"))) {
            Text(
              text = providerEmailOrPhone,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    if (isPrimaryTechnician) {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("tech_profile_contact_address_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = strings.workshopContactTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Call,
              contentDescription = strings.contactLabel,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "${strings.contactLabel}: ${ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY}",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Row(verticalAlignment = Alignment.Top) {
            Icon(
              imageVector = Icons.Filled.LocationOn,
              contentDescription = strings.workshopAddressLabel,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp).padding(top = 2.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "${strings.workshopAddressLabel}: ${
                if (language == AppLanguage.BN) ParvezServiceCatalog.SHOP_ADDRESS_BN else ParvezServiceCatalog.SHOP_ADDRESS_EN
              }",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { dialPhoneNumber(context, ParvezServiceCatalog.TECHNICIAN_PHONE) },
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("tech_profile_call_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(imageVector = Icons.Filled.Call, contentDescription = strings.callTechnician, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = strings.callTechnician, style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
              onClick = {
                openWhatsAppChat(
                  context = context,
                  phone = ParvezServiceCatalog.TECHNICIAN_WHATSAPP_NUMBER,
                  message = strings.whatsappGreeting,
                )
              },
              colors = ButtonDefaults.outlinedButtonColors(
                containerColor = colors.successBg,
                contentColor = colors.successFg,
              ),
              border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.4f)),
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("tech_profile_whatsapp_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(imageVector = Icons.AutoMirrored.Filled.Chat, contentDescription = strings.whatsappLabel, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = strings.whatsappLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    } else {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .semantics(mergeDescendants = true) {}
          .testTag("tech_custom_provider_info_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = strings.techAccountInfoTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${strings.techAccountNameLabel}: $resolvedProfileName",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
          if (providerEmailOrPhone.isNotBlank()) {
            Text(
              text = "${strings.techAccountContactLabel}: $providerEmailOrPhone",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Medium,
            )
          }
          Text(
            text = strings.techAccountRoleNotice,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (!actionMessage.isNullOrBlank()) {
            Text(
              text = actionMessage!!,
              style = MaterialTheme.typography.bodySmall,
              color = colors.successFg,
              fontWeight = FontWeight.SemiBold,
            )
          }
          OutlinedButton(
            onClick = {
              ownPhotoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            enabled = !isBusy,
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_custom_photo_picker_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.AddAPhoto,
              contentDescription = strings.techUpdateOwnPhotoBtn,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = strings.techUpdateOwnPhotoBtn, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = strings.languageSettingLabel,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.weight(1f),
        )
        LanguageTogglePill(language = language, onToggle = onToggleLanguage)
      }
    }

    if (isLocalPinSession && isPrimaryTechnician) {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = {
              localError = null
              onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                  val signedEmail = Firebase.auth.currentUser?.email
                  if (ParvezServiceCatalog.isAuthorizedProviderEmail(signedEmail)) {
                    scope.launch {
                      prefsRepo.clearOtpSession()
                      prefsRepo.setGoogleProviderMode(true)
                    }
                  } else {
                    signOutGoogle(credentialManager, scope) {
                      localError = strings.providerUnauthorizedEmailError
                    }
                  }
                },
                onAuthError = { msg -> localError = msg },
              )
            },
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_sync_google_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(imageVector = Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = strings.techSyncGoogleBtn, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    if (isPrimaryTechnician) {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("tech_access_management_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.PersonAdd,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = strings.techAccessTitle,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
          Text(
            text = strings.techAccessSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          OutlinedTextField(
            value = techAccessName,
            onValueChange = {
              techAccessName = it
              techAccessLocalError = null
              viewModel.clearAccessFeedback()
            },
            label = { Text(strings.techAccessNameLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("tech_access_name_input"),
            shape = RoundedCornerShape(14.dp),
          )

          OutlinedTextField(
            value = techAccessContact,
            onValueChange = {
              techAccessContact = it
              techAccessLocalError = null
              viewModel.clearAccessFeedback()
            },
            label = { Text(strings.techAccessContactLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("tech_access_contact_input"),
            shape = RoundedCornerShape(14.dp),
          )

          if (techAccessContact.contains("@")) {
            OutlinedTextField(
              value = techAccessPhone,
              onValueChange = {
                techAccessPhone = it.take(30)
                techAccessLocalError = null
                viewModel.clearAccessFeedback()
              },
              label = { Text(strings.techAccessPhoneOptionalLabel) },
              placeholder = { Text(strings.phonePlaceholder) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("tech_access_phone_input"),
              shape = RoundedCornerShape(14.dp),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (techAccessPhotoUrl.isNotBlank()) {
              TechnicianAvatarPhoto(
                photoUrl = techAccessPhotoUrl,
                contentDescription = strings.techAccessPhotoAddedLabel,
                size = 44.dp,
                modifier = Modifier.testTag("tech_access_photo_preview"),
              )
            }
            OutlinedButton(
              onClick = {
                ownerPhotoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              enabled = !isBusy,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("tech_access_photo_picker_btn"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.AddAPhoto,
                contentDescription = strings.techAccessPhotoOptionalLabel,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (techAccessPhotoUrl.isNotBlank()) strings.techAccessPhotoAddedLabel else strings.techAccessPhotoOptionalLabel,
                style = MaterialTheme.typography.labelMedium,
              )
            }
            if (techAccessPhotoUrl.isNotBlank()) {
              IconButton(
                onClick = { techAccessPhotoUrl = "" },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("tech_access_photo_clear_btn"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = strings.removePhotoLabel,
                )
              }
            }
          }

          val combinedAccessError = techAccessLocalError ?: accessError
          if (!combinedAccessError.isNullOrBlank()) {
            Text(
              text = combinedAccessError,
              style = MaterialTheme.typography.bodySmall,
              color = colors.dangerFg,
              fontWeight = FontWeight.SemiBold,
            )
          } else if (!accessMessage.isNullOrBlank()) {
            Text(
              text = accessMessage!!,
              style = MaterialTheme.typography.bodySmall,
              color = colors.successFg,
              fontWeight = FontWeight.SemiBold,
            )
          }

          Button(
            onClick = {
              val cleanContact = techAccessContact.trim()
              if (!isValidTechAccessContact(cleanContact)) {
                techAccessLocalError = strings.techAccessInvalidContactError
              } else {
                techAccessLocalError = null
                viewModel.grantTechnicianAccess(
                  displayName = techAccessName,
                  rawContact = cleanContact,
                  phoneNumber = if (cleanContact.contains("@")) techAccessPhone.trim() else "",
                  photoUrl = techAccessPhotoUrl,
                  successMessage = strings.techAccessGrantedMsg,
                  primaryAlreadyMessage = strings.techAccessPrimaryAlreadyMsg,
                ) {
                  techAccessName = ""
                  techAccessContact = ""
                  techAccessPhone = ""
                  techAccessPhotoUrl = ""
                }
              }
            },
            enabled = !isBusy,
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_grant_access_btn"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.PersonAdd,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = strings.techGrantAccessBtn, style = MaterialTheme.typography.labelLarge)
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

          if (approvedTechnicians.isEmpty()) {
            Text(
              text = strings.techAccessEmptyMsg,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.testTag("tech_access_empty_msg"),
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              approvedTechnicians.forEach { tech ->
                Surface(
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tech_approved_item_${tech.contactKey}"),
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    TechnicianAvatarPhoto(
                      photoUrl = tech.photoUrl,
                      contentDescription = tech.displayName.ifBlank { tech.rawContact },
                      size = 40.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = tech.displayName.ifBlank { tech.rawContact },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                      )
                      Text(
                        text = tech.rawContact.ifBlank { tech.contactKey },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                      val resolvedPhone = tech.resolvedPhoneNumber()
                      if (resolvedPhone.isNotBlank() && resolvedPhone != tech.rawContact) {
                        Text(
                          text = resolvedPhone,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      val techAliases = setOf(
                        ParvezServiceCatalog.normalizePhoneKey(tech.contactKey),
                        ParvezServiceCatalog.normalizePhoneKey(tech.rawContact),
                        ParvezServiceCatalog.normalizePhoneKey(resolvedPhone),
                      ).filter { it.isNotBlank() }.toSet()
                      val techOrders = allOrders.filter { order ->
                        val claimedKey = ParvezServiceCatalog.normalizePhoneKey(order.assignedTechnicianKey)
                        val phoneKey = ParvezServiceCatalog.normalizePhoneKey(order.technicianPhone)
                        claimedKey in techAliases || (!order.isAssignedToPrimary() && phoneKey in techAliases)
                      }
                      val activeCount = techOrders.count {
                        it.status == BookingStatus.CONFIRMED.name ||
                          it.status == BookingStatus.ON_THE_WAY.name ||
                          it.status == BookingStatus.IN_PROGRESS.name
                      }
                      val completedCount = techOrders.count { it.status == BookingStatus.COMPLETED.name }
                      Text(
                        text = "${strings.techAdminActiveCountLabel}: $activeCount • ${strings.techAdminCompletedCountLabel}: $completedCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeCount > 0) colors.successFg else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("tech_approved_counts_${tech.contactKey}"),
                      )
                    }
                    IconButton(
                      onClick = {
                        techAccessLocalError = null
                        viewModel.revokeTechnicianAccess(
                          contactKey = tech.contactKey,
                          successMessage = strings.techAccessRevokedMsg,
                        )
                      },
                      enabled = !isBusy,
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tech_revoke_access_${tech.contactKey}"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = strings.techRevokeAccessBtn,
                        tint = colors.dangerFg,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = strings.techChangePinTitle,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }

          OutlinedTextField(
            value = newPin,
            onValueChange = { input ->
              newPin = input.filter { it.isDigit() }.take(6)
              localError = null
              viewModel.clearActionMessage()
            },
            label = { Text(strings.techNewPinLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("tech_new_pin_input"),
            shape = RoundedCornerShape(14.dp),
          )

          OutlinedTextField(
            value = confirmPin,
            onValueChange = { input ->
              confirmPin = input.filter { it.isDigit() }.take(6)
              localError = null
              viewModel.clearActionMessage()
            },
            label = { Text(strings.techConfirmPinLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("tech_confirm_pin_input"),
            shape = RoundedCornerShape(14.dp),
          )

          if (!localError.isNullOrBlank()) {
            Text(
              text = localError!!,
              style = MaterialTheme.typography.bodySmall,
              color = colors.dangerFg,
              fontWeight = FontWeight.SemiBold,
            )
          } else if (!actionMessage.isNullOrBlank()) {
            Text(
              text = actionMessage!!,
              style = MaterialTheme.typography.bodySmall,
              color = colors.successFg,
              fontWeight = FontWeight.SemiBold,
            )
          }

          Button(
            onClick = {
              when {
                newPin.length != 6 || !newPin.all { it.isDigit() } -> {
                  localError = strings.techPinFormatError
                }
                newPin != confirmPin -> {
                  localError = strings.techPinMismatchError
                }
                else -> {
                  localError = null
                  viewModel.updateProviderPin(
                    newPin = newPin,
                    successMessage = strings.techPinUpdatedMsg,
                  ) {
                    newPin = ""
                    confirmPin = ""
                  }
                }
              }
            },
            enabled = !isBusy,
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_save_pin_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Text(text = strings.techSavePinBtn, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    OutlinedButton(
      onClick = {
        if (!isSigningOut) {
          isSigningOut = true
          signOutGoogle(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = {
              isSigningOut = false
              onSignedOut()
            },
          )
        }
      },
      enabled = !isSigningOut,
      colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerFg),
      border = BorderStroke(1.dp, colors.dangerFg.copy(alpha = 0.5f)),
      modifier = Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .testTag("tech_sign_out_button"),
      shape = RoundedCornerShape(14.dp),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.Logout,
        contentDescription = strings.signOutBtn,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(text = strings.signOutBtn, style = MaterialTheme.typography.labelLarge)
    }

    Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

private fun isValidTechAccessContact(raw: String): Boolean {
  val trimmed = raw.trim()
  if (trimmed.isEmpty()) return false
  val isEmail = Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
  val compactPhone = trimmed.replace(Regex("[\\s\\-()]"), "")
  val isBdPhone =
    Regex("^01[3-9]\\d{8}$").matches(compactPhone) ||
      Regex("^\\+?8801[3-9]\\d{8}$").matches(compactPhone)
  return isEmail || isBdPhone
}
