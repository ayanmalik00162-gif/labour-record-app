package com.madni.labourrecord.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.madni.labourrecord.R
import com.madni.labourrecord.ui.components.DeveloperCreditBadge
import com.madni.labourrecord.ui.components.OfflineStatusPill
import com.madni.labourrecord.ui.theme.BrandDarkGreen
import com.madni.labourrecord.ui.theme.BrandForestGreen
import com.madni.labourrecord.ui.theme.BrandGold
import com.madni.labourrecord.ui.theme.BrandMint
import com.madni.labourrecord.ui.theme.UrduFontFamily
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val scale = remember { Animatable(0.75f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, animationSpec = tween(550))
        alpha.animateTo(1f, animationSpec = tween(550))
        delay(1200)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E2A1E), BrandDarkGreen, BrandForestGreen)
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .scale(scale.value)
                .alpha(alpha.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 14.dp,
                color = BrandDarkGreen
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = "Labour Record Logo",
                    modifier = Modifier
                        .size(124.dp)
                        .clip(RoundedCornerShape(28.dp))
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Labour Record",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = Color.White
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "لیبر ریکارڈ",
                fontFamily = UrduFontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = BrandGold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Smart Labour Management & Wage Records",
                style = MaterialTheme.typography.bodyMedium,
                color = BrandMint,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "مزدوروں کا مکمل حساب، آسان اور محفوظ",
                fontFamily = UrduFontFamily,
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            OfflineStatusPill()
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
                .alpha(alpha.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DeveloperCreditBadge(darkSurface = true)
        }
    }
}
