package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.bangladesh.BanglaUtils
import com.example.data.model.UserProfile
import com.example.ui.theme.ActionGreenEnd
import com.example.ui.theme.ActionGreenStart
import com.example.ui.theme.ActionPurpleEnd
import com.example.ui.theme.ActionPurpleStart
import com.example.ui.theme.ActionSkyEnd
import com.example.ui.theme.ActionSkyStart
import com.example.ui.theme.ActionTealEnd
import com.example.ui.theme.ActionTealStart
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRose
import com.example.ui.theme.DangerTint
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldPale
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldLight
import com.example.ui.theme.MidnightBar
import com.example.ui.theme.OrangeEnd
import com.example.ui.theme.OrangeStart
import com.example.ui.theme.SlateMid
import com.example.ui.theme.SlateSoft
import com.example.ui.theme.StepIndigoEnd
import com.example.ui.theme.StepIndigoStart
import com.example.ui.theme.StepNavyStart
import com.example.ui.theme.TealDark
import com.example.ui.theme.TealPrimary
import com.example.ui.viewmodel.ActiveModal

@Composable
fun AppDrawerContent(
    profile: UserProfile,
    activeSeatLabel: String,
    loadedCount: Int,
    cachedDistrictCount: Int,
    savedVotersCount: Int,
    candidatesCount: Int,
    historyCount: Int,
    errorCount: Int,
    noticesRead: Boolean,
    onClose: () -> Unit,
    onOpenModal: (ActiveModal) -> Unit,
) {
    Surface(
        modifier = Modifier
            .width(310.dp)
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "মেনু",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                IconButton(onClick = onClose) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(DangerTint)
                            .border(1.dp, DangerBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = DangerRed, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                // Profile Card (Royal Navy-Indigo-Purple matching Screenshot 4)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(StepNavyStart, StepIndigoStart, StepIndigoEnd)))
                        .padding(13.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GoldLight),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = profile.name.trim().firstOrNull()?.uppercase() ?: "S",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        color = MidnightBar,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.labelLarge.copy(color = Color.White),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = profile.subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(color = EmeraldPale),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(onClick = { onOpenModal(ActiveModal.PROFILE_EDIT) }) {
                            Icon(Icons.Default.Edit, contentDescription = "প্রোফাইল পরিবর্তন", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color(0xFF041310).copy(alpha = 0.4f))
                            .border(1.dp, EmeraldPale.copy(alpha = 0.25f), RoundedCornerShape(11.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("ডাটা স্ট্যাটাস:", style = MaterialTheme.typography.labelSmall.copy(color = EmeraldPale))
                            Text(
                                text = if (loadedCount > 0) "প্রস্তুত" else "নির্বাচন করুন",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFDE047), fontWeight = FontWeight.Bold),
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("ক্যাশড জেলা (১৬ ডাটাবেজ):", style = MaterialTheme.typography.labelSmall.copy(color = EmeraldPale))
                            Text(
                                text = "${BanglaUtils.toBnNum(cachedDistrictCount)}টি",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFDE047), fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }

                // Active Seat Info Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(Brush.horizontalGradient(listOf(ActionSkyStart, ActionSkyEnd)))
                        .clickable { onOpenModal(ActiveModal.SEAT_INFO) }
                        .padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("সক্রিয় আসন / জেলা", style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(0.9f)))
                        Text(activeSeatLabel, style = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.Bold))
                        Text("মোট ${BanglaUtils.toBnNum(loadedCount)} জন ভোটার", style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(0.92f)))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text("তথ্য", style = MaterialTheme.typography.labelSmall.copy(color = ActionSkyStart, fontWeight = FontWeight.Bold))
                    }
                }

                DrawerGradientCard(
                    title = "১৬ ডাটাবেজ / ৬৪ জেলা লোডার",
                    subtitle = "সব সোর্স একত্রিত ও অফলাইন ক্যাশ",
                    icon = Icons.Default.CloudDownload,
                    gradient = listOf(Color(0xFF1D4ED8), Color(0xFF3B82F6)),
                    onClick = { onOpenModal(ActiveModal.PRELOAD) },
                )

                DrawerGradientCard(
                    title = "ম্যানিফেস্ট ও ডায়াগনস্টিকস",
                    subtitle = if (errorCount > 0) "${BanglaUtils.toBnNum(errorCount)}টি ত্রুটি/লগ দেখুন" else "ফাইল যাচাই, টাইমআউট ও Retry",
                    icon = Icons.Default.BugReport,
                    gradient = listOf(StepNavyStart, StepIndigoStart),
                    badgeCount = errorCount,
                    onClick = { onOpenModal(ActiveModal.DIAGNOSTICS) },
                )

                DrawerGradientCard(
                    title = "সংরক্ষিত প্রার্থী",
                    subtitle = "${BanglaUtils.toBnNum(candidatesCount)}টি প্রোফাইল ও মার্কা",
                    icon = Icons.Default.Star,
                    gradient = listOf(Color(0xFF4F46E5), Color(0xFF6366F1)),
                    onClick = { onOpenModal(ActiveModal.CANDIDATES) },
                )

                DrawerGradientCard(
                    title = "সংরক্ষিত ভোটার",
                    subtitle = "${BanglaUtils.toBnNum(savedVotersCount)} জন বুকমার্ক করা",
                    icon = Icons.Default.Bookmark,
                    gradient = listOf(ActionTealStart, Color(0xFF14B8A6)),
                    onClick = { onOpenModal(ActiveModal.SAVED_VOTERS) },
                )

                DrawerGradientCard(
                    title = "নোটিশ বোর্ড",
                    subtitle = if (noticesRead) "সব নোটিশ পড়া হয়েছে" else "৩টি নতুন আপডেট এসেছে",
                    icon = Icons.Default.Campaign,
                    gradient = listOf(DangerRose, Color(0xFFF43F5E)),
                    badgeCount = if (noticesRead) 0 else 3,
                    onClick = { onOpenModal(ActiveModal.NOTICES) },
                )

                DrawerGradientCard(
                    title = "তথ্য ও গতি",
                    subtitle = "সিস্টেমের সংক্ষিপ্ত তথ্য",
                    icon = Icons.Default.Speed,
                    gradient = listOf(ActionGreenStart, ActionGreenEnd),
                    onClick = { onOpenModal(ActiveModal.SPEED_INFO) },
                )

                DrawerGradientCard(
                    title = "যোগাযোগ",
                    subtitle = "সাপোর্ট ও তথ্য",
                    icon = Icons.Default.SupportAgent,
                    gradient = listOf(Color(0xFF15803D), Color(0xFF16A34A)),
                    onClick = { onOpenModal(ActiveModal.CONTACT) },
                )

                DrawerGradientCard(
                    title = "History",
                    subtitle = "${BanglaUtils.toBnNum(historyCount)}টি সাম্প্রতিক সার্চ",
                    icon = Icons.Default.History,
                    gradient = listOf(OrangeStart, OrangeEnd),
                    onClick = { onOpenModal(ActiveModal.HISTORY) },
                )

                DrawerGradientCard(
                    title = "Help",
                    subtitle = "ব্যবহার করার নিয়ম",
                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                    gradient = listOf(ActionPurpleStart, ActionPurpleEnd),
                    onClick = { onOpenModal(ActiveModal.HELP) },
                )

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun DrawerGradientCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    badgeCount: Int = 0,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(Brush.horizontalGradient(gradient))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(color = Color.White, fontSize = 13.5.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(0.9f)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = BanglaUtils.toBnNum(badgeCount.coerceAtMost(99)),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = GoldAccent,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
}
