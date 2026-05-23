package com.example.luxuryhotelmanager.ui.auth

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.luxuryhotelmanager.R
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*

@Composable
fun LoginScreen(authViewModel: AuthViewModel) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val state by authViewModel.state.collectAsState()

    // Subtle ambient glow drift behind the logo
    val ambient = rememberInfiniteTransition(label = "loginAmbient")
    val ambientShift by ambient.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient"
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        DeepNavy.copy(alpha = 0.55f),
                        RichBlack,
                        RichBlack
                    ),
                    radius = 1200f * (0.85f + ambientShift * 0.25f)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Faint gold drift behind the logo
        Box(
            Modifier
                .size(380.dp)
                .graphicsLayer { alpha = 0.18f }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(LuxuryGold, LuxuryGoldDark.copy(alpha = 0.3f), Color.Transparent),
                        radius = 600f
                    )
                )
        )

        Column(
            modifier = Modifier.widthIn(max = 400.dp).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StaggeredEntrance(index = 0, delayPerItemMs = 70) {
                Image(
                    painter = painterResource(id = R.drawable.luxinn_logo),
                    contentDescription = stringResource(id = R.string.login_logo_description),
                    modifier = Modifier.size(104.dp).clip(CircleShape).scale(1f + ambientShift * 0.015f)
                )
            }
            Spacer(Modifier.height(16.dp))
            StaggeredEntrance(index = 1, delayPerItemMs = 70) {
                Text(
                    "Luxinn",
                    style = MaterialTheme.typography.displaySmall,
                    color = LuxuryGold,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
            }
            StaggeredEntrance(index = 2, delayPerItemMs = 70) {
                Text(
                    "Hotel Management",
                    style = MaterialTheme.typography.titleSmall,
                    color = CoolGray,
                    letterSpacing = 4.sp
                )
            }
            Spacer(Modifier.height(48.dp))

            StaggeredEntrance(index = 3, delayPerItemMs = 70) {
                LuxuryCard(highlight = true) {
                    Text("Welcome Back", style = MaterialTheme.typography.titleLarge, color = OffWhite)
                    Spacer(Modifier.height(4.dp))
                    Text("Sign in to continue", style = MaterialTheme.typography.bodySmall, color = CoolGray)
                    Spacer(Modifier.height(24.dp))
                    LuxuryTextField(username, { username = it }, "Username", leadingIcon = Icons.Default.Person)
                    Spacer(Modifier.height(16.dp))
                    LuxuryTextField(password, { password = it }, "Password", leadingIcon = Icons.Default.Lock, isPassword = true)
                    Spacer(Modifier.height(8.dp))

                    AnimatedVisibility(
                        visible = state.error != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Text(
                            state.error ?: "",
                            color = LuxuryRed,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(24.dp))
                    GoldGradientButton(
                        text = if (state.isLoading) "Signing In…" else "Sign In",
                        onClick = { authViewModel.login(username, password) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = username.isNotBlank() && password.isNotBlank() && !state.isLoading
                    )
                }
            }
        }
    }
}
