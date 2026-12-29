package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.bangladesh.BangladeshData
import com.example.data.bangladesh.BanglaUtils
import com.example.data.model.CandidateProfile
import com.example.data.model.ClockState
import com.example.data.model.DistrictManifestSummary
import com.example.data.model.LoadErrorEntry
import com.example.data.model.LoaderConfig
import com.example.data.model.LoaderProgress
import com.example.data.model.PreloadProgress
import com.example.data.model.SearchFilter
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.SearchResultItem
import com.example.data.model.UnionLoadState
import com.example.data.model.UserProfile
import com.example.data.model.VoterRecord
import com.example.data.repository.VoterRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ActiveModal {
    NONE,
    PRELOAD,
    DIAGNOSTICS,
    SEAT_INFO,
    CANDIDATES,
    SAVED_VOTERS,
    NOTICES,
    SPEED_INFO,
    CONTACT,
    HISTORY,
    HELP,
    PROFILE_EDIT,
    VOTER_SLIP,
    FAMILY,
}

data class MainUiState(
    val clock: ClockState = BanglaUtils.getClockState(),
    val filter: SearchFilter = SearchFilter(),
    val extraOpen: Boolean = false,
    val divisions: List<String> = BangladeshData.BD_DATA.keys.toList(),
    val districtOptions: List<String> = BangladeshData.ALL_DISTRICTS,
    val seatOptions: List<String> = emptyList(),
    val upazilaOptions: List<String> = emptyList(),
    val unionOptions: List<String> = emptyList(),
    val unionState: UnionLoadState = UnionLoadState(),
    val loadedRecordsCount: Int = 0,
    val statusText: String = "প্রস্তুত — বিভাগ ও জেলা নির্বাচন করুন",
    val lastLoadMs: Long = 0L,
    val lastSearchMs: Long = 0L,
    val hasSearched: Boolean = false,
    val isSearching: Boolean = false,
    val results: List<SearchResultItem> = emptyList(),
    val shownCount: Int = 50,
    val loaderProgress: LoaderProgress = LoaderProgress(),
    val preloadProgress: PreloadProgress = PreloadProgress(),
    val activeManifest: DistrictManifestSummary? = null,
    val loaderConfig: LoaderConfig = LoaderConfig(),
    val userProfile: UserProfile = UserProfile(),
    val noticesRead: Boolean = false,
    val activeModal: ActiveModal = ActiveModal.NONE,
    val selectedVoterForModal: VoterRecord? = null,
    val familyMembers: List<VoterRecord> = emptyList(),
    val snackMessage: String? = null,
    val isRetryingErrors: Boolean = false,
    val isDarkMode: Boolean = false,
    val searchScrollTrigger: Int = 0,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VoterRepository(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val savedVoters: StateFlow<List<VoterRecord>> = repository.savedVoters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val candidates: StateFlow<List<CandidateProfile>> = repository.candidates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntry>> = repository.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allManifests: StateFlow<List<DistrictManifestSummary>> = repository.allManifests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentErrors: StateFlow<List<LoadErrorEntry>> = repository.recentErrors
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cachedDistricts: StateFlow<List<String>> = repository.cachedDistrictNames
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeUpMap: Map<String, Set<String>> = emptyMap()
    private var remoteUnions: Map<String, Map<String, List<String>>> = BangladeshData.BUNDLED_UNIONS
    private var loadJob: Job? = null
    private var autoSearchJob: Job? = null
    private var lastAutoSearchMs: Long = 0L
    private var preloadJob: Job? = null
    private var preloadStopRequested = false

    companion object {
        const val PAGE_SIZE = 50
    }

    init {
        startClock()
        bootstrap()
    }

    private fun startClock() {
        viewModelScope.launch {
            while (isActive) {
                _uiState.update { it.copy(clock = BanglaUtils.getClockState()) }
                delay(1000L)
            }
        }
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val profile = repository.loadUserProfile()
            val noticesRead = repository.isNoticesRead()
            val darkMode = repository.loadDarkMode()
            val cfg = repository.loadConfig()
            repository.networkLoader.updateConfig(cfg)
            _uiState.update {
                it.copy(
                    userProfile = profile,
                    noticesRead = noticesRead,
                    isDarkMode = darkMode,
                    loaderConfig = cfg,
                    unionState = it.unionState.copy(isLoading = true, statusLabel = "ইউনিয়ন ডাটা লোড হচ্ছে..."),
                )
            }
            // Read only lightweight SQLite count & distinct place index (zero OOM risk!)
            loadAllCachedDistricts(silent = true)

            // Load bd_unions.js with full status/error diagnostics
            val (unions, unionState) = repository.loadUnions()
            remoteUnions = unions
            _uiState.update { state ->
                state.copy(
                    unionState = unionState,
                    unionOptions = computeUnions(state.filter.district, state.filter.upazila),
                )
            }
        }
    }

    fun selectDivision(division: String) {
        loadJob?.cancel()
        val districts = if (division.isBlank()) {
            BangladeshData.ALL_DISTRICTS
        } else {
            BangladeshData.BD_DATA[division]?.keys?.toList().orEmpty()
        }
        activeUpMap = emptyMap()
        _uiState.update {
            it.copy(
                filter = it.filter.copy(division = division, district = "", seat = "", upazila = "", union = ""),
                districtOptions = districts,
                seatOptions = emptyList(),
                upazilaOptions = emptyList(),
                unionOptions = emptyList(),
                loadedRecordsCount = 0,
                hasSearched = false,
                results = emptyList(),
                shownCount = PAGE_SIZE,
                activeManifest = null,
                loaderProgress = LoaderProgress(active = false),
                statusText = if (division.isBlank()) "সকল বিভাগ নির্বাচিত — জেলা নির্বাচন করুন" else "$division বিভাগ নির্বাচিত — জেলা নির্বাচন করুন",
            )
        }
        viewModelScope.launch {
            val merged = repository.getAllCacheSummary()
            if (merged.totalRecords > 0) {
                activeUpMap = merged.upazilaUnions
                val cachedInDiv = if (division.isBlank()) merged.cachedDistricts else merged.cachedDistricts.filter { it in districts }
                _uiState.update { state ->
                    if (state.filter.district.isBlank() && state.filter.division == division) {
                        state.copy(
                            loadedRecordsCount = merged.totalRecords,
                            statusText = if (cachedInDiv.isNotEmpty()) {
                                "$division বিভাগ: ${BanglaUtils.toBnNum(cachedInDiv.size)}টি ক্যাশড জেলা প্রস্তুত — নতুন জেলার জন্য জেলা নির্বাচন করুন"
                            } else {
                                "$division বিভাগ নির্বাচিত — ডাটা লোড করতে জেলা নির্বাচন করুন"
                            },
                        )
                    } else state
                }
            }
        }
    }

    fun selectDistrict(district: String) {
        loadJob?.cancel()
        val div = _uiState.value.filter.division.ifBlank { BangladeshData.DISTRICT_TO_DIVISION[district] ?: "" }
        val seats = BangladeshData.BD_SEATS[district]?.keys?.toList().orEmpty()
        activeUpMap = emptyMap()
        val upazilas = if (district.isBlank()) {
            emptyList()
        } else {
            val base = linkedSetOf<String>()
            BangladeshData.BD_DATA[div]?.get(district)?.let { base.addAll(it) }
            base.toList()
        }
        _uiState.update {
            it.copy(
                filter = it.filter.copy(division = div, district = district, seat = "", upazila = "", union = ""),
                seatOptions = seats,
                upazilaOptions = upazilas,
                unionOptions = emptyList(),
                loadedRecordsCount = 0,
                hasSearched = false,
                results = emptyList(),
                shownCount = PAGE_SIZE,
                activeManifest = null,
                loaderProgress = LoaderProgress(active = false),
                statusText = if (district.isBlank()) {
                    "প্রস্তুত — বিভাগ ও জেলা নির্বাচন করুন"
                } else {
                    "$district নির্বাচিত — ধাপ ৩ ও ৪ এ উপজেলা ও ইউনিয়ন নির্বাচন করুন"
                },
            )
        }
        if (district.isBlank()) {
            viewModelScope.launch { loadAllCachedDistricts(silent = false) }
        } else {
            viewModelScope.launch {
                val summary = repository.getDistrictCacheSummary(district)
                if (summary.recordCount > 0) {
                    activeUpMap = summary.upazilaUnions
                    _uiState.update { state ->
                        if (state.filter.district == district && state.filter.union.isBlank()) {
                            state.copy(
                                loadedRecordsCount = summary.recordCount,
                                activeManifest = summary.manifest,
                                upazilaOptions = computeUpazilas(district, state.filter.seat),
                                unionOptions = computeUnions(district, state.filter.upazila),
                                statusText = "$district (ক্যাশ প্রস্তুত): ধাপ ৩ ও ৪ এ উপজেলা ও ইউনিয়ন বাছাই করুন",
                            )
                        } else state
                    }
                }
            }
        }
    }

    fun refreshCurrentDistrict() {
        val f = _uiState.value.filter
        if (f.district.isBlank()) {
            showMessage("প্রথমে একটি জেলা নির্বাচন করুন")
            return
        }
        if (f.upazila.isNotBlank() && f.union.isNotBlank()) {
            loadUnion(f.district, f.upazila, f.union, forceRefresh = true)
        } else {
            loadDistrict(f.district, forceRefresh = true)
        }
    }

    fun selectSeat(seat: String) {
        val dis = _uiState.value.filter.district
        val upazilas = computeUpazilas(dis, seat)
        _uiState.update {
            it.copy(
                filter = it.filter.copy(seat = seat, upazila = "", union = ""),
                upazilaOptions = upazilas,
                unionOptions = emptyList(),
                hasSearched = false,
                results = emptyList(),
                statusText = if (seat.isNotBlank()) "$seat নির্বাচিত — ধাপ ৩ থেকে উপজেলা নির্বাচন করুন" else it.statusText,
            )
        }
    }

    fun selectUpazila(upazila: String) {
        val dis = _uiState.value.filter.district
        val unions = computeUnions(dis, upazila)
        _uiState.update {
            it.copy(
                filter = it.filter.copy(upazila = upazila, union = ""),
                unionOptions = unions,
                hasSearched = false,
                results = emptyList(),
                statusText = when {
                    upazila.isBlank() -> "ধাপ ৩ থেকে উপজেলা নির্বাচন করুন"
                    unions.isNotEmpty() -> "$upazila নির্বাচিত — ধাপ ৪ থেকে ইউনিয়ন বাছাই করুন (${BanglaUtils.toBnNum(unions.size)}টি)"
                    else -> "$upazila: ইউনিয়ন তালিকা আনা হচ্ছে — অনুগ্রহ করে অপেক্ষা করুন..."
                },
            )
        }
        // If remote bd_unions didn't have this district/upazila yet and district isn't synced, fetch district sources once to discover unions
        if (dis.isNotBlank() && upazila.isNotBlank() && unions.isEmpty() && loadJob?.isActive != true) {
            loadDistrict(dis, forceRefresh = false)
        }
    }

    fun selectUnion(union: String) {
        val dis = _uiState.value.filter.district
        val up = _uiState.value.filter.upazila
        _uiState.update {
            it.copy(
                filter = it.filter.copy(union = union),
                hasSearched = false,
                results = emptyList(),
            )
        }
        if (dis.isNotBlank() && union.isNotBlank()) {
            loadUnion(dis, up, union, forceRefresh = false)
        } else if (dis.isNotBlank() && union.isBlank()) {
            _uiState.update { it.copy(statusText = "ধাপ ৪ থেকে একটি ইউনিয়ন নির্বাচন করুন") }
        }
    }

    fun selectGender(gender: String) {
        _uiState.update { it.copy(filter = it.filter.copy(gender = gender)) }
        if (_uiState.value.hasSearched) performSearch(recordHistory = false)
    }

    fun updateField(update: SearchFilter.() -> SearchFilter) {
        _uiState.update { it.copy(filter = it.filter.update()) }
    }

    fun toggleExtraPanel() {
        _uiState.update { it.copy(extraOpen = !it.extraOpen) }
    }

    fun performSearch(recordHistory: Boolean = true) {
        val filter = _uiState.value.filter
        val missingMsg = when {
            filter.division.isBlank() -> "ধাপ ১: প্রথমে বিভাগ নির্বাচন করুন"
            filter.district.isBlank() -> "ধাপ ২: প্রথমে জেলা নির্বাচন করুন"
            filter.upazila.isBlank() -> "ধাপ ৩: প্রথমে উপজেলা নির্বাচন করুন"
            filter.union.isBlank() && _uiState.value.unionOptions.isNotEmpty() ->
                "ধাপ ৪: আগে ইউনিয়ন নির্বাচন করুন — তাহলে শুধু ওই ইউনিয়নের (~২৬ হাজার) ফাইল লোড হয়ে ১ সেকেন্ডের কমে সার্চ হবে"
            else -> null
        }
        if (missingMsg != null) {
            _uiState.update { it.copy(isSearching = false, statusText = missingMsg) }
            showMessage(missingMsg)
            return
        }

        val liveLoaded = maxOf(_uiState.value.loadedRecordsCount, _uiState.value.loaderProgress.recordsSoFar)
        _uiState.update {
            it.copy(
                hasSearched = true,
                isSearching = true,
                loadedRecordsCount = liveLoaded,
                searchScrollTrigger = if (recordHistory) it.searchScrollTrigger + 1 else it.searchScrollTrigger,
            )
        }

        viewModelScope.launch {
            if (liveLoaded == 0) {
                val unionSummary = if (filter.union.isNotBlank()) {
                    repository.getUnionCacheSummary(filter.district, filter.upazila, filter.union)
                } else null
                val dbCount = unionSummary?.let {
                    if (it.unionRecordCount > 0) it.unionRecordCount else it.districtRecordCount
                } ?: if (filter.district.isNotBlank()) {
                    repository.getDistrictCacheSummary(filter.district).recordCount
                } else 0

                if (dbCount == 0) {
                    if (filter.district.isNotBlank() && filter.union.isNotBlank()) {
                        if (loadJob?.isActive != true) {
                            loadUnion(filter.district, filter.upazila, filter.union, forceRefresh = false)
                        }
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                results = emptyList(),
                                shownCount = PAGE_SIZE,
                                statusText = "⚡ ${filter.union}: ডাটা লোড হচ্ছে — পাওয়া মাত্রই ফলাফল দেখাবে...",
                            )
                        }
                    } else if (filter.district.isNotBlank()) {
                        if (loadJob?.isActive != true) {
                            loadDistrict(filter.district, forceRefresh = false)
                        }
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                results = emptyList(),
                                shownCount = PAGE_SIZE,
                                statusText = "${filter.district}: ডাটা লোড হচ্ছে — পাওয়া মাত্রই ফলাফল দেখাবে...",
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                results = emptyList(),
                                shownCount = PAGE_SIZE,
                                statusText = "প্রথমে বিভাগ, জেলা, উপজেলা ও ইউনিয়ন নির্বাচন করুন",
                            )
                        }
                    }
                    return@launch
                }
                _uiState.update { it.copy(loadedRecordsCount = dbCount) }
            }
            val effectiveTotal = maxOf(_uiState.value.loadedRecordsCount, _uiState.value.loaderProgress.recordsSoFar)
            val (matched, elapsedMs) = repository.searchVoters(filter)
            _uiState.update {
                it.copy(
                    isSearching = false,
                    results = matched,
                    shownCount = PAGE_SIZE,
                    lastSearchMs = elapsedMs,
                    loadedRecordsCount = maxOf(it.loadedRecordsCount, matched.size),
                    statusText = "মোট ${BanglaUtils.toBnNum(effectiveTotal)} রেকর্ড থেকে ${BanglaUtils.toBnNum(matched.size)} মিলেছে (${BanglaUtils.toBnNum(elapsedMs)}ms)",
                )
            }
            if (recordHistory && (filter.name.isNotBlank() || filter.father.isNotBlank() || filter.voterNo.isNotBlank())) {
                val timeStr = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
                repository.saveHistory(
                    SearchHistoryEntry(
                        division = filter.division,
                        district = filter.district,
                        upazila = filter.upazila,
                        union = filter.union,
                        name = filter.name.trim(),
                        father = filter.father.trim(),
                        mother = filter.mother.trim(),
                        voterNo = filter.voterNo.trim(),
                        timeLabel = BanglaUtils.toBnNum(timeStr),
                    ),
                )
            }
        }
    }

    fun loadMore() {
        _uiState.update { it.copy(shownCount = it.shownCount + PAGE_SIZE) }
    }

    fun resetAll() {
        loadJob?.cancel()
        activeUpMap = emptyMap()
        _uiState.update {
            it.copy(
                filter = SearchFilter(),
                districtOptions = BangladeshData.ALL_DISTRICTS,
                seatOptions = emptyList(),
                upazilaOptions = emptyList(),
                unionOptions = emptyList(),
                loadedRecordsCount = 0,
                hasSearched = false,
                results = emptyList(),
                shownCount = PAGE_SIZE,
                activeManifest = null,
                loaderProgress = LoaderProgress(active = false),
                statusText = "রিসেট হয়েছে — বিভাগ ও জেলা নির্বাচন করুন",
            )
        }
    }

    private fun loadDistrict(district: String, forceRefresh: Boolean) {
        loadJob = viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            val division = _uiState.value.filter.division.ifBlank {
                BangladeshData.DISTRICT_TO_DIVISION[district] ?: ""
            }

            if (!forceRefresh) {
                val summary = repository.getDistrictCacheSummary(district)
                if (summary.recordCount > 0) {
                    activeUpMap = summary.upazilaUnions
                    val elapsed = System.currentTimeMillis() - t0
                    _uiState.update {
                        it.copy(
                            loadedRecordsCount = summary.recordCount,
                            lastLoadMs = elapsed,
                            activeManifest = summary.manifest,
                            upazilaOptions = computeUpazilas(district, it.filter.seat),
                            unionOptions = computeUnions(district, it.filter.upazila),
                            statusText = "$district (ক্যাশ): ${BanglaUtils.toBnNum(summary.recordCount)} ভোটার প্রস্তুত (${BanglaUtils.toBnNum(elapsed)}ms)",
                        )
                    }
                    return@launch
                }
            }

            _uiState.update {
                it.copy(
                    statusText = "$district: ১৬টি ডাটাবেজ + main থেকে লোড হচ্ছে...",
                    loaderProgress = LoaderProgress(active = true, district = district, phaseLabel = "সোর্স খোঁজা হচ্ছে...", progress = 0.05f),
                )
            }

            val report = repository.syncDistrictFromNetwork(district, division) { prog ->
                _uiState.update {
                    it.copy(
                        loaderProgress = prog,
                        loadedRecordsCount = maxOf(it.loadedRecordsCount, prog.recordsSoFar),
                        statusText = if (prog.recordsSoFar > 0) {
                            "${prog.phaseLabel} — সার্চ করতে প্রস্তুত"
                        } else {
                            prog.phaseLabel
                        },
                    )
                }
                if (prog.recordsSoFar > 0 && _uiState.value.hasSearched) {
                    val now = System.currentTimeMillis()
                    if (now - lastAutoSearchMs >= 750L && autoSearchJob?.isActive != true) {
                        lastAutoSearchMs = now
                        autoSearchJob = viewModelScope.launch {
                            val currentFilter = _uiState.value.filter
                            val (matched, elapsedMs) = repository.searchVoters(currentFilter)
                            val totalNow = maxOf(_uiState.value.loadedRecordsCount, prog.recordsSoFar)
                            _uiState.update { s ->
                                if (s.hasSearched) {
                                    s.copy(
                                        results = matched,
                                        lastSearchMs = elapsedMs,
                                        statusText = "${BanglaUtils.toBnNum(totalNow)} রেকর্ড থেকে ${BanglaUtils.toBnNum(matched.size)} মিলেছে (${BanglaUtils.toBnNum(elapsedMs)}ms) • আরও লোড হচ্ছে…",
                                    )
                                } else s
                            }
                        }
                    }
                }
            }

            activeUpMap = report.upazilaUnions
            val elapsed = System.currentTimeMillis() - t0
            val m = report.manifestSummary
            val msg = if (report.uniqueRecordsInDb > 0) {
                "$district: ${BanglaUtils.toBnNum(report.uniqueRecordsInDb)} ভোটার (${BanglaUtils.toBnNum(m.sourcesSucceeded)}/${BanglaUtils.toBnNum(m.sourcesFound)} সোর্স, ${BanglaUtils.toBnNum(m.failedFiles)} ত্রুটি)"
            } else {
                "$district: অনলাইন ডাটা পাওয়া যায়নি (${BanglaUtils.toBnNum(m.failedFiles)} ত্রুটি — ডায়াগনস্টিকস দেখুন)"
            }
            _uiState.update {
                it.copy(
                    loadedRecordsCount = report.uniqueRecordsInDb,
                    lastLoadMs = elapsed,
                    activeManifest = m,
                    loaderProgress = LoaderProgress(active = false),
                    upazilaOptions = computeUpazilas(district, it.filter.seat),
                    unionOptions = computeUnions(district, it.filter.upazila),
                    statusText = msg,
                )
            }
            if (_uiState.value.hasSearched) performSearch(recordHistory = false)
        }
    }

    private fun loadUnion(district: String, upazila: String, union: String, forceRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            val division = _uiState.value.filter.division.ifBlank {
                BangladeshData.DISTRICT_TO_DIVISION[district] ?: ""
            }

            if (!forceRefresh) {
                val summary = repository.getUnionCacheSummary(district, upazila, union)
                if (summary.isCached) {
                    val count = if (summary.unionRecordCount > 0) summary.unionRecordCount else summary.districtRecordCount
                    val elapsed = maxOf(1L, System.currentTimeMillis() - t0)
                    _uiState.update {
                        it.copy(
                            loadedRecordsCount = count,
                            lastLoadMs = elapsed,
                            activeManifest = summary.manifest,
                            loaderProgress = LoaderProgress(active = false),
                            statusText = "⚡ $union (ক্যাশ): ${BanglaUtils.toBnNum(count)} ভোটার প্রস্তুত (${BanglaUtils.toBnNum(elapsed)}ms)",
                        )
                    }
                    if (_uiState.value.hasSearched) performSearch(recordHistory = false)
                    return@launch
                }
            }

            _uiState.update {
                it.copy(
                    loadedRecordsCount = 0,
                    statusText = "⚡ $union: শুধু ওই ইউনিয়নের ফাইল লোড হচ্ছে (~২৬ হাজার রেকর্ড)...",
                    loaderProgress = LoaderProgress(active = true, district = district, phaseLabel = "$union: ইউনিয়ন ফাইল খোঁজা হচ্ছে...", progress = 0.06f),
                )
            }

            val report = repository.syncUnionFromNetwork(district, division, upazila, union) { prog ->
                _uiState.update {
                    it.copy(
                        loaderProgress = prog,
                        loadedRecordsCount = maxOf(it.loadedRecordsCount, prog.recordsSoFar),
                        statusText = if (prog.recordsSoFar > 0) "${prog.phaseLabel} — সার্চ করতে প্রস্তুত" else prog.phaseLabel,
                    )
                }
                if (prog.recordsSoFar > 0 && _uiState.value.hasSearched) {
                    val now = System.currentTimeMillis()
                    if (now - lastAutoSearchMs >= 750L && autoSearchJob?.isActive != true) {
                        lastAutoSearchMs = now
                        autoSearchJob = viewModelScope.launch {
                            val currentFilter = _uiState.value.filter
                            val (matched, elapsedMs) = repository.searchVoters(currentFilter)
                            val totalNow = maxOf(_uiState.value.loadedRecordsCount, prog.recordsSoFar)
                            _uiState.update { s ->
                                if (s.hasSearched) {
                                    s.copy(
                                        results = matched,
                                        lastSearchMs = elapsedMs,
                                        statusText = "⚡ ${BanglaUtils.toBnNum(totalNow)} রেকর্ড থেকে ${BanglaUtils.toBnNum(matched.size)} মিলেছে (${BanglaUtils.toBnNum(elapsedMs)}ms)",
                                    )
                                } else s
                            }
                        }
                    }
                }
            }

            if (report.upazilaUnions.isNotEmpty()) {
                val merged = activeUpMap.toMutableMap()
                report.upazilaUnions.forEach { (u, set) ->
                    merged[u] = (merged[u].orEmpty() + set)
                }
                activeUpMap = merged
            }
            val elapsed = maxOf(1L, System.currentTimeMillis() - t0)
            val countToShow = if (report.unionRecordCount > 0) report.unionRecordCount else report.districtRecordCount
            val modeLabel = if (report.usedUnionShard) "⚡ ইউনিয়ন শ্যাড" else "জেলা ডাটা"
            val msg = if (countToShow > 0) {
                "$union ($modeLabel): ${BanglaUtils.toBnNum(countToShow)} ভোটার প্রস্তুত (${BanglaUtils.toBnNum(elapsed)}ms)"
            } else {
                "$union: অনলাইন ডাটা পাওয়া যায়নি — ডায়াগনস্টিকস দেখুন"
            }
            _uiState.update {
                it.copy(
                    loadedRecordsCount = countToShow,
                    lastLoadMs = elapsed,
                    activeManifest = report.manifestSummary,
                    loaderProgress = LoaderProgress(active = false),
                    upazilaOptions = computeUpazilas(district, it.filter.seat),
                    unionOptions = computeUnions(district, it.filter.upazila),
                    statusText = msg,
                )
            }
            if (_uiState.value.hasSearched) performSearch(recordHistory = false)
        }
    }

    fun loadAllCachedDistricts(silent: Boolean = false) {
        viewModelScope.launch {
            val merged = repository.getAllCacheSummary()
            activeUpMap = merged.upazilaUnions
            _uiState.update { state ->
                state.copy(
                    loadedRecordsCount = merged.totalRecords,
                    statusText = when {
                        merged.totalRecords > 0 ->
                            "সকল ক্যাশড জেলা (${BanglaUtils.toBnNum(merged.cachedDistricts.size)}টি): ${BanglaUtils.toBnNum(merged.totalRecords)} ভোটার প্রস্তুত"
                        silent -> "প্রস্তুত — বিভাগ ও জেলা নির্বাচন করুন"
                        else -> "কোনো জেলা ক্যাশ করা নেই — প্রথমে জেলা লোড করুন"
                    },
                )
            }
            if (!silent && merged.totalRecords > 0) {
                showMessage("${BanglaUtils.toBnNum(merged.cachedDistricts.size)}টি ক্যাশড জেলা একত্রিত হয়েছে")
            }
            if (_uiState.value.hasSearched) performSearch(recordHistory = false)
        }
    }

    fun startPreload64() {
        if (preloadJob?.isActive == true) return
        preloadStopRequested = false
        val all = BangladeshData.ALL_DISTRICTS
        preloadJob = viewModelScope.launch {
            var okCount = 0
            var failCount = 0
            var totalRecords = 0
            for (i in all.indices) {
                if (preloadStopRequested) {
                    _uiState.update {
                        it.copy(
                            preloadProgress = it.preloadProgress.copy(
                                running = false,
                                stoppedByUser = true,
                                statusMessage = "ব্যবহারকারী দ্বারা বন্ধ করা হয়েছে (${BanglaUtils.toBnNum(i)}/${BanglaUtils.toBnNum(all.size)})",
                            ),
                        )
                    }
                    break
                }
                val dis = all[i]
                val div = BangladeshData.DISTRICT_TO_DIVISION[dis] ?: ""
                _uiState.update {
                    it.copy(
                        preloadProgress = PreloadProgress(
                            running = true,
                            currentIndex = i + 1,
                            totalDistricts = all.size,
                            currentDistrict = dis,
                            succeededDistricts = okCount,
                            failedDistricts = failCount,
                            totalRecordsCached = totalRecords,
                            statusMessage = "(${BanglaUtils.toBnNum(i + 1)}/${BanglaUtils.toBnNum(all.size)}) $dis লোড হচ্ছে...",
                        ),
                    )
                }
                val report = repository.syncDistrictFromNetwork(dis, div)
                if (report.uniqueRecordsInDb > 0) {
                    okCount++
                    totalRecords += report.uniqueRecordsInDb
                } else {
                    failCount++
                }
            }
            if (!preloadStopRequested) {
                _uiState.update {
                    it.copy(
                        preloadProgress = PreloadProgress(
                            running = false,
                            currentIndex = all.size,
                            totalDistricts = all.size,
                            succeededDistricts = okCount,
                            failedDistricts = failCount,
                            totalRecordsCached = totalRecords,
                            statusMessage = "✅ সম্পন্ন! সফল: ${BanglaUtils.toBnNum(okCount)} জেলা, ব্যর্থ: ${BanglaUtils.toBnNum(failCount)} জেলা",
                        ),
                    )
                }
                loadAllCachedDistricts(silent = true)
            }
        }
    }

    fun stopPreload() {
        preloadStopRequested = true
    }

    fun retryUnions() {
        viewModelScope.launch {
            _uiState.update { it.copy(unionState = it.unionState.copy(isLoading = true, statusLabel = "bd_unions.js পুনরায় লোড হচ্ছে...")) }
            val (unions, state) = repository.loadUnions()
            remoteUnions = unions
            _uiState.update {
                it.copy(
                    unionState = state,
                    unionOptions = computeUnions(it.filter.district, it.filter.upazila),
                )
            }
            showMessage(state.statusLabel)
        }
    }

    fun retryFailedChunksForCurrentOrAll() {
        val targetDis = _uiState.value.filter.district
        viewModelScope.launch {
            _uiState.update { it.copy(isRetryingErrors = true) }
            val recovered = if (targetDis.isNotBlank()) {
                repository.retryFailedForDistrict(targetDis)
            } else {
                var sum = 0
                recentErrors.value.map { it.district }.distinct().filter { it != "ALL" }.forEach { dis ->
                    sum += repository.retryFailedForDistrict(dis)
                }
                sum
            }
            if (targetDis.isNotBlank()) loadDistrict(targetDis, forceRefresh = false)
            else loadAllCachedDistricts(silent = true)
            _uiState.update { it.copy(isRetryingErrors = false) }
            showMessage("পুনঃচেষ্টা সম্পন্ন — ${BanglaUtils.toBnNum(recovered)}টি নতুন রেকর্ড উদ্ধার হয়েছে")
        }
    }

    fun clearErrorLogs() {
        viewModelScope.launch {
            repository.clearAllErrors()
            showMessage("ত্রুটির লগ পরিষ্কার করা হয়েছে")
        }
    }

    fun updateLoaderConfig(config: LoaderConfig) {
        viewModelScope.launch {
            val safe = config.copy(maxConcurrency = config.maxConcurrency.coerceIn(2, 10))
            repository.saveConfig(safe)
            _uiState.update { it.copy(loaderConfig = safe) }
            showMessage("লোডার সেটিংস সংরক্ষিত (Worker: ${BanglaUtils.toBnNum(safe.maxConcurrency)}, Timeout: ${BanglaUtils.toBnNum(safe.readTimeoutSeconds)}s)")
        }
    }

    fun toggleBookmark(voter: VoterRecord) {
        viewModelScope.launch {
            val isSaved = savedVoters.value.any { it.uniqueKey == voter.uniqueKey }
            repository.toggleSavedVoter(voter, isSaved)
            showMessage(if (isSaved) "বুকমার্ক থেকে সরানো হয়েছে" else "সংরক্ষিত ভোটার তালিকায় যুক্ত হয়েছে")
        }
    }

    fun removeSavedVoter(key: String) {
        viewModelScope.launch { repository.removeSavedVoter(key) }
    }

    fun addCandidate(name: String, symbol: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCandidate(name, symbol)
            showMessage("প্রার্থী সংরক্ষিত হয়েছে")
        }
    }

    fun deleteCandidate(id: Long) {
        viewModelScope.launch { repository.deleteCandidate(id) }
    }

    fun saveUserProfile(name: String, subtitle: String) {
        val prof = UserProfile(
            name = name.trim().ifEmpty { "SHADOW Voter User" },
            subtitle = subtitle.trim().ifEmpty { "২০২৭ প্রো" },
        )
        viewModelScope.launch {
            repository.saveUserProfile(prof)
            _uiState.update { it.copy(userProfile = prof, activeModal = ActiveModal.NONE) }
            showMessage("প্রোফাইল আপডেট হয়েছে")
        }
    }

    fun applyHistory(entry: SearchHistoryEntry) {
        _uiState.update {
            it.copy(
                activeModal = ActiveModal.NONE,
                filter = it.filter.copy(
                    name = entry.name,
                    father = entry.father,
                    mother = entry.mother,
                    voterNo = entry.voterNo,
                ),
            )
        }
        performSearch(recordHistory = false)
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun openModal(modal: ActiveModal, voter: VoterRecord? = null) {
        if (modal == ActiveModal.NOTICES && !_uiState.value.noticesRead) {
            viewModelScope.launch { repository.markNoticesRead() }
            _uiState.update { it.copy(noticesRead = true) }
        }
        if (modal == ActiveModal.FAMILY && voter != null) {
            _uiState.update { it.copy(activeModal = modal, selectedVoterForModal = voter, familyMembers = emptyList()) }
            viewModelScope.launch {
                val members = repository.findFamilyMembers(voter)
                _uiState.update { it.copy(familyMembers = members) }
            }
            return
        }
        _uiState.update { it.copy(activeModal = modal, selectedVoterForModal = voter) }
    }

    fun closeModal() {
        _uiState.update { it.copy(activeModal = ActiveModal.NONE) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    fun toggleDarkMode() {
        val next = !_uiState.value.isDarkMode
        _uiState.update { it.copy(isDarkMode = next) }
        viewModelScope.launch { repository.saveDarkMode(next) }
    }

    private fun computeUpazilas(district: String, seat: String): List<String> {
        val result = linkedSetOf<String>()
        if (district.isNotBlank() && seat.isNotBlank()) {
            BangladeshData.BD_SEATS[district]?.get(seat)?.let { result.addAll(it) }
        } else {
            val div = _uiState.value.filter.division.ifBlank { BangladeshData.DISTRICT_TO_DIVISION[district] ?: "" }
            if (district.isNotBlank() && div.isNotBlank()) {
                BangladeshData.BD_DATA[div]?.get(district)?.let { result.addAll(it) }
            }
            activeUpMap.keys.forEach { up ->
                if (up != "অন্যান্য" && result.none { BanglaUtils.normPlace(it) == BanglaUtils.normPlace(up) }) {
                    result.add(up)
                }
            }
        }
        return result.toList()
    }

    private fun computeUnions(district: String, upazila: String): List<String> {
        if (upazila.isBlank()) return emptyList()
        val normUp = BanglaUtils.normPlace(upazila)
        val set = linkedSetOf<String>()
        val disUnions = remoteUnions[district] ?: BangladeshData.BUNDLED_UNIONS[district]
        disUnions?.forEach { (upKey, list) ->
            if (BanglaUtils.normPlace(upKey) == normUp) set.addAll(list)
        }
        activeUpMap.forEach { (upKey, unions) ->
            val nu = BanglaUtils.normPlace(upKey)
            if (nu == normUp || nu.contains(normUp) || normUp.contains(nu)) set.addAll(unions)
        }
        return set.filter { it.isNotBlank() }
    }
}
