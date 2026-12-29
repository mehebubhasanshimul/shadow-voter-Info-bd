package com.example.data.model

data class VoterRecord(
    val uniqueKey: String,
    val areaCode: String = "",
    val gender: String = "",
    val serial: String = "",
    val name: String = "",
    val voterNo: String = "",
    val father: String = "",
    val mother: String = "",
    val occupation: String = "",
    val dob: String = "",
    val birthYear: String = "",
    val age: String = "",
    val address: String = "",
    val village: String = "",
    val union: String = "",
    val upazila: String = "",
    val district: String = "",
    val ward: String = "",
    val nameEn: String = "",
    val fatherEn: String = "",
    val motherEn: String = "",
    val division: String = "",
    val sourceId: String = "",
    val sourceFile: String = "",
    // Pre-indexed normalized search fields
    val nName: String = "",
    val nFather: String = "",
    val nMother: String = "",
    val nUp: String = "",
    val nUn: String = "",
    val nAddr: String = "",
    val nWard: String = "",
    val nDob: String = "",
    val nVoter: String = "",
)

data class SearchFilter(
    val division: String = "",
    val district: String = "",
    val seat: String = "",
    val upazila: String = "",
    val union: String = "",
    val name: String = "",
    val father: String = "",
    val mother: String = "",
    val ward: String = "",
    val gender: String = "",
    val area: String = "",
    val dob: String = "",
    val voterNo: String = "",
)

data class SearchResultItem(
    val row: VoterRecord,
    val hasN: Boolean,
    val hasF: Boolean,
    val hasM: Boolean,
    val mName: Boolean,
    val mFather: Boolean,
    val mMother: Boolean,
    val allMatched: Boolean,
    val score: Int,
)

data class CandidateProfile(
    val id: Long = 0,
    val name: String,
    val symbol: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class SearchHistoryEntry(
    val id: Long = 0,
    val division: String,
    val district: String,
    val upazila: String,
    val union: String,
    val name: String,
    val father: String,
    val mother: String,
    val voterNo: String,
    val timeLabel: String,
    val timestamp: Long = System.currentTimeMillis(),
)

data class UserProfile(
    val name: String = "SHADOW Voter User",
    val subtitle: String = "সবার জন্য উন্মুক্ত • ২০২৭ প্রো",
)

data class ClockState(
    val timeDisplay: String = "০০ : ০০",
    val secondsDisplay: String = "০০",
    val amPm: String = "AM",
    val phase: String = "🌙 রাত",
    val dayBn: String = "মঙ্গলবার",
    val enDate: String = "29 Dec 2026",
    val bnDate: String = "১৪ পৌষ ১৪৩৩",
    val hijriDate: String = "২০ রজব ১৪৪৮ হিজরি",
)

enum class VerificationStatus(val labelBn: String) {
    VERIFIED("সম্পূর্ণ যাচাইকৃত"),
    PARTIAL("আংশিক / কিছু ফাইল ব্যর্থ"),
    ADAPTIVE("অ্যাডাপটিভ স্ক্যান"),
    CACHE_ONLY("শুধু ক্যাশ"),
    FAILED("ব্যর্থ"),
    NOT_LOADED("লোড হয়নি"),
}

data class DistrictSource(
    val sourceId: String,
    val repoName: String,
    val primaryBase: String,
    val mirrorBase: String,
    val cdnBase: String? = null,
    val fallbackBase: String? = null,
    val folder: String,
)

data class SourceLoadReport(
    val sourceId: String,
    val repoName: String,
    val primaryUrl: String,
    val mirrorUsed: Boolean,
    val manifestFound: Boolean,
    val discoveryMode: String, // "manifest" or "adaptive_probe"
    val expectedMetaCount: Int,
    val loadedMetaCount: Int,
    val expectedSampleCount: Int,
    val loadedSampleCount: Int,
    val expectedDataChunks: Int,
    val loadedDataChunks: Int,
    val failedCount: Int,
    val notFoundCount: Int,
    val retriedCount: Int,
    val recordsParsed: Int,
    val durationMs: Long,
    val status: VerificationStatus,
)

data class DistrictManifestSummary(
    val district: String,
    val totalSourcesChecked: Int,
    val sourcesFound: Int,
    val sourcesSucceeded: Int,
    val expectedFiles: Int,
    val loadedFiles: Int,
    val failedFiles: Int,
    val notFoundFiles: Int,
    val totalRawRecords: Int,
    val uniqueRecords: Int,
    val totalUpazilas: Int,
    val totalUnions: Int,
    val durationMs: Long,
    val lastSyncedAt: Long,
    val status: VerificationStatus,
    val sourceReports: List<SourceLoadReport> = emptyList(),
)

data class LoadErrorEntry(
    val id: Long = 0,
    val district: String,
    val sourceId: String,
    val fileType: String, // "bd_unions", "meta", "sample", "data", "decode"
    val url: String,
    val httpCode: Int?,
    val errorType: String, // "TIMEOUT", "HTTP_ERROR", "NETWORK", "DECODE_ERROR", "MISSING"
    val message: String,
    val attempts: Int,
    val timestamp: Long = System.currentTimeMillis(),
)

data class UnionLoadState(
    val isLoading: Boolean = false,
    val localLoaded: Boolean = false,
    val remoteLoaded: Boolean = false,
    val remoteSourceUsed: String = "",
    val totalDistricts: Int = 0,
    val totalUnions: Int = 0,
    val errorMessage: String? = null,
    val statusLabel: String = "স্থানীয় ডাটা প্রস্তুত",
)

data class LoaderConfig(
    val totalDatabases: Int = 16,
    val maxConcurrency: Int = 8,
    val readTimeoutSeconds: Int = 18,
    val connectTimeoutSeconds: Int = 8,
    val maxRetries: Int = 2,
    val adaptiveConsecutive404Stop: Int = 8,
)

data class LoaderProgress(
    val active: Boolean = false,
    val district: String = "",
    val phaseLabel: String = "",
    val progress: Float = 0f,
    val currentSourceIndex: Int = 0,
    val totalSourcesFound: Int = 0,
    val loadedFiles: Int = 0,
    val expectedFiles: Int = 0,
    val failedFiles: Int = 0,
    val recordsSoFar: Int = 0,
    val activeWorkers: Int = 0,
)

data class PreloadProgress(
    val running: Boolean = false,
    val stoppedByUser: Boolean = false,
    val currentIndex: Int = 0,
    val totalDistricts: Int = 64,
    val currentDistrict: String = "",
    val succeededDistricts: Int = 0,
    val failedDistricts: Int = 0,
    val totalRecordsCached: Int = 0,
    val statusMessage: String = "প্রস্তুত — ৬৪ জেলা (১৬ ডাটাবেজ)",
)

sealed interface FetchResult<out T> {
    data class Success<T>(
        val data: T,
        val url: String,
        val httpCode: Int,
        val attempts: Int,
        val latencyMs: Long,
        val usedMirror: Boolean,
    ) : FetchResult<T>

    data class Failure(
        val url: String,
        val httpCode: Int?,
        val errorType: String,
        val message: String,
        val attempts: Int,
        val latencyMs: Long,
        val isNotFound: Boolean = httpCode == 404,
    ) : FetchResult<Nothing>
}
