package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.LanguageTogglePill
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.DarkFrostPrimary
import com.example.ui.theme.DarkFrostSurface
import com.example.ui.theme.DarkGlacierTeal
import com.example.ui.theme.DarkIceBackground
import com.example.ui.theme.DarkIceSurface
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.FrostCobalt
import com.example.ui.theme.FrostContainer
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.OnFrostCobalt
import com.example.ui.theme.OnFrostContainer

@Composable
fun WelcomeIntroScreen(
  language: AppLanguage,
  strings: AppStrings,
  onToggleLanguage: () -> Unit,
  onProceed: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(DarkIceSurface, DarkIceBackground)
        )
      )
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp, vertical = 16.dp)
        .widthIn(max = 480.dp)
        .align(Alignment.TopCenter),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color = FrostContainer,
        ) {
          Text(
            text = strings.welcomeBadge,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = OnFrostContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        LanguageTogglePill(language = language, onToggle = onToggleLanguage)
      }

      Spacer(modifier = Modifier.height(28.dp))

      Surface(
        shape = RoundedCornerShape(24.dp),
        color = DarkFrostSurface,
        border = BorderStroke(1.dp, DarkFrostPrimary.copy(alpha = 0.25f)),
        shadowElevation = 6.dp,
        modifier = Modifier.size(152.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_app_front),
          contentDescription = strings.brandName,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp)),
        )
      }

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = strings.brandName,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = DarkTextPrimary,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = strings.brandTagline,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = DarkFrostPrimary,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(22.dp))

      Text(
        text = strings.welcomeTitle,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = DarkTextPrimary,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = strings.welcomeSubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = DarkTextSecondary,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(24.dp))

      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DarkIceSurface.copy(alpha = 0.92f)),
        border = BorderStroke(1.dp, MutedSlate.copy(alpha = 0.35f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          WelcomePromiseRow(
            icon = Icons.Filled.VerifiedUser,
            label = strings.promiseVerifiedTech,
          )
          WelcomePromiseRow(
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            label = strings.promiseUpfrontEstimate,
          )
          WelcomePromiseRow(
            icon = Icons.Filled.Payments,
            label = strings.promisePayAfterWork,
          )
        }
      }

      Spacer(modifier = Modifier.height(28.dp))

      Button(
        onClick = onProceed,
        colors = ButtonDefaults.buttonColors(
          containerColor = FrostCobalt,
          contentColor = OnFrostCobalt,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .minimumInteractiveComponentSize()
          .testTag("welcome_proceed_button"),
      ) {
        Text(
          text = strings.welcomeProceedBtn,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = strings.welcomeProceedBtn,
          modifier = Modifier.size(20.dp),
        )
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun WelcomePromiseRow(
  icon: ImageVector,
  label: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Surface(
      shape = CircleShape,
      color = DarkFrostSurface,
      border = BorderStroke(1.dp, DarkGlacierTeal.copy(alpha = 0.25f)),
      modifier = Modifier.size(38.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = DarkGlacierTeal,
          modifier = Modifier.size(19.dp),
        )
      }
    }
    Spacer(modifier = Modifier.width(14.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.SemiBold,
      color = DarkTextPrimary,
    )
  }
}
