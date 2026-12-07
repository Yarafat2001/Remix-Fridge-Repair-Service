package com.example.ui.screens

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutGoogle
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.UserRole
import com.example.data.repository.AppPreferencesRepository
import com.example.data.repository.ApprovedTechnicianRepository
import com.example.data.repository.LoginValidationResult
import com.example.data.repository.RememberedCredentials
import com.example.ui.components.ConnectedOtpDigitRow
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.NeumorphicAuthBackground
import com.example.ui.components.NeumorphicAuthCard
import com.example.ui.components.NeumorphicBadgeIcon
import com.example.ui.components.NeumorphicPrimaryButton
import com.example.ui.components.NeumorphicRoundActionButton
import com.example.ui.components.NeumorphicTextField
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.FrostCobalt
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessEmerald
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class AuthStep {
  LOGIN,
  CREATE_ACCOUNT,
  FORGOT_PASSWORD,
  OTP_VERIFY,
  RESET_PASSWORD,
}

private enum class OtpPurpose {
  LOGIN,
  CREATE_ACCOUNT,
  RESET_PASSWORD,
}

private const val OTP_RESEND_SECONDS = 30

@Composable
fun AuthScreen(
  language: AppLanguage,
  strings: AppStrings,
  onToggleLanguage: () -> Unit,
  onAuthSuccess: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val prefsRepo = remember(context) { AppPreferencesRepository(context.applicationContext) }
  val approvedTechRepo = remember(context, prefsRepo) {
    val db = runCatching {
      val dbId = context.applicationContext.getString(R.string.firestore_database_id)
      FirebaseFirestore.getInstance(dbId)
    }.getOrNull()
    ApprovedTechnicianRepository(db = db, preferencesRepository = prefsRepo)
  }

  val savedRemembered by prefsRepo.rememberedCredentialsFlow.collectAsStateWithLifecycle(initialValue = null)

  var selectedRole by rememberSaveable { mutableStateOf(UserRole.CUSTOMER) }
  var currentStep by rememberSaveable { mutableStateOf(AuthStep.LOGIN) }
  var otpPurpose by rememberSaveable { mutableStateOf(OtpPurpose.LOGIN) }
  var otpTargetRole by rememberSaveable { mutableStateOf(UserRole.CUSTOMER) }

  var loginContact by rememberSaveable { mutableStateOf("") }
  var loginPassword by rememberSaveable { mutableStateOf("") }
  var loginPasswordVisible by rememberSaveable { mutableStateOf(false) }
  var rememberMe by rememberSaveable { mutableStateOf(false) }
  var rememberedPrefilled by rememberSaveable { mutableStateOf(false) }

  var forgotContact by rememberSaveable { mutableStateOf("") }

  var fullName by rememberSaveable { mutableStateOf("") }
  var signupContact by rememberSaveable { mutableStateOf("") }
  var signupPassword by rememberSaveable { mutableStateOf("") }
  var signupConfirmPassword by rememberSaveable { mutableStateOf("") }
  var signupPasswordVisible by rememberSaveable { mutableStateOf(false) }
  var signupConfirmVisible by rememberSaveable { mutableStateOf(false) }
  var signupRememberMe by rememberSaveable { mutableStateOf(false) }

  var resetNewPassword by rememberSaveable { mutableStateOf("") }
  var resetConfirmPassword by rememberSaveable { mutableStateOf("") }
  var resetPasswordVisible by rememberSaveable { mutableStateOf(false) }
  var resetConfirmVisible by rememberSaveable { mutableStateOf(false) }

  var pendingName by rememberSaveable { mutableStateOf("") }
  var pendingPhone by rememberSaveable { mutableStateOf("") }
  var pendingPassword by rememberSaveable { mutableStateOf("") }
  var pendingRememberMe by rememberSaveable { mutableStateOf(false) }
  var otpTargetContact by rememberSaveable { mutableStateOf("") }
  var generatedOtp by rememberSaveable { mutableStateOf("") }
  var otpInput by rememberSaveable { mutableStateOf("") }
  var resendSeconds by rememberSaveable { mutableIntStateOf(0) }
  var otpVerifiedBanner by rememberSaveable { mutableStateOf(false) }

  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(savedRemembered) {
    val remembered = savedRemembered ?: return@LaunchedEffect
    if (!rememberedPrefilled && remembered.rememberMe && remembered.contact.isNotBlank()) {
      selectedRole = remembered.role
      rememberMe = true
      loginContact = remembered.contact
      if (remembered.password.isNotBlank()) {
        loginPassword = remembered.password
      }
      rememberedPrefilled = true
    }
  }

  LaunchedEffect(currentStep, resendSeconds) {
    if (currentStep == AuthStep.OTP_VERIFY && resendSeconds > 0) {
      delay(1000L)
      resendSeconds -= 1
    }
  }

  BackHandler(enabled = currentStep != AuthStep.LOGIN) {
    errorMessage = null
    otpVerifiedBanner = false
    pendingPassword = ""
    currentStep = AuthStep.LOGIN
  }

  fun launchOtpStep(
    contact: String,
    nameForProfile: String,
    passwordForSignup: String,
    purpose: OtpPurpose,
    roleForOtp: UserRole = selectedRole,
    rememberAccount: Boolean = rememberMe,
  ) {
    val cleanContact = contact.trim()
    val normalizedPhone = normalizeBdPhone(cleanContact)
    otpTargetContact = normalizedPhone ?: cleanContact
    otpTargetRole = roleForOtp
    pendingName = nameForProfile.trim()
    pendingPhone = normalizedPhone.orEmpty()
    pendingPassword = passwordForSignup
    pendingRememberMe = rememberAccount
    otpPurpose = purpose
    generatedOtp = generateFourDigitOtp()
    otpInput = ""
    otpVerifiedBanner = false
    resendSeconds = OTP_RESEND_SECONDS
    errorMessage = null
    currentStep = AuthStep.OTP_VERIFY
  }

  fun triggerGoogleSignIn(roleForSignIn: UserRole = selectedRole) {
    errorMessage = null
    isLoading = true
    onGoogleSignInClicked(
      context = context,
      credentialManager = credentialManager,
      scope = scope,
      onAuthSuccess = {
        val signedEmail = Firebase.auth.currentUser?.email
        if (roleForSignIn == UserRole.SERVICE_PROVIDER) {
          scope.launch {
            val authorized = approvedTechRepo.isGoogleEmailAuthorizedInCloudOrLocal(signedEmail)
            if (authorized) {
              prefsRepo.clearOtpSession()
              prefsRepo.setGoogleProviderMode(true)
              isLoading = false
              onAuthSuccess()
            } else {
              signOutGoogle(credentialManager, scope) {
                isLoading = false
                errorMessage = strings.providerUnauthorizedEmailError
              }
            }
          }
        } else {
          scope.launch {
            prefsRepo.setGoogleProviderMode(false)
            isLoading = false
            onAuthSuccess()
          }
        }
      },
      onAuthError = { msg ->
        isLoading = false
        errorMessage = msg
      },
      onAuthCancelled = {
        isLoading = false
      },
    )
  }

  fun submitOtpVerification() {
    if (otpInput.length < 4 || otpInput != generatedOtp) {
      errorMessage = strings.authInvalidOtpError
      return
    }
    errorMessage = null
    if (otpPurpose == OtpPurpose.RESET_PASSWORD) {
      resetNewPassword = ""
      resetConfirmPassword = ""
      otpVerifiedBanner = false
      currentStep = AuthStep.RESET_PASSWORD
      return
    }

    otpVerifiedBanner = true
    isLoading = true
    scope.launch {
      if (otpTargetRole == UserRole.SERVICE_PROVIDER && !prefsRepo.isTechnicianAuthorized(otpTargetContact)) {
        isLoading = false
        otpVerifiedBanner = false
        errorMessage = strings.providerUnauthorizedAccessError
        return@launch
      }
      if (otpPurpose == OtpPurpose.CREATE_ACCOUNT) {
        prefsRepo.registerAccount(
          name = pendingName,
          contact = otpTargetContact,
          phone = pendingPhone,
          password = pendingPassword,
          role = otpTargetRole,
        )
        prefsRepo.saveRememberedLogin(
          rememberMe = pendingRememberMe,
          email = otpTargetContact,
          password = pendingPassword,
          role = otpTargetRole,
        )
        pendingPassword = ""
      }
      prefsRepo.saveOtpSession(
        name = pendingName,
        contact = otpTargetContact,
        phone = pendingPhone,
        role = otpTargetRole,
      )
      isLoading = false
      onAuthSuccess()
    }
  }

  NeumorphicAuthBackground(
    modifier = Modifier
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .imePadding(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 14.dp)
        .widthIn(max = 460.dp)
        .align(Alignment.TopCenter),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.size(38.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.brand_logo),
              contentDescription = strings.brandName,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
          }
          Column {
            Text(
              text = strings.brandName,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = strings.brandTagline,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Spacer(modifier = Modifier.width(8.dp))
        LanguageTogglePill(language = language, onToggle = onToggleLanguage)
      }

      Spacer(modifier = Modifier.height(22.dp))

      AnimatedContent(
        targetState = currentStep,
        label = "auth_step_transition",
      ) { step ->
        when (step) {
          AuthStep.LOGIN -> {
            val isProviderRole = selectedRole == UserRole.SERVICE_PROVIDER
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              NeumorphicAuthCard {
                RoleSelectorRow(
                  selectedRole = selectedRole,
                  customerLabel = strings.roleCustomerLabel,
                  providerLabel = strings.roleProviderLabel,
                  onSelectRole = { nextRole ->
                    if (selectedRole != nextRole) {
                      selectedRole = nextRole
                      errorMessage = null
                    }
                  },
                )

                Spacer(modifier = Modifier.height(16.dp))

                NeumorphicBadgeIcon(
                  icon = if (isProviderRole) Icons.Filled.Build else Icons.Filled.Lock,
                  contentDescription = if (isProviderRole) strings.providerLoginTitle else strings.authWelcomeHeading,
                  shape = CircleShape,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                  text = if (isProviderRole) strings.providerLoginTitle else strings.authWelcomeHeading,
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = if (isProviderRole) strings.providerLoginSubtitle else strings.authLoginSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(20.dp))

                NeumorphicTextField(
                  value = loginContact,
                  onValueChange = {
                    loginContact = it
                    errorMessage = null
                  },
                  placeholder = if (isProviderRole) strings.providerContactLabel else strings.authEmailOrPhoneLabel,
                  keyboardType = KeyboardType.Email,
                  imeAction = ImeAction.Next,
                  modifier = Modifier.testTag("login_contact_input"),
                )

                Spacer(modifier = Modifier.height(14.dp))

                NeumorphicTextField(
                  value = loginPassword,
                  onValueChange = {
                    loginPassword = it
                    errorMessage = null
                  },
                  placeholder = if (isProviderRole) strings.providerPinLabel else strings.authPasswordLabel,
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Done,
                  isPassword = true,
                  passwordVisible = loginPasswordVisible,
                  onTogglePasswordVisibility = { loginPasswordVisible = !loginPasswordVisible },
                  togglePasswordDescription = strings.authTogglePasswordDesc,
                  modifier = Modifier.testTag("login_password_input"),
                )

                if (isProviderRole) {
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = strings.providerPinHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = FrostCobalt,
                    textAlign = TextAlign.Center,
                  )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .clickable {
                        val next = !rememberMe
                        rememberMe = next
                        if (!next) {
                          scope.launch { prefsRepo.saveRememberedLogin(false, "", "") }
                        }
                      }
                      .padding(end = 6.dp)
                      .testTag("remember_me_row"),
                  ) {
                    Checkbox(
                      checked = rememberMe,
                      onCheckedChange = { checked ->
                        rememberMe = checked
                        if (!checked) {
                          scope.launch { prefsRepo.saveRememberedLogin(false, "", "") }
                        }
                      },
                      colors = CheckboxDefaults.colors(checkedColor = FrostCobalt),
                    )
                    Text(
                      text = strings.authRememberMe,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }

                  Box(
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(8.dp))
                      .clickable {
                        errorMessage = null
                        forgotContact = loginContact.trim()
                        otpTargetRole = selectedRole
                        currentStep = AuthStep.FORGOT_PASSWORD
                      }
                      .padding(horizontal = 6.dp)
                      .testTag("forgot_password_btn"),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = strings.authForgotPassword,
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.Medium,
                      color = FrostCobalt,
                    )
                  }
                }

                AuthErrorBanner(errorMessage = errorMessage)

                Spacer(modifier = Modifier.height(8.dp))

                NeumorphicPrimaryButton(
                  text = if (isProviderRole) strings.providerLoginBtn else strings.authLoginBtn,
                  enabled = !isLoading,
                  modifier = Modifier.testTag("login_submit_btn"),
                  onClick = {
                    val trimmedContact = loginContact.trim()
                    if (isProviderRole) {
                      when {
                        !isValidEmailOrBdPhone(trimmedContact) -> {
                          errorMessage = strings.authInvalidEmailError
                        }
                        loginPassword.trim().length < 6 -> {
                          errorMessage = strings.providerPinLengthError
                        }
                        else -> {
                          isLoading = true
                          scope.launch {
                            val canonicalContact = normalizeBdPhone(trimmedContact) ?: trimmedContact
                            val authorizedTech = prefsRepo.isTechnicianAuthorized(trimmedContact)
                            if (!authorizedTech) {
                              isLoading = false
                              errorMessage = strings.providerUnauthorizedAccessError
                              return@launch
                            }

                            if (ParvezServiceCatalog.isPrimaryProviderContact(trimmedContact)) {
                              val pinOk = prefsRepo.verifyProviderLogin(trimmedContact, loginPassword.trim())
                              if (pinOk) {
                                prefsRepo.saveRememberedLogin(
                                  rememberMe = rememberMe,
                                  email = canonicalContact,
                                  password = loginPassword.trim(),
                                  role = UserRole.SERVICE_PROVIDER,
                                )
                                prefsRepo.saveOtpSession(
                                  name = ParvezServiceCatalog.TECHNICIAN_NAME_EN,
                                  contact = canonicalContact,
                                  phone = if ("@" !in canonicalContact) canonicalContact else ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY,
                                  role = UserRole.SERVICE_PROVIDER,
                                )
                                isLoading = false
                                onAuthSuccess()
                              } else {
                                isLoading = false
                                errorMessage = strings.providerInvalidCredentialsError
                              }
                            } else {
                              when (
                                val credResult = prefsRepo.verifyLoginCredentials(
                                  rawContact = trimmedContact,
                                  password = loginPassword,
                                  role = UserRole.SERVICE_PROVIDER,
                                )
                              ) {
                                is LoginValidationResult.Success -> {
                                  prefsRepo.saveRememberedLogin(
                                    rememberMe = rememberMe,
                                    email = canonicalContact,
                                    password = loginPassword,
                                    role = UserRole.SERVICE_PROVIDER,
                                  )
                                  prefsRepo.saveOtpSession(
                                    name = credResult.account.displayName.ifBlank { strings.serviceTechnicianRole },
                                    contact = canonicalContact,
                                    phone = credResult.account.phone.ifBlank {
                                      if ("@" !in canonicalContact) canonicalContact else ""
                                    },
                                    role = UserRole.SERVICE_PROVIDER,
                                  )
                                  isLoading = false
                                  onAuthSuccess()
                                }
                                LoginValidationResult.WrongPassword -> {
                                  isLoading = false
                                  errorMessage = strings.providerInvalidCredentialsError
                                }
                                LoginValidationResult.AccountNotFound -> {
                                  isLoading = false
                                  errorMessage = strings.providerApprovedNeedPasswordMsg
                                }
                              }
                            }
                          }
                        }
                      }
                    } else {
                      when {
                        !isValidEmailOrBdPhone(trimmedContact) -> {
                          errorMessage = strings.authInvalidEmailError
                        }
                        loginPassword.length < 6 -> {
                          errorMessage = strings.authPasswordLengthError
                        }
                        else -> {
                          isLoading = true
                          scope.launch {
                            when (
                              val result = prefsRepo.verifyLoginCredentials(
                                rawContact = trimmedContact,
                                password = loginPassword,
                                role = UserRole.CUSTOMER,
                              )
                            ) {
                              LoginValidationResult.AccountNotFound -> {
                                isLoading = false
                                errorMessage = strings.authAccountNotFoundError
                              }
                              LoginValidationResult.WrongPassword -> {
                                isLoading = false
                                errorMessage = strings.authWrongPasswordError
                              }
                              is LoginValidationResult.Success -> {
                                val canonicalContact = normalizeBdPhone(trimmedContact) ?: trimmedContact
                                prefsRepo.saveRememberedLogin(
                                  rememberMe = rememberMe,
                                  email = canonicalContact,
                                  password = loginPassword,
                                  role = UserRole.CUSTOMER,
                                )
                                isLoading = false
                                launchOtpStep(
                                  contact = canonicalContact,
                                  nameForProfile = result.account.displayName,
                                  passwordForSignup = "",
                                  purpose = OtpPurpose.LOGIN,
                                  roleForOtp = UserRole.CUSTOMER,
                                  rememberAccount = rememberMe,
                                )
                              }
                            }
                          }
                        }
                      }
                    }
                  },
                )

                Spacer(modifier = Modifier.height(16.dp))

                OptionalDividerRow(label = strings.authOrContinueWith)

                Spacer(modifier = Modifier.height(12.dp))

                GoogleSignInOutlinedButton(
                  label =
                    if (isLoading) {
                      strings.signingIn
                    } else if (isProviderRole) {
                      strings.providerGoogleLoginBtn
                    } else {
                      strings.authGoogleAutoBtn
                    },
                  isLoading = isLoading,
                  onClick = { triggerGoogleSignIn(selectedRole) },
                  modifier = Modifier.testTag("google_auto_login_btn"),
                )
              }

              Spacer(modifier = Modifier.height(18.dp))

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(
                  text = strings.authDontHaveAccount,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NeumorphicRoundActionButton(
                  icon = Icons.Filled.Add,
                  contentDescription = strings.authCreateAccountHeading,
                  modifier = Modifier.testTag("go_to_create_account_btn"),
                  onClick = {
                    errorMessage = null
                    currentStep = AuthStep.CREATE_ACCOUNT
                  },
                )
              }
            }
          }

          AuthStep.CREATE_ACCOUNT -> {
            val isProviderSignup = selectedRole == UserRole.SERVICE_PROVIDER
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              NeumorphicAuthCard {
                NeumorphicBadgeIcon(
                  icon = if (isProviderSignup) Icons.Filled.Build else Icons.Filled.Person,
                  contentDescription = strings.authCreateAccountHeading,
                  shape = CircleShape,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                  text = strings.authCreateAccountHeading,
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = if (isProviderSignup) strings.providerCreateAccountSubtitle else strings.authCreateAccountSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(18.dp))

                NeumorphicTextField(
                  value = fullName,
                  onValueChange = {
                    fullName = it
                    errorMessage = null
                  },
                  placeholder = strings.authFullNameLabel,
                  keyboardType = KeyboardType.Text,
                  imeAction = ImeAction.Next,
                  modifier = Modifier.testTag("signup_name_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))

                NeumorphicTextField(
                  value = signupContact,
                  onValueChange = {
                    signupContact = it
                    errorMessage = null
                  },
                  placeholder = strings.authEmailOrPhoneLabel,
                  keyboardType = KeyboardType.Email,
                  imeAction = ImeAction.Next,
                  modifier = Modifier.testTag("signup_contact_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))

                NeumorphicTextField(
                  value = signupPassword,
                  onValueChange = {
                    signupPassword = it
                    errorMessage = null
                  },
                  placeholder = strings.authPasswordLabel,
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Next,
                  isPassword = true,
                  passwordVisible = signupPasswordVisible,
                  onTogglePasswordVisibility = { signupPasswordVisible = !signupPasswordVisible },
                  togglePasswordDescription = strings.authTogglePasswordDesc,
                  modifier = Modifier.testTag("signup_password_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))

                NeumorphicTextField(
                  value = signupConfirmPassword,
                  onValueChange = {
                    signupConfirmPassword = it
                    errorMessage = null
                  },
                  placeholder = strings.authConfirmPasswordLabel,
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Done,
                  isPassword = true,
                  passwordVisible = signupConfirmVisible,
                  onTogglePasswordVisibility = { signupConfirmVisible = !signupConfirmVisible },
                  togglePasswordDescription = strings.authTogglePasswordDesc,
                  modifier = Modifier.testTag("signup_confirm_password_input"),
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { signupRememberMe = !signupRememberMe }
                    .padding(end = 6.dp)
                    .testTag("signup_remember_me_row"),
                ) {
                  Checkbox(
                    checked = signupRememberMe,
                    onCheckedChange = { signupRememberMe = it },
                    colors = CheckboxDefaults.colors(checkedColor = FrostCobalt),
                  )
                  Text(
                    text = strings.authRememberMe,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                AuthErrorBanner(errorMessage = errorMessage)

                Spacer(modifier = Modifier.height(10.dp))

                NeumorphicPrimaryButton(
                  text = strings.authCreateAccountBtn,
                  enabled = !isLoading,
                  modifier = Modifier.testTag("create_account_submit_btn"),
                  onClick = {
                    when {
                      fullName.trim().length < 2 -> {
                        errorMessage = strings.authInvalidNameError
                      }
                      !isValidEmailOrBdPhone(signupContact) -> {
                        errorMessage = strings.authInvalidEmailError
                      }
                      signupPassword.length < 6 -> {
                        errorMessage = strings.authPasswordLengthError
                      }
                      signupPassword != signupConfirmPassword -> {
                        errorMessage = strings.authPasswordMismatchError
                      }
                      else -> {
                        isLoading = true
                        scope.launch {
                          if (isProviderSignup) {
                            if (!prefsRepo.isTechnicianAuthorized(signupContact)) {
                              isLoading = false
                              errorMessage = strings.providerUnauthorizedAccessError
                              return@launch
                            }
                            if (ParvezServiceCatalog.isPrimaryProviderContact(signupContact)) {
                              isLoading = false
                              errorMessage = strings.providerPrimaryExistsHint
                              return@launch
                            }
                          }
                          val existing = prefsRepo.findAccountByContact(signupContact, selectedRole)
                          isLoading = false
                          if (existing != null) {
                            errorMessage = strings.authAccountAlreadyExistsError
                          } else {
                            launchOtpStep(
                              contact = signupContact,
                              nameForProfile = fullName,
                              passwordForSignup = signupPassword,
                              purpose = OtpPurpose.CREATE_ACCOUNT,
                              roleForOtp = selectedRole,
                              rememberAccount = signupRememberMe,
                            )
                          }
                        }
                      }
                    }
                  },
                )

                Spacer(modifier = Modifier.height(16.dp))

                OptionalDividerRow(label = strings.authOrContinueWith)

                Spacer(modifier = Modifier.height(12.dp))

                GoogleSignInOutlinedButton(
                  label = if (isLoading) strings.signingIn else if (isProviderSignup) strings.providerGoogleLoginBtn else strings.authGoogleAutoBtn,
                  isLoading = isLoading,
                  onClick = { triggerGoogleSignIn(selectedRole) },
                  modifier = Modifier.testTag("google_auto_signup_btn"),
                )
              }

              Spacer(modifier = Modifier.height(18.dp))

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(
                  text = strings.authAlreadyHaveAccount,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NeumorphicRoundActionButton(
                  icon = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = strings.authLoginBtn,
                  modifier = Modifier.testTag("back_to_login_btn"),
                  onClick = {
                    errorMessage = null
                    currentStep = AuthStep.LOGIN
                  },
                )
              }
            }
          }

          AuthStep.FORGOT_PASSWORD -> {
            val isProviderReset = otpTargetRole == UserRole.SERVICE_PROVIDER
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              NeumorphicAuthCard {
                RoleSelectorRow(
                  selectedRole = otpTargetRole,
                  customerLabel = strings.roleCustomerLabel,
                  providerLabel = strings.roleProviderLabel,
                  onSelectRole = { nextRole ->
                    if (otpTargetRole != nextRole) {
                      otpTargetRole = nextRole
                      selectedRole = nextRole
                      errorMessage = null
                    }
                  },
                )

                Spacer(modifier = Modifier.height(16.dp))

                NeumorphicBadgeIcon(
                  icon = if (isProviderReset) Icons.Filled.Build else Icons.Filled.Lock,
                  contentDescription = strings.authForgotHeading,
                  shape = CircleShape,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                  text = strings.authForgotHeading,
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = if (isProviderReset) strings.authForgotProviderSubtitle else strings.authForgotCustomerSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(18.dp))

                NeumorphicTextField(
                  value = forgotContact,
                  onValueChange = {
                    forgotContact = it
                    errorMessage = null
                  },
                  placeholder = if (isProviderReset) strings.providerContactLabel else strings.authEmailOrPhoneLabel,
                  keyboardType = KeyboardType.Email,
                  imeAction = ImeAction.Done,
                  modifier = Modifier.testTag("forgot_contact_input"),
                )

                AuthErrorBanner(errorMessage = errorMessage)

                Spacer(modifier = Modifier.height(14.dp))

                NeumorphicPrimaryButton(
                  text = strings.authSendOtpBtn,
                  enabled = !isLoading,
                  modifier = Modifier.testTag("forgot_send_otp_btn"),
                  onClick = {
                    val clean = forgotContact.trim()
                    if (!isValidEmailOrBdPhone(clean)) {
                      errorMessage = strings.authInvalidEmailError
                    } else {
                      isLoading = true
                      scope.launch {
                        if (isProviderReset) {
                          val authorized = prefsRepo.isTechnicianAuthorized(clean)
                          if (!authorized) {
                            isLoading = false
                            errorMessage = strings.providerUnauthorizedAccessError
                            return@launch
                          }
                          val profileName =
                            if (ParvezServiceCatalog.isPrimaryProviderContact(clean)) {
                              if (language == AppLanguage.BN) {
                                ParvezServiceCatalog.TECHNICIAN_NAME_BN
                              } else {
                                ParvezServiceCatalog.TECHNICIAN_NAME_EN
                              }
                            } else {
                              prefsRepo.findAccountByContact(clean, UserRole.SERVICE_PROVIDER)?.displayName
                                ?: prefsRepo.findApprovedTechnician(clean)?.displayName
                                ?: strings.serviceTechnicianRole
                            }
                          isLoading = false
                          launchOtpStep(
                            contact = clean,
                            nameForProfile = profileName,
                            passwordForSignup = "",
                            purpose = OtpPurpose.RESET_PASSWORD,
                            roleForOtp = UserRole.SERVICE_PROVIDER,
                          )
                        } else {
                          val existingCustomer = prefsRepo.findAccountByContact(clean, UserRole.CUSTOMER)
                          val existingProfile =
                            if (existingCustomer == null) {
                              prefsRepo.findCustomerProfileByContact(clean)
                            } else {
                              null
                            }
                          isLoading = false
                          val resolvedName = existingCustomer?.displayName ?: existingProfile?.displayName
                          if (resolvedName == null) {
                            errorMessage = strings.authAccountNotFoundError
                          } else {
                            launchOtpStep(
                              contact = clean,
                              nameForProfile = resolvedName,
                              passwordForSignup = "",
                              purpose = OtpPurpose.RESET_PASSWORD,
                              roleForOtp = UserRole.CUSTOMER,
                            )
                          }
                        }
                      }
                    }
                  },
                )
              }

              Spacer(modifier = Modifier.height(18.dp))

              NeumorphicRoundActionButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = strings.backBtn,
                modifier = Modifier.testTag("forgot_back_btn"),
                onClick = {
                  errorMessage = null
                  currentStep = AuthStep.LOGIN
                },
              )
            }
          }

          AuthStep.OTP_VERIFY -> {
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              NeumorphicAuthCard {
                NeumorphicBadgeIcon(
                  icon = Icons.Filled.Lock,
                  contentDescription = strings.authOtpHeading,
                  shape = RoundedCornerShape(20.dp),
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                  text = strings.authOtpHeading,
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                  text = String.format(strings.authOtpSubtitle, otpTargetContact),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                  border = BorderStroke(1.dp, FrostCobalt.copy(alpha = 0.3f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      otpInput = generatedOtp
                      errorMessage = null
                    }
                    .testTag("otp_preview_pill"),
                ) {
                  Text(
                    text = String.format(strings.authOtpCodeNote, generatedOtp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  )
                }

                Spacer(modifier = Modifier.height(22.dp))

                ConnectedOtpDigitRow(
                  otpCode = otpInput,
                  onOtpChange = {
                    otpInput = it
                    errorMessage = null
                  },
                  onCompleted = ::submitOtpVerification,
                  digitCount = 4,
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  Text(
                    text = strings.authDidntReceiveOtp,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  if (resendSeconds > 0) {
                    Text(
                      text = String.format(strings.authResendCountdown, resendSeconds),
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.SemiBold,
                      color = FrostCobalt,
                      modifier = Modifier.testTag("otp_resend_countdown"),
                    )
                  } else {
                    Box(
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                          generatedOtp = generateFourDigitOtp()
                          otpInput = ""
                          otpVerifiedBanner = false
                          errorMessage = null
                          resendSeconds = OTP_RESEND_SECONDS
                        }
                        .padding(horizontal = 6.dp)
                        .testTag("otp_resend_btn"),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = strings.authResendOtp,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = FrostCobalt,
                        textDecoration = TextDecoration.Underline,
                      )
                    }
                  }
                }

                if (otpVerifiedBanner) {
                  Spacer(modifier = Modifier.height(10.dp))
                  Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = SuccessContainer,
                  ) {
                    Row(
                      modifier = Modifier.padding(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = SuccessEmerald,
                        modifier = Modifier.size(18.dp),
                      )
                      Text(
                        text = strings.authOtpVerifiedMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = SuccessEmerald,
                        fontWeight = FontWeight.Medium,
                      )
                    }
                  }
                }

                AuthErrorBanner(errorMessage = errorMessage)

                Spacer(modifier = Modifier.height(14.dp))

                NeumorphicPrimaryButton(
                  text = if (isLoading) strings.authVerifyingOtp else strings.authVerifyOtpBtn,
                  enabled = !isLoading,
                  modifier = Modifier.testTag("otp_verify_submit_btn"),
                  onClick = ::submitOtpVerification,
                )
              }

              Spacer(modifier = Modifier.height(18.dp))

              NeumorphicRoundActionButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = strings.backBtn,
                modifier = Modifier.testTag("otp_back_btn"),
                onClick = {
                  errorMessage = null
                  otpVerifiedBanner = false
                  pendingPassword = ""
                  currentStep = when (otpPurpose) {
                    OtpPurpose.CREATE_ACCOUNT -> AuthStep.CREATE_ACCOUNT
                    OtpPurpose.RESET_PASSWORD -> AuthStep.FORGOT_PASSWORD
                    OtpPurpose.LOGIN -> AuthStep.LOGIN
                  }
                },
              )
            }
          }

          AuthStep.RESET_PASSWORD -> {
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              NeumorphicAuthCard {
                NeumorphicBadgeIcon(
                  icon = Icons.Filled.Lock,
                  contentDescription = strings.authResetPasswordHeading,
                  shape = CircleShape,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                  text = strings.authResetPasswordHeading,
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = String.format(strings.authResetPasswordSubtitle, otpTargetContact),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(18.dp))

                NeumorphicTextField(
                  value = resetNewPassword,
                  onValueChange = {
                    resetNewPassword = it
                    errorMessage = null
                  },
                  placeholder =
                    if (otpTargetRole == UserRole.SERVICE_PROVIDER) {
                      strings.authResetPinOrPasswordLabel
                    } else {
                      strings.authNewPasswordLabel
                    },
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Next,
                  isPassword = true,
                  passwordVisible = resetPasswordVisible,
                  onTogglePasswordVisibility = { resetPasswordVisible = !resetPasswordVisible },
                  togglePasswordDescription = strings.authTogglePasswordDesc,
                  modifier = Modifier.testTag("reset_new_password_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))

                NeumorphicTextField(
                  value = resetConfirmPassword,
                  onValueChange = {
                    resetConfirmPassword = it
                    errorMessage = null
                  },
                  placeholder = strings.authConfirmPasswordLabel,
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Done,
                  isPassword = true,
                  passwordVisible = resetConfirmVisible,
                  onTogglePasswordVisibility = { resetConfirmVisible = !resetConfirmVisible },
                  togglePasswordDescription = strings.authTogglePasswordDesc,
                  modifier = Modifier.testTag("reset_confirm_password_input"),
                )

                AuthErrorBanner(errorMessage = errorMessage)

                Spacer(modifier = Modifier.height(14.dp))

                NeumorphicPrimaryButton(
                  text = strings.authSavePasswordBtn,
                  enabled = !isLoading,
                  modifier = Modifier.testTag("reset_password_submit_btn"),
                  onClick = {
                    val cleanSecret = resetNewPassword.trim()
                    val cleanConfirm = resetConfirmPassword.trim()
                    when {
                      cleanSecret.length < 6 -> {
                        errorMessage =
                          if (otpTargetRole == UserRole.SERVICE_PROVIDER) {
                            strings.providerPinLengthError
                          } else {
                            strings.authPasswordLengthError
                          }
                      }
                      cleanSecret != cleanConfirm -> {
                        errorMessage = strings.authPasswordMismatchError
                      }
                      else -> {
                        isLoading = true
                        scope.launch {
                          if (otpTargetRole == UserRole.SERVICE_PROVIDER) {
                            if (!prefsRepo.isTechnicianAuthorized(otpTargetContact)) {
                              isLoading = false
                              errorMessage = strings.providerUnauthorizedAccessError
                              return@launch
                            }
                            if (ParvezServiceCatalog.isPrimaryProviderContact(otpTargetContact)) {
                              prefsRepo.resetPrimaryProviderPassword(cleanSecret)
                              prefsRepo.syncRememberedCredentialAfterReset(
                                contact = otpTargetContact,
                                role = UserRole.SERVICE_PROVIDER,
                                newPassword = cleanSecret,
                                rememberMeChecked = rememberMe,
                              )
                              prefsRepo.saveOtpSession(
                                name = pendingName.ifBlank { ParvezServiceCatalog.TECHNICIAN_NAME_EN },
                                contact = otpTargetContact,
                                phone = pendingPhone.ifBlank {
                                  if ("@" !in otpTargetContact) otpTargetContact else ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY
                                },
                                role = UserRole.SERVICE_PROVIDER,
                              )
                            } else {
                              val saved = prefsRepo.upsertAccountPassword(
                                name = pendingName.ifBlank { strings.serviceTechnicianRole },
                                rawContact = otpTargetContact,
                                phone = pendingPhone,
                                newPassword = cleanSecret,
                                role = UserRole.SERVICE_PROVIDER,
                              )
                              prefsRepo.syncRememberedCredentialAfterReset(
                                contact = otpTargetContact,
                                role = UserRole.SERVICE_PROVIDER,
                                newPassword = cleanSecret,
                                rememberMeChecked = rememberMe,
                              )
                              prefsRepo.saveOtpSession(
                                name = saved.displayName,
                                contact = otpTargetContact,
                                phone = saved.phone.ifBlank { pendingPhone },
                                role = UserRole.SERVICE_PROVIDER,
                              )
                            }
                            isLoading = false
                            onAuthSuccess()
                          } else {
                            val saved = prefsRepo.upsertAccountPassword(
                              name = pendingName.ifBlank { "Customer" },
                              rawContact = otpTargetContact,
                              phone = pendingPhone,
                              newPassword = cleanSecret,
                              role = UserRole.CUSTOMER,
                            )
                            prefsRepo.syncRememberedCredentialAfterReset(
                              contact = otpTargetContact,
                              role = UserRole.CUSTOMER,
                              newPassword = cleanSecret,
                              rememberMeChecked = rememberMe,
                            )
                            prefsRepo.saveOtpSession(
                              name = saved.displayName,
                              contact = otpTargetContact,
                              phone = saved.phone.ifBlank { pendingPhone },
                              role = UserRole.CUSTOMER,
                            )
                            isLoading = false
                            onAuthSuccess()
                          }
                        }
                      }
                    }
                  },
                )
              }

              Spacer(modifier = Modifier.height(18.dp))

              NeumorphicRoundActionButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = strings.backBtn,
                modifier = Modifier.testTag("reset_back_btn"),
                onClick = {
                  errorMessage = null
                  currentStep = AuthStep.LOGIN
                },
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(20.dp))
    }
  }
}

@Composable
private fun RoleSelectorRow(
  selectedRole: UserRole,
  customerLabel: String,
  providerLabel: String,
  onSelectRole: (UserRole) -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      RoleSegmentChip(
        label = customerLabel,
        selected = selectedRole == UserRole.CUSTOMER,
        icon = Icons.Filled.Person,
        onClick = { onSelectRole(UserRole.CUSTOMER) },
        modifier = Modifier.weight(1f).testTag("role_customer_tab"),
      )
      RoleSegmentChip(
        label = providerLabel,
        selected = selectedRole == UserRole.SERVICE_PROVIDER,
        icon = Icons.Filled.Build,
        onClick = { onSelectRole(UserRole.SERVICE_PROVIDER) },
        modifier = Modifier.weight(1f).testTag("role_provider_tab"),
      )
    }
  }
}

