package com.example.luxuryhotelmanager.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.theme.*

// ─────────────────────────────────────────────────────────────────────────────
// Cards
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Luxury card — dark surface with subtle gold-tinted border + drop shadow.
 * Slightly elevated highlight on top edge for depth.
 */
@Composable
fun LuxuryCard(
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val border = if (highlight) GlassBorderGold else GlassBorder
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCharcoal),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
    ) {
        Box(
            Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            DarkCharcoal,
                            DarkCharcoal,
                            Charcoal.copy(alpha = 0.85f)
                        )
                    )
                )
                .border(1.dp, border, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                content = content
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Buttons
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Gold gradient button with built-in press scale and haptic feedback.
 * Adds a subtle sheen highlight on top for depth.
 */
@Composable
fun GoldGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = LuxuryMotion.SpringSnap,
        label = "gold-press"
    )
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp).scale(scale),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent, contentColor = RichBlack,
            disabledContainerColor = MediumCharcoal, disabledContentColor = SubtleGray
        ),
        interactionSource = interactionSource,
        contentPadding = PaddingValues()
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    if (enabled)
                        Brush.horizontalGradient(listOf(LuxuryGoldDark, LuxuryGold, LuxuryGoldLight))
                    else
                        Brush.horizontalGradient(listOf(MediumCharcoal, LightCharcoal)),
                    RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            // Sheen highlight on top half — extra depth.
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x33FFFFFF), Color.Transparent),
                            startY = 0f, endY = 56f
                        ),
                        RoundedCornerShape(16.dp)
                    )
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (icon != null) Icon(icon, null, tint = RichBlack)
                Text(text, style = MaterialTheme.typography.labelLarge, color = RichBlack)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Text fields
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LuxuryTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    isPassword: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = true,
    maxLines: Int = 1,
    readOnly: Boolean = false
) {
    var passwordVisible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = CoolGray) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        maxLines = maxLines,
        readOnly = readOnly,
        leadingIcon = leadingIcon?.let { { Icon(it, null, tint = LuxuryGold) } },
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        null, tint = CoolGray
                    )
                }
            }
        } else trailingIcon,
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LuxuryGold,
            unfocusedBorderColor = LightCharcoal,
            focusedTextColor = OffWhite,
            unfocusedTextColor = WarmWhite,
            cursorColor = LuxuryGold,
            focusedContainerColor = Charcoal,
            unfocusedContainerColor = Charcoal,
            focusedLabelColor = LuxuryGold,
            unfocusedLabelColor = CoolGray
        )
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Stat card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    valueColor: Color = LuxuryGold
) {
    LuxuryCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.bodySmall, color = CoolGray)
                Spacer(Modifier.height(4.dp))
                Text(value, style = MaterialTheme.typography.headlineSmall, color = valueColor)
            }
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(valueColor.copy(alpha = 0.22f), valueColor.copy(alpha = 0.08f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = valueColor, modifier = Modifier.size(24.dp)) }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Shimmer loading (legacy name kept; now backed by ShimmerBox)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ShimmerLoading(modifier: Modifier = Modifier) {
    ShimmerBox(modifier = modifier.fillMaxWidth().height(80.dp), cornerRadius = 16.dp)
}
