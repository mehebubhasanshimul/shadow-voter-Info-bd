package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.bangladesh.BanglaUtils
import com.example.data.model.CandidateProfile
import com.example.data.model.DistrictManifestSummary
import com.example.data.model.LoadErrorEntry
import com.example.data.model.LoaderConfig
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.VerificationStatus
import com.example.data.model.VoterRecord
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerDark
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerTint
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldTint
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldPale
import com.example.ui.theme.GoldTint
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateSoft
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.TealDark
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TealSoft
import com.example.ui.theme.TealTint
import com.example.ui.theme.TextDim
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.ActiveModal
import com.example.ui.viewmodel.MainUiState

@Composable
fun AppModalHost(
    state: MainUiState,
    savedVoters: List<VoterRecord>,
    candidates: List<CandidateProfile>,
    history: List<SearchHistoryEntry>,
    manifests: List<DistrictManifestSummary>,
    errors: List<LoadErrorEntry>,
    cachedDistrictCount: Int,
    onDismiss: () -> Unit,
    onStartPreload: () -> Unit,
    onStopPreload: () -> Unit,
    onUseAllCached: () -> Unit,
    onRefreshCurrentDistrict: () -> Unit,
    onRetryUnions: () -> Unit,
    onRetryFailedChunks: () -> Unit,
    onClearErrors: () -> Unit,
    onSaveConfig: (LoaderConfig) -> Unit,
    onAddCandidate: (String, String) -> Unit,
    onDeleteCandidate: (Long) -> Unit,
    onRemoveSavedVoter: (String) -> Unit,
    onApplyHistory: (SearchHistoryEntry) -> Unit,
    onClearHistory: () -> Unit,
    onSaveProfile: (String, String) -> Unit,
    onDownloadPng: (VoterRecord) -> Unit,
    onShareSlipPng: (VoterRecord) -> Unit,
) {
    if (state.activeModal == ActiveModal.NONE) return

    val title = when (state.activeModal) {
        ActiveModal.PRELOAD -> "🌐 ১৬ ডাটাবেজ / ৬৪ জেলা লোডার"
        ActiveModal.DIAGNOSTICS -> "🛠️ ম্যানিফেস্ট ও ডায়াগনস্টিকস"
        ActiveModal.SEAT_INFO -> "সক্রিয় আসন ও জেলার তথ্য"
        ActiveModal.CANDIDATES -> "⭐ সংরক্ষিত প্রার্থী ও মার্কা"
        ActiveModal.SAVED_VOTERS -> "👤 সংরক্ষিত ভোটার তালিকা"
        ActiveModal.NOTICES -> "📢 নোটিশ বোর্ড"
        ActiveModal.SPEED_INFO -> "⚡ তথ্য ও গতি"
        ActiveModal.CONTACT -> "💬 যোগাযোগ ও সাপোর্ট"
        ActiveModal.HISTORY -> "🧾 সাম্প্রতিক সার্চ (History)"
        ActiveModal.HELP -> "❓ ব্যবহার করার নিয়ম"
        ActiveModal.PROFILE_EDIT -> "প্রোফাইল সেটিংস"
        ActiveModal.VOTER_SLIP -> "🧾 সম্পূর্ণ ভোটার তথ্য ও স্লিপ"
        ActiveModal.FAMILY -> "👪 সম্ভাব্য পরিবার (${BanglaUtils.toBnNum(state.familyMembers.size)} জন)"
        ActiveModal.NONE -> ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 10.dp,
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceAlt)
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = EmeraldDark,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(DangerTint)
                                .border(1.dp, DangerBorder, RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = DangerRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                HorizontalDivider(color = EmeraldBorder)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (state.activeModal) {
                        ActiveModal.PRELOAD -> PreloadDialogBody(
                            state = state,
                            onStart = onStartPreload,
                            onStop = onStopPreload,
                            onUseCached = {
                                onUseAllCached()
                                onDismiss()
                            },
                        )
                        ActiveModal.DIAGNOSTICS -> DiagnosticsDialogBody(
                            state = state,
                            manifests = manifests,
                            errors = errors,
                            onRetryUnions = onRetryUnions,
                            onRefreshCurrent = onRefreshCurrentDistrict,
                            onRetryFailed = onRetryFailedChunks,
                            onClearErrors = onClearErrors,
                            onSaveConfig = onSaveConfig,
                        )
                        ActiveModal.SEAT_INFO -> SeatInfoBody(state)
                        ActiveModal.CANDIDATES -> CandidatesBody(candidates, onAddCandidate, onDeleteCandidate)
                        ActiveModal.SAVED_VOTERS -> SavedVotersBody(savedVoters, onRemoveSavedVoter)
                        ActiveModal.NOTICES -> NoticesBody()
                        ActiveModal.SPEED_INFO -> SpeedInfoBody(state, cachedDistrictCount, errors.size)
                        ActiveModal.CONTACT -> ContactBody()
                        ActiveModal.HISTORY -> HistoryBody(history, onApplyHistory, onClearHistory)
                        ActiveModal.HELP -> HelpBody()
                        ActiveModal.PROFILE_EDIT -> ProfileEditBody(state.userProfile.name, state.userProfile.subtitle, onSaveProfile)
                        ActiveModal.VOTER_SLIP -> state.selectedVoterForModal?.let { voter ->
                            VoterSlipBody(
                                voter = voter,
                                activeCandidate = candidates.firstOrNull(),
                                onDownloadPng = { onDownloadPng(voter) },
                                onShareSlip = { onShareSlipPng(voter) },
                            )
                        }
                        ActiveModal.FAMILY -> FamilyBody(state.familyMembers)
                        ActiveModal.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun PreloadDialogBody(
    state: MainUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onUseCached: () -> Unit,
) {
    val p = state.preloadProgress
    Text(
        text = "এখান থেকে ১৬টি ডাটাবেজ (Bangladesh-voter-database-1 থেকে 16) এবং main মিরর একত্রিত করে সব জেলার ডাটা আপনার ডিভাইসের Room অফলাইন ক্যাশে সংরক্ষণ করতে পারবেন।",
        style = MaterialTheme.typography.bodyMedium.copy(color = SlateSoft),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceAlt)
            .border(1.dp, EmeraldBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = p.statusMessage,
            style = MaterialTheme.typography.labelLarge.copy(color = EmeraldPrimary),
        )
        if (p.running || p.currentIndex > 0) {
            LinearProgressIndicator(
                progress = { (p.currentIndex.toFloat() / p.totalDistricts.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                color = EmeraldBright,
                trackColor = EmeraldBorder,
            )
            Text(
                text = "সফল: ${BanglaUtils.toBnNum(p.succeededDistricts)} | ব্যর্থ: ${BanglaUtils.toBnNum(p.failedDistricts)} | রেকর্ড: ${BanglaUtils.toBnNum(p.totalRecordsCached)}",
                style = MaterialTheme.typography.labelSmall.copy(color = TextDim),
            )
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = onStop,
            enabled = p.running,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("⏹️ থামুন")
        }
        Button(
            onClick = onStart,
            enabled = !p.running,
            modifier = Modifier.weight(1.3f).height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
        ) {
            Text("🚀 সব জেলা লোড শুরু", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }

    OutlinedButton(
        onClick = onUseCached,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TealSoft),
    ) {
        Text("⚡ ক্যাশ করা সব জেলা একত্রিত করুন", color = TealDark, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DiagnosticsDialogBody(
    state: MainUiState,
    manifests: List<DistrictManifestSummary>,
    errors: List<LoadErrorEntry>,
    onRetryUnions: () -> Unit,
    onRefreshCurrent: () -> Unit,
    onRetryFailed: () -> Unit,
    onClearErrors: () -> Unit,
    onSaveConfig: (LoaderConfig) -> Unit,
) {
    var conc by remember(state.loaderConfig) { mutableFloatStateOf(state.loaderConfig.maxConcurrency.toFloat()) }
    var timeout by remember(state.loaderConfig) { mutableFloatStateOf(state.loaderConfig.readTimeoutSeconds.toFloat()) }
    var retries by remember(state.loaderConfig) { mutableFloatStateOf(state.loaderConfig.maxRetries.toFloat()) }

    // 1. bd_unions.js status
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (state.unionState.remoteLoaded) EmeraldTint else GoldTint)
            .border(1.dp, if (state.unionState.remoteLoaded) EmeraldSoft else Color(0xFFFDE68A), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("bd_unions.js স্ট্যাটাস", style = MaterialTheme.typography.labelLarge.copy(color = EmeraldDark))
            OutlinedButton(
                onClick = onRetryUnions,
                shape = RoundedCornerShape(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("রিফ্রেশ", style = MaterialTheme.typography.labelSmall)
            }
        }
        Text(state.unionState.statusLabel, style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.SemiBold))
        Text(
            "জেলা: ${BanglaUtils.toBnNum(state.unionState.totalDistricts)} | ইউনিয়ন: ${BanglaUtils.toBnNum(state.unionState.totalUnions)} | লোকাল: ${if (state.unionState.localLoaded) "হ্যাঁ" else "না"} | রিমোট: ${if (state.unionState.remoteLoaded) "হ্যাঁ" else "না"}",
            style = MaterialTheme.typography.labelSmall.copy(color = TextDim),
        )
        state.unionState.errorMessage?.let { msg ->
            Text("ত্রুটি: $msg", style = MaterialTheme.typography.labelSmall.copy(color = DangerDark))
        }
    }

    // 2. Loader Config Controls (fixes hardcoded 24 workers & 10s timeout)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceAlt)
            .border(1.dp, EmeraldBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("লোডার ইঞ্জিন কনফিগারেশন (১৬ ডাটাবেজ)", style = MaterialTheme.typography.labelLarge.copy(color = EmeraldDark))
        Text("সমান্তরাল Worker সংখ্যা: ${BanglaUtils.toBnNum(conc.toInt())}টি (আগে ছিল ২৪টি)", style = MaterialTheme.typography.labelSmall.copy(color = SlateSoft))
        Slider(
            value = conc,
            onValueChange = { conc = it },
            valueRange = 2f..6f,
            steps = 3,
            colors = SliderDefaults.colors(thumbColor = EmeraldPrimary, activeTrackColor = EmeraldBright),
        )
        Text("Chunk Timeout: ${BanglaUtils.toBnNum(timeout.toInt())} সেকেন্ড (আগে ছিল ১০s)", style = MaterialTheme.typography.labelSmall.copy(color = SlateSoft))
        Slider(
            value = timeout,
            onValueChange = { timeout = it },
            valueRange = 10f..45f,
            colors = SliderDefaults.colors(thumbColor = TealPrimary, activeTrackColor = TealPrimary),
        )
        Text("পুনঃচেষ্টা (Retry): ${BanglaUtils.toBnNum(retries.toInt())} বার", style = MaterialTheme.typography.labelSmall.copy(color = SlateSoft))
        Slider(
            value = retries,
            onValueChange = { retries = it },
            valueRange = 1f..5f,
            steps = 3,
            colors = SliderDefaults.colors(thumbColor = GoldAccent, activeTrackColor = GoldAccent),
        )
        Button(
            onClick = {
                onSaveConfig(
                    state.loaderConfig.copy(
                        maxConcurrency = conc.toInt(),
                        readTimeoutSeconds = timeout.toInt(),
                        maxRetries = retries.toInt(),
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
        ) {
            Text("সেটিংস সংরক্ষণ করুন", color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }

    // 3. Action bar for retry / full re-sync
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onRetryFailed,
            enabled = !state.isRetryingErrors && errors.any { it.url.startsWith("http") && it.errorType != "MISSING" },
            modifier = Modifier.weight(1f).height(46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TealDark),
        ) {
            if (state.isRetryingErrors) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text("ব্যর্থ ফাইল Retry", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
        OutlinedButton(
            onClick = onRefreshCurrent,
            enabled = state.filter.district.isNotBlank() && !state.loaderProgress.active,
            modifier = Modifier.weight(1f).height(46.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("জেলা ফুল সিঙ্ক", style = MaterialTheme.typography.labelMedium)
        }
    }

    // 4. Per-district Manifest Summary & Per-source Reports
    Text(
        text = "জেলা ম্যানিফেস্ট রিপোর্ট (${BanglaUtils.toBnNum(manifests.size)}টি)",
        style = MaterialTheme.typography.titleSmall.copy(color = EmeraldDark),
    )
    if (manifests.isEmpty()) {
        Text(
            text = "এখনও কোনো জেলার ম্যানিফেস্ট যাচাই করা হয়নি।",
            style = MaterialTheme.typography.bodySmall.copy(color = SlateMuted),
        )
    } else {
        manifests.take(10).forEach { m ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(
                        1.dp,
                        when (m.status) {
                            VerificationStatus.VERIFIED -> EmeraldSoft
                            VerificationStatus.ADAPTIVE -> TealSoft
                            VerificationStatus.PARTIAL -> Color(0xFFFDE68A)
                            else -> DangerBorder
                        },
                        RoundedCornerShape(12.dp),
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(m.district, style = MaterialTheme.typography.labelLarge.copy(color = EmeraldDark))
                    Text(
                        m.status.labelBn,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = when (m.status) {
                                VerificationStatus.VERIFIED -> EmeraldPrimary
                                VerificationStatus.ADAPTIVE -> TealDark
                                VerificationStatus.PARTIAL -> GoldDark
                                else -> DangerDark
                            },
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                Text(
                    "সোর্স: ${BanglaUtils.toBnNum(m.sourcesSucceeded)}/${BanglaUtils.toBnNum(m.sourcesFound)} (মোট চেক: ${BanglaUtils.toBnNum(m.totalSourcesChecked)}) | ফাইল: ${BanglaUtils.toBnNum(m.loadedFiles)}/${BanglaUtils.toBnNum(m.expectedFiles)}",
                    style = MaterialTheme.typography.labelSmall.copy(color = SlateSoft),
                )
                Text(
                    "রেকর্ড (মোট/ইউনিক): ${BanglaUtils.toBnNum(m.totalRawRecords)}/${BanglaUtils.toBnNum(m.uniqueRecords)} | ত্রুটি: ${BanglaUtils.toBnNum(m.failedFiles)} | 404: ${BanglaUtils.toBnNum(m.notFoundFiles)} | ${BanglaUtils.toBnNum(m.durationMs)}ms",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextDim),
                )
                if (m.sourceReports.isNotEmpty()) {
                    m.sourceReports.forEach { sr ->
                        Text(
                            "• ${sr.sourceId} (${sr.discoveryMode}): meta ${sr.loadedMetaCount}/${sr.expectedMetaCount}, sample ${sr.loadedSampleCount}/${sr.expectedSampleCount}, data ${sr.loadedDataChunks}/${sr.expectedDataChunks}, rows=${sr.recordsParsed}, err=${sr.failedCount}${if (sr.mirrorUsed) " [mirror]" else ""}",
                            style = MaterialTheme.typography.labelSmall.copy(color = SlateMuted, fontSize = 10.5.sp),
                        )
                    }
                }
            }
        }
    }

    // 5. Explicit Error Logs (replaces silent empty catch(e){})
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "ত্রুটি ও ডায়াগনস্টিক লগ (${BanglaUtils.toBnNum(errors.size)}টি)",
            style = MaterialTheme.typography.titleSmall.copy(color = DangerDark),
        )
        if (errors.isNotEmpty()) {
            OutlinedButton(
                onClick = onClearErrors,
                shape = RoundedCornerShape(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp),
            ) {
                Text("মুছুন", style = MaterialTheme.typography.labelSmall.copy(color = DangerRed))
            }
        }
    }
    if (errors.isEmpty()) {
        Text(
            text = "✅ কোনো রেকর্ডকৃত ত্রুটি নেই।",
            style = MaterialTheme.typography.bodySmall.copy(color = EmeraldPrimary),
        )
    } else {
        errors.take(40).forEach { e ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DangerBg)
                    .border(1.dp, DangerBorder, RoundedCornerShape(10.dp))
                    .padding(9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "${e.district} • ${e.sourceId} (${e.fileType})",
                        style = MaterialTheme.typography.labelSmall.copy(color = DangerDark, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        e.httpCode?.let { "HTTP $it" } ?: e.errorType,
                        style = MaterialTheme.typography.labelSmall.copy(color = DangerRed, fontWeight = FontWeight.Bold),
                    )
                }
                Text(e.message, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                Text(
                    e.url,
                    style = MaterialTheme.typography.labelSmall.copy(color = SlateMuted, fontSize = 10.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SeatInfoBody(state: MainUiState) {
    InfoPair("বিভাগ", state.filter.division.ifBlank { "সকল বিভাগ" })
    InfoPair("জেলা", state.filter.district.ifBlank { "সকল ক্যাশড জেলা" })
    InfoPair("আসন", state.filter.seat.ifBlank { "সকল আসন" })
    InfoPair("উপজেলা", state.filter.upazila.ifBlank { "সকল উপজেলা" })
    InfoPair("লোডকৃত মোট ভোটার", "${BanglaUtils.toBnNum(state.loadedRecordsCount)} জন")
    state.activeManifest?.let { m ->
        InfoPair("যাচাই স্ট্যাটাস", m.status.labelBn)
        InfoPair("একত্রিত সোর্স", "${BanglaUtils.toBnNum(m.sourcesSucceeded)}/${BanglaUtils.toBnNum(m.sourcesFound)}")
    }
}

@Composable
private fun CandidatesBody(
    candidates: List<CandidateProfile>,
    onAdd: (String, String) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var symbol by remember { mutableStateOf("") }

    if (candidates.isEmpty()) {
        Text("কোনো প্রার্থী সংরক্ষিত নেই।", style = MaterialTheme.typography.bodyMedium.copy(color = SlateMuted))
    } else {
        candidates.forEach { c ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EmeraldTint)
                    .border(1.dp, EmeraldSoft, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(c.name, style = MaterialTheme.typography.titleSmall.copy(color = EmeraldDark))
                    Text("মার্কা: ${c.symbol}", style = MaterialTheme.typography.bodySmall.copy(color = EmeraldPrimary))
                }
                IconButton(onClick = { onDelete(c.id) }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "মুছুন", tint = DangerRed)
                }
            }
        }
    }

    HorizontalDivider(color = EmeraldBorder)

    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("প্রার্থীর নাম") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
    )
    OutlinedTextField(
        value = symbol,
        onValueChange = { symbol = it },
        label = { Text("মার্কা / প্রতীক") },
        placeholder = { Text("যেমন: ধানের শীষ / দাঁড়িপাল্লা / হাতপাখা") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
    )
    Button(
        onClick = {
            if (name.isNotBlank()) {
                onAdd(name, symbol)
                name = ""
                symbol = ""
            }
        },
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
    ) {
        Text("+ প্রার্থী সংরক্ষণ করুন", color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SavedVotersBody(
    savedVoters: List<VoterRecord>,
    onRemove: (String) -> Unit,
) {
    if (savedVoters.isEmpty()) {
        Text(
            "এখনও কোনো ভোটার বুকমার্ক করা হয়নি। কার্ডের ডান কোণের ★ বাটনে চাপ দিন।",
            style = MaterialTheme.typography.bodyMedium.copy(color = SlateMuted),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        )
        return
    }
    savedVoters.forEach { r ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceAlt)
                .border(1.dp, EmeraldBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(r.name, style = MaterialTheme.typography.titleSmall.copy(color = EmeraldPrimary))
                Text("পিতা: ${r.father.ifBlank { "-" }} | ID: ${r.voterNo.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                Text(r.address.ifBlank { "-" }, style = MaterialTheme.typography.labelSmall.copy(color = SlateMuted))
            }
            IconButton(onClick = { onRemove(r.uniqueKey) }) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "বাদ দিন", tint = DangerRed)
            }
        }
    }
}

@Composable
private fun NoticesBody() {
    NoticeCard(
        title = "১৬টি ডাটাবেজ ও পূর্ণ ম্যানিফেস্ট আপডেট",
        body = "Bangladesh-voter-database-1 থেকে 16 এবং main মিরর থেকে সব পাওয়া সোর্স একত্রিত করে ডেটা লোড ও ডুপ্লিকেট বাদ দেওয়া হচ্ছে।",
    )
    NoticeCard(
        title = "ত্রুটি লগ ও অ্যাডাপটিভ চাঙ্ক ডিসকভারি",
        body = "কোনো ফাইল ব্যর্থ হলে তা নীরবে এড়িয়ে না গিয়ে ডায়াগনস্টিকস প্যানেলে দেখানো হয়, এবং ১০০০ চাঙ্ক সীমা ছাড়িয়েও স্বয়ংক্রিয়ভাবে ডাটা লোড হয়।",
    )
    NoticeCard(
        title = "অনুসন্ধান ভিত্তিক প্রাইভেসি মোড",
        body = "অনুসন্ধান বাটনে ক্লিক না করা পর্যন্ত কোনো ভোটার তালিকা প্রদর্শিত হবে না।",
    )
}

@Composable
private fun NoticeCard(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceAlt)
            .border(1.dp, EmeraldBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall.copy(color = EmeraldPrimary))
        Text(body, style = MaterialTheme.typography.bodySmall.copy(color = SlateSoft))
    }
}

@Composable
private fun SpeedInfoBody(state: MainUiState, cachedDistrictCount: Int, errorCount: Int) {
    InfoPair("ডাটাবেজ সোর্স", "১৬টি ডাটাবেজ (raw + github.io + main)")
    InfoPair("সমান্তরাল Worker", "${BanglaUtils.toBnNum(state.loaderConfig.maxConcurrency)}টি (Semaphore নিয়ন্ত্রিত)")
    InfoPair("Timeout ও Retry", "${BanglaUtils.toBnNum(state.loaderConfig.readTimeoutSeconds)}s / ${BanglaUtils.toBnNum(state.loaderConfig.maxRetries)} বার")
    InfoPair("সর্বশেষ জেলা লোড সময়", "${BanglaUtils.toBnNum(state.lastLoadMs)} মিলিসেকেন্ড")
    InfoPair("সর্বশেষ সার্চ সময়", "${BanglaUtils.toBnNum(state.lastSearchMs)} মিলিসেকেন্ড")
    InfoPair("বর্তমান রেকর্ডের সংখ্যা", "${BanglaUtils.toBnNum(state.loadedRecordsCount)} জন")
    InfoPair("ক্যাশ করা জেলা", "${BanglaUtils.toBnNum(cachedDistrictCount)} টি")
    InfoPair("রেকর্ডকৃত ত্রুটি লগ", "${BanglaUtils.toBnNum(errorCount)} টি")
}

@Composable
private fun ContactBody() {
    Text(
        "যেকোনো কারিগরি সহায়তা বা ডাটা আপডেটের জন্য সিস্টেম অ্যাডমিনের সাথে যোগাযোগ করুন।",
        style = MaterialTheme.typography.bodyMedium.copy(color = SlateSoft),
    )
    Text(
        "তথ্যসূত্র: চূড়ান্ত ভোটার তালিকা ২০২৭-১১-২৪ | SHADOW VOTER INFORMATION",
        style = MaterialTheme.typography.labelSmall.copy(color = TextDim),
    )
}

@Composable
private fun HistoryBody(
    history: List<SearchHistoryEntry>,
    onApply: (SearchHistoryEntry) -> Unit,
    onClear: () -> Unit,
) {
    if (history.isEmpty()) {
        Text("কোনো সাম্প্রতিক সার্চ হিস্ট্রি নেই।", style = MaterialTheme.typography.bodyMedium.copy(color = SlateMuted))
        return
    }
    history.forEach { h ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceAlt)
                .border(1.dp, EmeraldBorder, RoundedCornerShape(12.dp))
                .clickable { onApply(h) }
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                h.name.ifBlank { h.father.ifBlank { h.voterNo } },
                style = MaterialTheme.typography.titleSmall.copy(color = EmeraldPrimary),
            )
            Text(
                "${h.district.ifBlank { "সকল জেলা" }} ${if (h.upazila.isNotBlank()) "• ${h.upazila}" else ""} (${h.timeLabel})",
                style = MaterialTheme.typography.labelSmall.copy(color = TextDim),
            )
        }
    }
    OutlinedButton(
        onClick = onClear,
        modifier = Modifier.fillMaxWidth().height(44.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text("সব হিস্ট্রি মুছুন", color = DangerRed)
    }
}

@Composable
private fun HelpBody() {
    val steps = listOf(
        "১. প্রথমে বিভাগ ও জেলা নির্বাচন করুন — ১৬টি ডাটাবেজ ও main মিরর থেকে সব পাওয়া সোর্স একত্রিত করে ডাটা লোড হবে।",
        "২. প্রয়োজনে আসন, উপজেলা ও ইউনিয়ন নির্বাচন করুন।",
        "৩. নাম, পিতার নাম, মাতার নাম বা অন্য ফিল্টার দিয়ে অনুসন্ধান করুন বাটনে চাপ দিন।",
        "৪. প্রতিটি কার্ড থেকে কপি, শেয়ার, পরিবার অনুসন্ধান এবং PNG ভোটার স্লিপ সংরক্ষণ/শেয়ার করতে পারবেন।",
        "৫. কোনো ফাইল বা রিমোট ইউনিয়ন লোড ব্যর্থ হলে উপরের বাগ আইকনে চাপ দিয়ে ডায়াগনস্টিকস দেখুন ও পুনঃচেষ্টা করুন।",
    )
    steps.forEach {
        Text(it, style = MaterialTheme.typography.bodyMedium.copy(color = SlateSoft))
    }
}

@Composable
private fun ProfileEditBody(
    initialName: String,
    initialSub: String,
    onSave: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var sub by remember { mutableStateOf(initialSub) }

    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("নাম") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
    )
    OutlinedTextField(
        value = sub,
        onValueChange = { sub = it },
        label = { Text("তথ্য / পদবি") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
    )
    Button(
        onClick = { onSave(name, sub) },
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
    ) {
        Text("সেভ করুন", color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun VoterSlipBody(
    voter: VoterRecord,
    activeCandidate: CandidateProfile?,
    onDownloadPng: () -> Unit,
    onShareSlip: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceAlt)
            .border(1.5.dp, EmeraldBright, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            "SHADOW VOTER INFORMATION — ভোটার স্লিপ",
            style = MaterialTheme.typography.titleSmall.copy(color = EmeraldDark, fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        HorizontalDivider(color = SlateBorder)
        if (activeCandidate != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(EmeraldTint)
                    .border(1.dp, EmeraldSoft, RoundedCornerShape(10.dp))
                    .padding(8.dp),
            ) {
                Text(
                    "প্রার্থী: ${activeCandidate.name}  |  মার্কা: ${activeCandidate.symbol}",
                    style = MaterialTheme.typography.labelLarge.copy(color = EmeraldPrimary),
                )
            }
        }
        InfoPair("নাম", "${voter.name.ifBlank { "-" }}${if (voter.nameEn.isNotBlank()) " (${voter.nameEn})" else ""}")
        InfoPair("পিতা", "${voter.father.ifBlank { "-" }}${if (voter.fatherEn.isNotBlank()) " (${voter.fatherEn})" else ""}")
        InfoPair("মাতা", "${voter.mother.ifBlank { "-" }}${if (voter.motherEn.isNotBlank()) " (${voter.motherEn})" else ""}")
        InfoPair("ভোটার নম্বর (ID)", voter.voterNo.ifBlank { "-" })
        InfoPair("ক্রমিক / ওয়ার্ড", "${BanglaUtils.toBnNum(voter.serial.ifBlank { "-" })} / ${BanglaUtils.toBnNum(voter.ward.ifBlank { "-" })}")
        InfoPair("পেশা", voter.occupation.ifBlank { "-" })
        InfoPair("জন্ম তারিখ / বয়স", "${voter.dob.ifBlank { "-" }} (${BanglaUtils.toBnNum(voter.age.ifBlank { "-" })} বছর)")
        InfoPair("লিঙ্গ", voter.gender.ifBlank { "-" })
        InfoPair("ঠিকানা", voter.address.ifBlank { "-" })
        InfoPair("এলাকা কোড / সোর্স", "${voter.areaCode.ifBlank { "-" }} / ${voter.sourceId.ifBlank { "-" }}")
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = onShareSlip,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("শেয়ার")
        }
        Button(
            onClick = onDownloadPng,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
        ) {
            Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("PNG সেভ", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FamilyBody(members: List<VoterRecord>) {
    if (members.isEmpty()) {
        Text(
            "একই ঠিকানা বা পিতা-মাতার অন্য কোনো সদস্য খুঁজে পাওয়া যায়নি।",
            style = MaterialTheme.typography.bodyMedium.copy(color = SlateMuted),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        )
        return
    }
    members.forEach { m ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceAlt)
                .border(1.dp, EmeraldBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("${m.name} (${m.gender.ifBlank { "-" }})", style = MaterialTheme.typography.titleSmall.copy(color = EmeraldPrimary))
            Text("পিতা: ${m.father.ifBlank { "-" }} | মাতা: ${m.mother.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
            Text(
                "ID: ${m.voterNo.ifBlank { "-" }} | জন্ম: ${m.dob.ifBlank { "-" }} | বয়স: ${BanglaUtils.toBnNum(m.age.ifBlank { "-" })}",
                style = MaterialTheme.typography.labelSmall.copy(color = SlateMuted),
            )
        }
    }
}

@Composable
private fun InfoPair(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelLarge.copy(color = TealDark),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
            modifier = Modifier.weight(1f),
        )
    }
}
