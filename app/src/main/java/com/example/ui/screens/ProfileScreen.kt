package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.signOutGoogle
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.UserProfile
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.dialPhoneNumber
import com.example.ui.components.openWhatsAppChat
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.appColors
import com.example.ui.viewmodel.BookingsViewModel
import com.example.ui.viewmodel.UiState

@Composable
fun ProfileScreen(
  viewModel: BookingsViewModel,
  userEmail: String,
  userDisplayName: String,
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

  val profileState by viewModel.profileState.collectAsStateWithLifecycle()
  val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
  val isBusy by viewModel.isActionBusy.collectAsStateWithLifecycle()

  val loadedProfile: UserProfile? = (profileState as? UiState.Success)?.data
  var name by remember { mutableStateOf(userDisplayName) }
  var phone by remember { mutableStateOf("") }
  var address by remember { mutableStateOf("") }
  var initialized by remember { mutableStateOf(false) }
  var isSigningOut by remember { mutableStateOf(false) }

  LaunchedEffect(loadedProfile) {
    if (loadedProfile != null && !initialized) {
      name = loadedProfile.displayName.ifBlank { userDisplayName }
      phone = loadedProfile.phoneNumber
      address = loadedProfile.defaultAddress
      initialized = true
    }
  }

  Column(
    modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onNavigateBack,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("profile_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = strings.backBtn,
        )
      }
      Text(
        text = strings.profileTitle,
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

    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(56.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Person,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(28.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = name.ifBlank { "Customer" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          val headerContact = userEmail.ifBlank { phone }
          if (headerContact.isNotBlank()) {
            Text(
              text = headerContact,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
        Text(
          text = strings.savedContactSection,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )

        OutlinedTextField(
          value = name,
          onValueChange = { name = it.take(100) },
          label = { Text(strings.customerNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
        )

        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it.take(30) },
          label = { Text(strings.phoneLabel) },
          placeholder = { Text(strings.phonePlaceholder) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
        )

        OutlinedTextField(
          value = address,
          onValueChange = { address = it.take(300) },
          label = { Text(strings.addressLabel) },
          minLines = 2,
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
        )

        if (!actionMessage.isNullOrBlank()) {
          Text(
            text = actionMessage!!,
            style = MaterialTheme.typography.bodySmall,
            color = colors.successFg,
            fontWeight = FontWeight.SemiBold,
          )
        }

        Button(
          onClick = {
            viewModel.clearActionMessage()
            viewModel.updateProfile(
              displayName = name,
              phoneNumber = phone,
              defaultAddress = address,
              defaultLat = loadedProfile?.defaultLat ?: ParvezServiceCatalog.DEFAULT_CUSTOMER_LAT,
              defaultLng = loadedProfile?.defaultLng ?: ParvezServiceCatalog.DEFAULT_CUSTOMER_LNG,
              successMessage = strings.profileSavedMsg,
            )
          },
          enabled = !isBusy,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_profile_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Text(text = strings.saveProfileBtn, style = MaterialTheme.typography.labelLarge)
        }
      }
    }

    Card(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("profile_direct_support_card"),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = strings.directSupportTitle,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Call,
            contentDescription = strings.contactLabel,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${strings.contactLabel}: ${ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Row(verticalAlignment = Alignment.Top) {
          Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = strings.workshopAddressLabel,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(17.dp).padding(top = 2.dp),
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
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("profile_call_support_button"),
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
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("profile_whatsapp_support_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(imageVector = Icons.AutoMirrored.Filled.Chat, contentDescription = strings.whatsappLabel, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = strings.whatsappLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(imageVector = Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = strings.servicePolicyTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
        }
        Text(
          text = strings.servicePolicyBody,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
      modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("sign_out_button"),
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
