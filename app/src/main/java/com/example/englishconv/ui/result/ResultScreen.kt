package com.example.englishconv.ui.result

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.englishconv.ui.theme.*

@Composable
fun ResultScreen(
    passed: Boolean,
    score: Float,
    onRetry: () -> Unit,
    onHome: () -> Unit
) {
    val bounceAnim = rememberInfiniteTransition(label = "bounce")
    val iconScale by bounceAnim.animateFloat(
        initialValue = 1f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iconScale"
    )

    val scorePercent = (score * 100).toInt()
    val bgGradient = if (passed) {
        Brush.verticalGradient(listOf(Color(0xFFECFDF5), Color(0xFFD1FAE5), Background))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFEF2F2), Color(0xFFFEE2E2), Background))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgGradient)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Icon
        Surface(
            shape = CircleShape,
            color = if (passed) SuccessColor.copy(alpha = 0.15f) else ErrorColor.copy(alpha = 0.15f),
            modifier = Modifier
                .size(120.dp)
                .scale(iconScale)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (passed) Icons.Rounded.CheckCircle else Icons.Rounded.SentimentDissatisfied,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = if (passed) SuccessColor else ErrorColor
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Title
        Text(
            text = if (passed) "축하합니다!" else "아쉬워요!",
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = if (passed) "테스트를 통과했어요" else "조금 더 연습해봐요",
            fontSize = 20.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(40.dp))

        // Score card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier.fillMaxWidth(0.7f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "정확도",
                    fontSize = 16.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${scorePercent}%",
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (passed) SuccessColor else ErrorColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "통과 기준: 80%",
                    fontSize = 14.sp,
                    color = TextHint
                )
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        // Buttons
        if (!passed) {
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("다시 도전하기", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        OutlinedButton(
            onClick = onHome,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Rounded.Home, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("홈으로", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
