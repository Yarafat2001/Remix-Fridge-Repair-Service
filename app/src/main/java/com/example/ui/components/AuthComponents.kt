package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FrostCobalt
import com.example.ui.theme.NeumorphicCanvasLight
import com.example.ui.theme.NeumorphicCardLight
import com.example.ui.theme.NeumorphicInputLight
import com.example.ui.theme.NeumorphicOrbHighlight
import com.example.ui.theme.NeumorphicOrbShadow
import com.example.ui.theme.OtpBlueEnd
import com.example.ui.theme.OtpBlueStart
import com.example.ui.theme.OtpConnectorGray
import com.example.ui.theme.PureSurface

@Composable
fun NeumorphicAuthBackground(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val isDark = isSystemInDarkTheme()
  val bgColor = if (isDark) MaterialTheme.colorScheme.background else NeumorphicCanvasLight
  val orbMain = if (isDark) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else NeumorphicCardLight
  val orbShadow = if (isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.2f) else NeumorphicOrbShadow.copy(alpha = 0.6f)
  val orbHighlight = if (isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else NeumorphicOrbHighlight.copy(alpha = 0.9f)

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(bgColor),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val topLeftCenter = Offset(size.width * 0.14f, size.height * 0.15f)
      drawCircle(color = orbShadow, radius = size.minDimension * 0.19f, center = topLeftCenter + Offset(10f, 12f))
      drawCircle(color = orbHighlight, radius = size.minDimension * 0.19f, center = topLeftCenter - Offset(6f, 6f))
      drawCircle(color = orbMain, radius = size.minDimension * 0.19f, center = topLeftCenter)

      val midRightCenter = Offset(size.width * 0.88f, size.height * 0.30f)
      drawCircle(color = orbShadow, radius = size.minDimension * 0.06f, center = midRightCenter + Offset(5f, 6f))
      drawCircle(color = orbMain, radius = size.minDimension * 0.06f, center = midRightCenter)

      val bottomRightCenter = Offset(size.width * 0.85f, size.height * 0.83f)
      drawCircle(color = orbShadow, radius = size.minDimension * 0.15f, center = bottomRightCenter + Offset(8f, 10f))
      drawCircle(color = orbHighlight, radius = size.minDimension * 0.15f, center = bottomRightCenter - Offset(5f, 5f))
      drawCircle(color = orbMain, radius = size.minDimension * 0.15f, center = bottomRightCenter)
    }
    content()
  }
}

@Composable
fun NeumorphicAuthCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val isDark = isSystemInDarkTheme()
  val cardColor = if (isDark) MaterialTheme.colorScheme.surface else NeumorphicCardLight
  val borderColor = if (isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.35f) else NeumorphicOrbHighlight.copy(alpha = 0.9f)

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(28.dp),
    color = cardColor,
    shadowElevation = 10.dp,
    border = BorderStroke(1.2.dp, borderColor),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 22.dp, vertical = 26.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      content = content,
    )
  }
}

@Composable
fun NeumorphicBadgeIcon(
  icon: ImageVector,
  contentDescription: String,
  shape: Shape = CircleShape,
  tint: Color = FrostCobalt,
) {
  val isDark = isSystemInDarkTheme()
  val surfaceColor = if (isDark) MaterialTheme.colorScheme.surfaceVariant else NeumorphicCardLight
  val borderColor = if (isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.35f) else NeumorphicOrbHighlight

  Surface(
    modifier = Modifier.size(68.dp),
    shape = shape,
    color = surfaceColor,
    shadowElevation = 8.dp,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier.size(30.dp),
      )
    }
  }
}

