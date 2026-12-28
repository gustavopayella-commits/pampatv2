package com.pampatv.player.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.R

@Composable
fun CrumpledPaperSplash(
    statusText: String = "Cargando aplicación...",
    progress: Float = 0.25f
) {
    val bgPainter = painterResource(id = R.drawable.neon_splash_bg)
    val logoPainter = painterResource(id = R.drawable.pampatv_logo)
    val transition = rememberInfiniteTransition(label = "neonCover")
    val pulseScale by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.022f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "coverPulse"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.05f, 1.0f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "realStartupProgress"
    )
    val pctLabel = (animatedProgress * 100f).toInt().coerceIn(5, 100)

    val neonLime = Color(0xFF39FF14)
    val neonGlow = Color(0xFF6BFF47)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020703)),
        contentAlignment = Alignment.Center
    ) {
        // Fondo radial neón verde local (sin papel arrugado ni enlaces externos)
        Image(
            painter = bgPainter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.04f
                    scaleY = 1.04f
                }
        )

        // Viñeta oscura en los bordes para resaltar el centro
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x1A39FF14),
                            Color(0x7A031207),
                            Color(0xEB020603)
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(24.dp)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                }
        ) {
            // Emblema circular PaMpAtv con aro neón
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .shadow(elevation = 24.dp, shape = CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(neonGlow, Color(0xFF14F195), Color(0xFF00A8B5))
                        )
                    )
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF03140A))
            ) {
                Image(
                    painter = logoPainter,
                    contentDescription = "Logo PaMpAtv IPTV",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Cartel luminoso "— IPTV —" justo debajo del emblema
            Box(
                modifier = Modifier
                    .offset(y = (-14).dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF072E11), Color(0xFF031607))
                        )
                    )
                    .border(2.dp, neonLime, RoundedCornerShape(999.dp))
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "— IPTV —",
                    color = neonGlow,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Cargando...",
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Barra de progreso real sincronizada con comprobación de APK y listas
            Box(
                modifier = Modifier
                    .width(270.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xF0031005))
                    .border(2.dp, neonLime, RoundedCornerShape(999.dp))
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF16A34A),
                                    neonLime,
                                    Color(0xFFA3FF33)
                                )
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "$statusText · $pctLabel%",
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
