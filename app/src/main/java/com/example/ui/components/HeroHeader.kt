package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.bangladesh.BanglaUtils
import com.example.data.model.ClockState
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.EmeraldPale
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPale
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.HeroDeep
import com.example.ui.theme.HeroEmerald
import com.example.ui.theme.HeroPine
import com.example.ui.theme.HeroTeal
import com.example.ui.theme.MidnightBar

@Composable
fun MidnightTopBar(
    errorCount: Int,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MidnightBar)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("open_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "মেনু খুলুন",
                        tint = EmeraldPale,
                    )
                }
                Text(
                    text = stringResource(R.string.topbar_title),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF0FDF4),
                        letterSpacing = 0.2.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(listOf(GoldBright, GoldLight)),
                        )
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.pro_badge),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MidnightBar,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                Spacer(Modifier.width(2.dp))
                IconButton(
                    onClick = onToggleDarkMode,
                    modifier = Modifier.testTag("theme_toggle_button"),
                ) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = if (isDarkMode) "লাইট মোড" else "ডার্ক মোড",
                        tint = if (isDarkMode) GoldLight else EmeraldPale,
                    )
                }
                Box {
                    IconButton(
                        onClick = onOpenDiagnostics,
                        modifier = Modifier.testTag("diagnostics_top_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BugReport,
                            contentDescription = "ম্যানিফেস্ট ও ডায়াগনস্টিকস",
                            tint = if (errorCount > 0) GoldLight else EmeraldSoft,
                        )
                    }
                    if (errorCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-6).dp, y = 6.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFDC2626))
                                .border(1.5.dp, MidnightBar, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = BanglaUtils.toBnNum(errorCount.coerceAtMost(99)),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }
        }
        // Subtle emerald bottom hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.BottomCenter)
                .background(EmeraldGlow.copy(alpha = 0.25f)),
        )
    }
}

@Composable
fun HeroSection(
    clock: ClockState,
    unreadNotices: Int,
    onOpenMenu: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "hero_aurora")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "aurora_shift",
    )
    val orbFloat by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_float",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "live_pulse",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = listOf(HeroDeep, HeroEmerald, HeroTeal, HeroPine),
                    start = Offset(0f, shift * 300f),
                    end = Offset(1000f, (1f - shift) * 600f),
                ),
            ),
    ) {
        // Dot grid + glowing aurora orbs drawn on Canvas
        Canvas(modifier = Modifier.matchParentSize()) {
            val step = 20.dp.toPx()
            var x = step / 2
            while (x < size.width) {
                var y = step / 2
                while (y < size.height) {
                    drawCircle(
                        color = EmeraldMint.copy(alpha = 0.12f),
                        radius = 1.2.dp.toPx(),
                        center = Offset(x, y),
                    )
                    y += step
                }
                x += step
            }
            // Emerald orb top-right
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(EmeraldGlow.copy(alpha = 0.36f), Color.Transparent),
                    center = Offset(size.width * 0.9f, size.height * (0.1f + orbFloat * 0.08f)),
                    radius = 130.dp.toPx(),
                ),
                center = Offset(size.width * 0.9f, size.height * (0.1f + orbFloat * 0.08f)),
                radius = 130.dp.toPx(),
            )
            // Amber orb bottom-left
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(GoldBright.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * (0.88f - orbFloat * 0.08f)),
                    radius = 120.dp.toPx(),
                ),
                center = Offset(size.width * 0.12f, size.height * (0.88f - orbFloat * 0.08f)),
                radius = 120.dp.toPx(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 42.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Floating menu badge button mirroring the hero corner button
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(14.dp))
                        .background(EmeraldGlow.copy(alpha = 0.18f))
                        .border(1.dp, EmeraldMint.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenMenu)
                        .size(48.dp)
                        .testTag("hero_menu_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "মেনু খুলুন",
                        tint = EmeraldPale,
                    )
                    if (unreadNotices > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-3).dp, y = 3.dp)
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444))
                                .border(1.5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = BanglaUtils.toBnNum(unreadNotices),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }

                // Brand shield pill centered
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MidnightBar.copy(alpha = 0.58f))
                        .border(1.dp, GoldLight.copy(alpha = 0.38f), RoundedCornerShape(999.dp))
                        .padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.HowToVote,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.brand_pill),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = GoldPale,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = buildAnnotatedString {
                    append("সমগ্র ")
                    withStyle(SpanStyle(color = GoldSoft)) {
                        append("বাংলাদেশের")
                    }
                    append(" ভোটার তালিকা")
                },
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                ),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.hero_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = EmeraldPale,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.5.sp,
                ),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(14.dp))

            // Live Clock Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0A1433).copy(alpha = 0.78f))
                    .border(1.dp, EmeraldMint.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981).copy(alpha = pulse)),
                    )
                    Text(
                        text = clock.timeDisplay,
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = Color.White,
                            fontSize = 22.sp,
                            letterSpacing = 1.sp,
                        ),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(GoldLight.copy(alpha = 0.24f))
                            .border(1.dp, GoldLight.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = clock.secondsDisplay,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = GoldSoft,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Text(
                        text = clock.amPm,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = EmeraldPale,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = clock.phase,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFFECFDF5),
                                fontSize = 11.sp,
                            ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Brush.horizontalGradient(listOf(GoldLight, GoldAccent)))
                            .padding(horizontal = 9.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = clock.dayBn,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MidnightBar,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = clock.enDate,
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFE0E7FF)),
                    )
                    Text("•", color = GoldLight, fontSize = 11.sp)
                    Text(
                        text = clock.bnDate,
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFDE68A)),
                    )
                    Text("•", color = GoldLight, fontSize = 11.sp)
                    Text(
                        text = clock.hijriDate,
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFA7F3D0)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