@Composable
private fun RoleSegmentChip(
  label: String,
  selected: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(10.dp),
    color = if (selected) FrostCobalt else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun AuthErrorBanner(errorMessage: String?) {
  if (!errorMessage.isNullOrBlank()) {
    Spacer(modifier = Modifier.height(10.dp))
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
      Text(
        text = errorMessage,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      )
    }
  }
}

@Composable
private fun OptionalDividerRow(label: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    HorizontalDivider(
      modifier = Modifier.weight(1f),
      color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 10.dp),
    )
    HorizontalDivider(
      modifier = Modifier.weight(1f),
      color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    )
  }
}

@Composable
private fun GoogleSignInOutlinedButton(
  label: String,
  isLoading: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedButton(
    onClick = onClick,
    enabled = !isLoading,
    modifier = modifier
      .fillMaxWidth()
      .height(50.dp)
      .minimumInteractiveComponentSize(),
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(18.dp),
        color = FrostCobalt,
        strokeWidth = 2.dp,
      )
      Spacer(modifier = Modifier.width(8.dp))
    } else {
      Icon(
        imageVector = Icons.Filled.AccountCircle,
        contentDescription = label,
        tint = FrostCobalt,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

private fun generateFourDigitOtp(): String = Random.nextInt(1000, 10000).toString()

private fun isValidEmail(raw: String): Boolean {
  val trimmed = raw.trim()
  return trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
}

private fun normalizeBdPhone(raw: String): String? {
  val digitsOnly = raw.trim().replace(Regex("[\\s\\-()]"), "")
  return when {
    Regex("^01[3-9]\\d{8}$").matches(digitsOnly) -> digitsOnly
    Regex("^\\+?8801[3-9]\\d{8}$").matches(digitsOnly) -> {
      val idx = digitsOnly.indexOf("01")
      digitsOnly.substring(idx)
    }
    else -> null
  }
}

private fun isValidEmailOrBdPhone(raw: String): Boolean =
  isValidEmail(raw) || normalizeBdPhone(raw) != null
