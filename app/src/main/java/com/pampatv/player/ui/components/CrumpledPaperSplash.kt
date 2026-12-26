package com.pampatv.player.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.R
import com.pampatv.player.ui.theme.PampaColors

@Composable
fun CrumpledPaperSplash(
    statusText: String = "Sincronizando listas y canales..."
) {
    val paperPainter = painterResource(id = R.drawable.crumpled_paper_bg)
    val logoPainter = painterResource(id = R.drawable.pampatv_logo)
    val transition = rememberInfiniteTransition(label = "paperSplash")
    val tilt by transition.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "paperTilt"
    )
    val floatY by transition.animateFloat(
        initialValue = 0f,
        targetValue = -10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "paperFloat"
    )
    val progressX by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "paperProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFE6E2D9)),
        contentAlignment = Alignment.Center
    ) {
        // Photorealistic crumpled paper background (zoomed slightly to hide outer edges)
        Image(
            painter = paperPainter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.09f
                    scaleY = 1.09f
                }
        )

        // Soft depth vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x1EFFFFFF),
                            Color(0x1418140E),
                            Color(0x52100D09)
                        )
                    )
                )
        )

        // Center Logo stamped directly onto crumpled paper
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(24.dp)
                .graphicsLayer {
                    rotationZ = tilt
                    translationY = floatY
                }
        ) {
            Box(
                modifier = Modifier
                    .size(156.dp)
                    .shadow(elevation = 16.dp, shape = CircleShape, clip = false)
                    .clip(CircleShape)
            ) {
                Image(
                    painter = logoPainter,
                    contentDescription = "Logo PaMpA-TV",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Subtle crumpled paper wrinkle overlay across the emblem
                Image(
                    painter = paperPainter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.45f
                            scaleY = 1.45f
                        }
                        .alpha(0.22f)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "PaMpA-TV",
                color = Color(0xFF0F172A),
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = statusText,
                color = Color(0xFF1E293B),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(18.dp))

            // Animated gradient loading bar
            Box(
                modifier = Modifier
                    .width(220.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x330F172A))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = progressX * 220.dp.toPx()
                        }
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    PampaColors.BrandTeal,
                                    PampaColors.ElectricBlue,
                                    PampaColors.NeonGreen
                                )
                            )
                        )
                )
            }
        }
    }
}
