package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.bangladesh.BangladeshData
import com.example.data.bangladesh.BanglaUtils
import com.example.data.model.SearchResultItem
import com.example.data.model.VoterRecord
import com.example.ui.theme.ActionBlueEnd
import com.example.ui.theme.ActionBlueStart
import com.example.ui.theme.ActionGreenEnd
import com.example.ui.theme.ActionGreenStart
import com.example.ui.theme.ActionPurpleEnd
import com.example.ui.theme.ActionPurpleStart
import com.example.ui.theme.ActionTealEnd
import com.example.ui.theme.ActionTealStart
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerDark
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPale
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldTint
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPale
import com.example.ui.theme.GoldTint
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateSoft
import com.example.ui.theme.SuccessBg
import com.example.ui.theme.SuccessBorder
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TealSoft
import com.example.ui.theme.TealText
import com.example.ui.theme.TealTint

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoterResultCard(
    item: SearchResultItem,
    isSaved: Boolean,
    isDarkMode: Boolean,
    onOpenSlip: (VoterRecord) -> Unit,
    onCopy: (VoterRecord) -> Unit,
    onShare: (VoterRecord) -> Unit,
    onShowFamily: (VoterRecord) -> Unit,
    onDownloadPng: (VoterRecord) -> Unit,
    onToggleBookmark: (VoterRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val r = item.row
    val (postcode, postOffice) = BanglaUtils.extractPostInfo(r)
    var expanded by remember(r.uniqueKey) { mutableStateOf(false) }
    var privacyMasked by remember(r.uniqueKey) { mutableStateOf(false) }

    val seatLabel = remember(r.district, r.upazila) {
        BangladeshData.BD_SEATS[r.district]?.entries?.firstOrNull { (_, ups) ->
            ups.any { up -> up == r.upazila }
        }?.key ?: "-"
    }

    val cardBg = if (isDarkMode) Color(0xFF141922) else Color.White
    val cardBorder = if (isDarkMode) Color(0xFF283244) else EmeraldSoft
    val nameColor = if (isDarkMode) Color.White else EmeraldPrimary
    val stripBg = if (isDarkMode) Color(0xFF1D2430) else Color(0xFFF3F6FB)
    val stripBorder = if (isDarkMode) Color(0xFF2C3648) else Color(0xFFE2E8F0)
    val stripLabelColor = if (isDarkMode) Color(0xFF60A5FA) else TealPrimary
    val stripValueColor = if (isDarkMode) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val detailBg = if (isDarkMode) Color(0xFF10151E) else Color.White
    val detailLabelColor = if (isDarkMode) Color(0xFF94A3B8) else SlateMuted
    val idBg = if (isDarkMode) Color(0xFF2E2610) else GoldPale
    val idBorder = if (isDarkMode) Color(0xFF856404) else Color(0xFFFCD34D)
    val idFg = if (isDarkMode) GoldLight else GoldDark
    val genderBg = if (isDarkMode) Color(0xFF172554) else EmeraldTint
    val genderBorder = if (isDarkMode) Color(0xFF2563EB).copy(alpha = 0.55f) else EmeraldPale
    val genderFg = if (isDarkMode) Color(0xFF93C5FD) else EmeraldPrimary
    val addrBg = if (isDarkMode) Color(0xFF292211) else GoldTint
    val addrBorder = if (isDarkMode) Color(0xFF785A18) else Color(0xFFFDE68A)
    val addrFg = if (isDarkMode) Color(0xFFFDE68A) else SlateSoft

    val wardBg = if (isDarkMode) Color(0xFF0D281E) else SuccessBg
    val wardBorder = if (isDarkMode) Color(0xFF065F46) else SuccessBorder
    val wardFg = if (isDarkMode) Color(0xFF34D399) else SuccessGreen

    val postBg = if (isDarkMode) Color(0xFF2B2110) else GoldTint
    val postBorder = if (isDarkMode) Color(0xFF855A14) else Color(0xFFFDE68A)
    val postFg = if (isDarkMode) Color(0xFFFBBF24) else GoldDark

    val officeBg = if (isDarkMode) Color(0xFF12233E) else EmeraldTint
    val officeBorder = if (isDarkMode) Color(0xFF1D4ED8) else EmeraldPale
    val officeFg = if (isDarkMode) Color(0xFF93C5FD) else EmeraldPrimary

    val displayVoterNo = if (privacyMasked) "••••••••••••" else r.voterNo.ifBlank { "-" }
    val displayDob = if (privacyMasked) "••/••/••••" else {
        if (r.age.isNotBlank()) "${r.dob.ifBlank { "-" }} (${BanglaUtils.toBnNum(r.age)} বছর)"
        else r.dob.ifBlank { "-" }
    }
    val displayDobShort = if (privacyMasked) "••/••/••••" else r.dob.ifBlank { "-" }
    val displayAge = if (privacyMasked) "••" else if (r.age.isNotBlank()) "${BanglaUtils.toBnNum(r.age)} বছর" else "-"
    val displaySerial = if (privacyMasked) "••••" else BanglaUtils.toBnNum(r.serial.ifBlank { "-" })
    val displayAddress = if (privacyMasked) "গোপন ঠিকানা (দেখতে চোখের আইকনে ট্যাপ করুন)" else r.address.ifBlank { "-" }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("voter_result_card"),
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.3.dp, cardBorder),
        shadowElevation = if (isDarkMode) 6.dp else 3.dp,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Top-right warm orange-amber corner ribbon (matches Screenshots 2 & 3)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(width = 52.dp, height = 22.dp)
                    .clip(RoundedCornerShape(bottomStart = 16.dp))
                    .background(Brush.linearGradient(listOf(GoldBright, Color(0xFFEA580C)))),
            )

            Column(modifier = Modifier.padding(14.dp)) {
                // Header: Name + Gender
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 42.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        text = r.name.ifBlank { "-" },
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = nameColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        ),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (r.gender.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(genderBg)
                                .border(1.dp, genderBorder, RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = r.gender,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = genderFg,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Gold ID badge (with real 1-tap Privacy Mask toggle) + source pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(idBg)
                            .border(1.dp, idBorder, RoundedCornerShape(999.dp))
                            .clickable { privacyMasked = !privacyMasked }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("privacy_mask_toggle"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Outlined.Badge, contentDescription = null, tint = idFg, modifier = Modifier.size(13.dp))
                            Text(
                                text = "ID: $displayVoterNo",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = idFg,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Icon(
                                imageVector = if (privacyMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (privacyMasked) "তথ্য দেখুন" else "তথ্য আড়াল করুন",
                                tint = idFg,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    if (r.sourceId.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isDarkMode) Color(0xFF1E1B4B) else TealTint)
                                .border(1.dp, if (isDarkMode) Color(0xFF4338CA) else TealSoft, RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = r.sourceId,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isDarkMode) Color(0xFFA5B4FC) else TealText,
                                ),
                            )
                        }
                    }
                }

                // Match status pills (matches Screenshot 2 & 3)
                if (item.hasN || item.hasF || item.hasM) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (item.allMatched) {
                                        if (isDarkMode) Color(0xFF0D281E) else Color(0xFFD1FAE5)
                                    } else {
                                        if (isDarkMode) Color(0xFF2B2110) else Color(0xFFFEF3C7)
                                    },
                                )
                                .border(
                                    1.dp,
                                    if (item.allMatched) {
                                        if (isDarkMode) Color(0xFF059669) else SuccessBorder
                                    } else {
                                        if (isDarkMode) Color(0xFFD97706) else Color(0xFFFCD34D)
                                    },
                                    RoundedCornerShape(999.dp),
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = if (item.allMatched) "✅ সব মিলেছে" else "⚠️ আংশিক মিল",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (item.allMatched) wardFg else postFg,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        if (item.hasN) MatchPill("নাম", item.mName, isDarkMode)
                        if (item.hasF) MatchPill("পিতা", item.mFather, isDarkMode)
                        if (item.hasM) MatchPill("মাতা", item.mMother, isDarkMode)
                    }
                }

                Spacer(Modifier.height(10.dp))

                InfoStrip(Icons.Outlined.Person, "পিতা / স্বামী", r.father.ifBlank { "-" }, stripBg, stripBorder, stripLabelColor, stripValueColor)
                InfoStrip(Icons.Outlined.Person, "মাতা", r.mother.ifBlank { "-" }, stripBg, stripBorder, stripLabelColor, stripValueColor)
                InfoStrip(Icons.Outlined.WorkOutline, "পেশা", r.occupation.ifBlank { "-" }, stripBg, stripBorder, stripLabelColor, stripValueColor)
                InfoStrip(Icons.Outlined.CalendarToday, "জন্ম তারিখ", displayDob, stripBg, stripBorder, stripLabelColor, stripValueColor)

                // Location 3-pill strip
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LocPill(
                        text = "ওয়ার্ড ${BanglaUtils.toBnNum(r.ward.ifBlank { "-" })}",
                        bg = wardBg,
                        border = wardBorder,
                        fg = wardFg,
                        modifier = Modifier.weight(1f),
                    )
                    LocPill(
                        text = "পোস্টকোড $postcode",
                        bg = postBg,
                        border = postBorder,
                        fg = postFg,
                        modifier = Modifier.weight(1f),
                    )
                    LocPill(
                        text = "ডাকঘর $postOffice",
                        bg = officeBg,
                        border = officeBorder,
                        fg = officeFg,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Address bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(addrBg)
                        .border(1.dp, addrBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Outlined.Home,
                        contentDescription = null,
                        tint = postFg,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp),
                    )
                    Text(
                        text = "ঠিকানা: $displayAddress",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = addrFg,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                        ),
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Expandable full-detail bar with blue left accent stripe (matching Screenshot 2)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(12.dp))
                        .background(stripBg)
                        .border(1.dp, stripBorder, RoundedCornerShape(12.dp)),
                ) {
                    if (expanded) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .fillMaxHeight()
                                .background(EmeraldBright),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = !expanded }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("toggle_voter_details_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = stripValueColor, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "সম্পূর্ণ তথ্য দেখুন",
                                    style = MaterialTheme.typography.labelLarge.copy(color = stripValueColor, fontWeight = FontWeight.Bold),
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "বিস্তারিত • PNG/JPG",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isDarkMode) Color(0xFFC084FC) else TealPrimary,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Icon(
                                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (expanded) "বিস্তারিত বন্ধ করুন" else "বিস্তারিত খুলুন",
                                    tint = if (isDarkMode) Color(0xFFC084FC) else TealPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(detailBg)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DetailPairRow("ক্রমিক নং", displaySerial, "লিঙ্গ", r.gender.ifBlank { "-" }, detailLabelColor, stripValueColor)
                                DetailPairRow("ভোটারের নাম", r.name.ifBlank { "-" }, "ভোটার নম্বর / ID", displayVoterNo, detailLabelColor, stripValueColor)
                                DetailPairRow("পিতা / স্বামী", r.father.ifBlank { "-" }, "মাতা", r.mother.ifBlank { "-" }, detailLabelColor, stripValueColor)
                                DetailPairRow("পেশা", r.occupation.ifBlank { "-" }, "জন্ম তারিখ", displayDobShort, detailLabelColor, stripValueColor)
                                DetailPairRow("বয়স", displayAge, "বিভাগ", r.division.ifBlank { "-" }, detailLabelColor, stripValueColor)
                                DetailPairRow("জেলা", r.district.ifBlank { "-" }, "আসন", seatLabel, detailLabelColor, stripValueColor)
                                DetailPairRow("উপজেলা", r.upazila.ifBlank { "-" }, "ইউনিয়ন / পৌরসভা", r.union.ifBlank { "-" }, detailLabelColor, stripValueColor)
                                DetailPairRow("ওয়ার্ড নং", BanglaUtils.toBnNum(r.ward.ifBlank { "-" }), "ডাকঘর", postOffice, detailLabelColor, stripValueColor)
                                DetailPairRow("পোস্টকোড", postcode, "এলাকা কোড", BanglaUtils.toBnNum(r.areaCode.ifBlank { "-" }), detailLabelColor, stripValueColor)
                                DetailPairRow("ভোটার এলাকা", r.village.ifBlank { "-" }, "ডাটা সোর্স", r.sourceId.ifBlank { "-" }, detailLabelColor, stripValueColor)

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(addrBg)
                                        .border(1.dp, addrBorder, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = "সম্পূর্ণ ঠিকানা",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = postFg,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                    Text(
                                        text = displayAddress,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = stripValueColor,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Brush.horizontalGradient(listOf(EmeraldPrimary, TealPrimary)))
                                        .clickable { onOpenSlip(r) }
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "ভোটার স্লিপ খুলুন (PNG ডাউনলোড / শেয়ার)",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Action buttons row + Star bookmark (matches Screenshot 3)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PillActionButton("সব কপি", Icons.Default.ContentCopy, listOf(ActionGreenStart, ActionGreenEnd)) { onCopy(r) }
                        PillActionButton("শেয়ার", Icons.Default.Share, listOf(ActionTealStart, ActionTealEnd)) { onShare(r) }
                        PillActionButton("পরিবার", Icons.Default.FamilyRestroom, listOf(ActionPurpleStart, ActionPurpleEnd)) { onShowFamily(r) }
                        PillActionButton("ডাউনলোড", Icons.Default.Download, listOf(ActionBlueStart, ActionBlueEnd)) { onDownloadPng(r) }
                    }

                    IconButton(
                        onClick = { onToggleBookmark(r) },
                        modifier = Modifier.testTag("bookmark_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (isSaved) idBg else stripBg)
                                .border(1.5.dp, if (isSaved) GoldBright else stripBorder, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (isSaved) "বুকমার্ক সরান" else "সংরক্ষণ করুন",
                                tint = if (isSaved) idFg else SlateMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchPill(label: String, matched: Boolean, isDarkMode: Boolean) {
    val bg = if (matched) {
        if (isDarkMode) Color(0xFF0D281E) else Color(0xFFD1FAE5)
    } else {
        if (isDarkMode) Color(0xFF3A1519) else Color(0xFFFEE2E2)
    }
    val border = if (matched) {
        if (isDarkMode) Color(0xFF059669) else SuccessBorder
    } else {
        if (isDarkMode) Color(0xFFDC2626) else DangerBorder
    }
    val fg = if (matched) {
        if (isDarkMode) Color(0xFF34D399) else SuccessGreen
    } else {
        if (isDarkMode) Color(0xFFFCA5A5) else DangerDark
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = "${if (matched) "✓" else "✕"} $label",
            style = MaterialTheme.typography.labelSmall.copy(
                color = fg,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

@Composable
private fun InfoStrip(
    icon: ImageVector,
    label: String,
    value: String,
    bg: Color,
    border: Color,
    labelColor: Color,
    valueColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = labelColor,
            modifier = Modifier.size(16.dp).padding(top = 2.dp),
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = labelColor,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = valueColor,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
private fun LocPill(
    text: String,
    bg: Color,
    border: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(11.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = fg,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PillActionButton(
    label: String,
    icon: ImageVector,
    gradient: List<Color>,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Brush.horizontalGradient(gradient))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

@Composable
private fun DetailPairRow(
    labelLeft: String,
    valueLeft: String,
    labelRight: String,
    valueRight: String,
    labelColor: Color,
    valueColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = labelLeft,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = labelColor,
                    fontSize = 11.sp,
                ),
            )
            Text(
                text = valueLeft,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = valueColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                ),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = labelRight,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = labelColor,
                    fontSize = 11.sp,
                ),
            )
            Text(
                text = valueRight,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = valueColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                ),
            )
        }
    }
}