@Composable
fun NeumorphicTextField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier,
  keyboardType: KeyboardType = KeyboardType.Text,
  imeAction: ImeAction = ImeAction.Next,
  isPassword: Boolean = false,
  passwordVisible: Boolean = false,
  onTogglePasswordVisibility: (() -> Unit)? = null,
  togglePasswordDescription: String = "",
  onImeAction: () -> Unit = {},
) {
  val isDark = isSystemInDarkTheme()
  val fieldBg = if (isDark) MaterialTheme.colorScheme.surfaceVariant else NeumorphicInputLight
  val borderColor = if (isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.35f) else NeumorphicOrbShadow.copy(alpha = 0.7f)

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = fieldBg,
    border = BorderStroke(1.dp, borderColor),
    shadowElevation = 1.dp,
  ) {
    TextField(
      value = value,
      onValueChange = onValueChange,
      placeholder = {
        Text(
          text = placeholder,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      singleLine = true,
      keyboardOptions = KeyboardOptions(
        keyboardType = keyboardType,
        imeAction = imeAction,
      ),
      keyboardActions = KeyboardActions(
        onNext = { onImeAction() },
        onDone = { onImeAction() },
      ),
      visualTransformation =
        if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
      trailingIcon = if (isPassword && onTogglePasswordVisibility != null) {
        {
          IconButton(
            onClick = onTogglePasswordVisibility,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
              contentDescription = togglePasswordDescription,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      } else {
        null
      },
      colors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
      ),
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
fun NeumorphicPrimaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier
      .fillMaxWidth()
      .height(52.dp)
      .minimumInteractiveComponentSize(),
    shape = RoundedCornerShape(16.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = FrostCobalt,
      contentColor = PureSurface,
    ),
    elevation = ButtonDefaults.buttonElevation(
      defaultElevation = 4.dp,
      pressedElevation = 1.dp,
    ),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
    )
  }
}

@Composable
fun NeumorphicRoundActionButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = isSystemInDarkTheme()
  val bg = if (isDark) MaterialTheme.colorScheme.surfaceVariant else NeumorphicCardLight
  val border = if (isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.4f) else NeumorphicOrbHighlight

  Surface(
    modifier = modifier
      .size(48.dp)
      .clip(CircleShape)
      .clickable(onClick = onClick),
    shape = CircleShape,
    color = bg,
    shadowElevation = 6.dp,
    border = BorderStroke(1.dp, border),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = FrostCobalt,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
fun ConnectedOtpDigitRow(
  otpCode: String,
  onOtpChange: (String) -> Unit,
  onCompleted: () -> Unit,
  modifier: Modifier = Modifier,
  digitCount: Int = 4,
) {
  val focusRequester = remember { FocusRequester() }
  val isDark = isSystemInDarkTheme()
  val emptyBoxColor = if (isDark) MaterialTheme.colorScheme.surfaceVariant else NeumorphicInputLight
  val emptyBorderColor = if (isDark) MaterialTheme.colorScheme.outline.copy(alpha = 0.45f) else OtpConnectorGray

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
      ) {
        focusRequester.requestFocus()
      },
    contentAlignment = Alignment.Center,
  ) {
    val connectorWidth = if (digitCount > 4) 6.dp else 12.dp
    val connectorPadding = if (digitCount > 4) 2.dp else 4.dp
    val totalConnectorSpace = (connectorWidth + connectorPadding * 2) * (digitCount - 1)
    val availableForBoxes = (maxWidth - totalConnectorSpace).coerceAtLeast(180.dp)
    val boxWidth = (availableForBoxes / digitCount).coerceIn(38.dp, 56.dp)
    val boxHeight = (boxWidth * 1.12f).coerceIn(46.dp, 60.dp)

    BasicTextField(
      value = otpCode,
      onValueChange = { raw ->
        val filtered = raw.filter { it.isDigit() }.take(digitCount)
        onOtpChange(filtered)
        if (filtered.length == digitCount) {
          onCompleted()
        }
      },
      keyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.NumberPassword,
        imeAction = ImeAction.Done,
      ),
      keyboardActions = KeyboardActions(
        onDone = { if (otpCode.length == digitCount) onCompleted() },
      ),
      cursorBrush = SolidColor(Color.Transparent),
      textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
      modifier = Modifier
        .focusRequester(focusRequester)
        .testTag("otp_code_input"),
      decorationBox = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          for (index in 0 until digitCount) {
            val charStr = otpCode.getOrNull(index)?.toString() ?: ""
            val isFilled = charStr.isNotEmpty()
            val isActive = index == otpCode.length.coerceAtMost(digitCount - 1) && !isFilled
            val boxShape = RoundedCornerShape(14.dp)

            val borderClr by animateColorAsState(
              targetValue = when {
                isFilled -> OtpBlueStart
                isActive -> FrostCobalt
                else -> emptyBorderColor
              },
              label = "otp_border_$index",
            )

            Box(
              modifier = Modifier
                .size(width = boxWidth, height = boxHeight)
                .shadow(
                  elevation = if (isFilled) 8.dp else 2.dp,
                  shape = boxShape,
                  clip = false,
                )
                .clip(boxShape)
                .then(
                  if (isFilled) {
                    Modifier.background(
                      Brush.verticalGradient(colors = listOf(OtpBlueStart, OtpBlueEnd)),
                    )
                  } else {
                    Modifier
                      .background(emptyBoxColor)
                      .border(
                        width = if (isActive) 2.dp else 1.2.dp,
                        color = borderClr,
                        shape = boxShape,
                      )
                  }
                )
                .testTag("otp_digit_box_$index"),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = charStr,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = if (isFilled) PureSurface else MaterialTheme.colorScheme.onSurface,
              )
            }

            if (index < digitCount - 1) {
              val connectorFilled = index < otpCode.length - 1
              Box(
                modifier = Modifier
                  .padding(horizontal = connectorPadding)
                  .width(connectorWidth)
                  .height(4.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .background(
                    if (connectorFilled) OtpBlueEnd.copy(alpha = 0.7f) else emptyBorderColor,
                  ),
              )
            }
          }
        }
      },
    )
  }
}
