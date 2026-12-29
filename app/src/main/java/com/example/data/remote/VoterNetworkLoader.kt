package com.example.data.remote

import android.content.Context
import com.example.data.bangladesh.BangladeshData
import com.example.data.bangladesh.BanglaUtils
import com.example.data.model.DistrictManifestSummary
import com.example.data.model.DistrictSource
import com.example.data.model.FetchResult
import com.example.data.model.LoadErrorEntry
import com.example.data.model.LoaderConfig
import com.example.data.model.LoaderProgress
import com.example.data.model.SourceLoadReport
import com.example.data.model.UnionLoadState
import com.example.data.model.VerificationStatus
import com.example.data.model.VoterRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Memory-safe, streaming multi-source 16-database loader:
 * - Uses HTTP/1.1 with tight ConnectionPool & Dispatcher limits to prevent OkHttp HTTP/2 HPACK OOM.
 * - Streams decoded chunks directly to Room via callback instead of holding all records in RAM.
 * - Processes explicit chunk lists in bounded batches rather than spawning 1000+ coroutines at once.
 * - Bounds single-file response size & in-memory error log count.
 * - Supports all 16 databases (Bangladesh-voter-database-1..16) + github.io/main mirror.
 */
class VoterNetworkLoader(
    private val context: Context,
    var config: LoaderConfig = LoaderConfig(),
) {

    @Volatile
    private var httpClient: OkHttpClient = buildClient(config, isProbe = false)

    @Volatile
    private var probeClient: OkHttpClient = buildClient(config, isProbe = true)

    private val cachePrefs = context.getSharedPreferences("voter_loader_cache", Context.MODE_PRIVATE)

    // Remembers which source IDs hold each district (persisted across app restarts)
    private val cachedDistrictSources = ConcurrentHashMap<String, Set<String>>()

    // Remembers which base host (cdn.jsdelivr.net / github.io / raw.githubusercontent.com) responded fastest
    @Volatile
    private var preferredHostPrefix: String? = null

    init {
        preferredHostPrefix = cachePrefs.getString("preferred_host", null)
        val savedJson = cachePrefs.getString("district_sources_map", null)
        if (!savedJson.isNullOrBlank()) {
            runCatching {
                val obj = org.json.JSONObject(savedJson)
                obj.keys().forEach { district ->
                    val arr = obj.optJSONArray(district) ?: return@forEach
                    val set = mutableSetOf<String>()
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i)
                        if (id.isNotBlank()) set.add(id)
                    }
                    if (set.isNotEmpty()) cachedDistrictSources[district] = set
                }
            }
        }
    }

    private fun persistPreferredHost(host: String) {
        if (preferredHostPrefix != host) {
            preferredHostPrefix = host
            cachePrefs.edit().putString("preferred_host", host).apply()
        }
    }

    private fun persistDistrictSources(districtBn: String, ids: Set<String>?) {
        if (ids.isNullOrEmpty()) {
            cachedDistrictSources.remove(districtBn)
        } else {
            cachedDistrictSources[districtBn] = ids
        }
        runCatching {
            val obj = org.json.JSONObject()
            cachedDistrictSources.forEach { (k, v) ->
                obj.put(k, org.json.JSONArray(v.toList()))
            }
            cachePrefs.edit().putString("district_sources_map", obj.toString()).apply()
        }
    }

    fun updateConfig(newConfig: LoaderConfig) {
        config = newConfig
        httpClient = buildClient(newConfig, isProbe = false)
        probeClient = buildClient(newConfig, isProbe = true)
    }

    private fun buildClient(cfg: LoaderConfig, isProbe: Boolean): OkHttpClient {
        val maxWorkers = if (isProbe) 12 else cfg.maxConcurrency.coerceIn(2, 10)
        val dispatcher = Dispatcher().apply {
            maxRequests = if (isProbe) 24 else maxWorkers + 6
            maxRequestsPerHost = maxWorkers
        }
        return OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(12, 45, TimeUnit.SECONDS))
            .dispatcher(dispatcher)
            .connectTimeout(if (isProbe) 4L else cfg.connectTimeoutSeconds.toLong(), TimeUnit.SECONDS)
            .readTimeout(if (isProbe) 6L else cfg.readTimeoutSeconds.toLong(), TimeUnit.SECONDS)
            .writeTimeout(12L, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    companion object {
        private const val MAX_RESPONSE_BYTES = 16 * 1024 * 1024 // 16 MB guard per JS file
        private const val MAX_ERROR_LOGS_IN_RAM = 120
    }

    data class UnionLoadResult(
        val unions: Map<String, Map<String, List<String>>>,
        val state: UnionLoadState,
        val errors: List<LoadErrorEntry>,
    )

    data class DistrictSyncReport(
        val uniqueRecordsInDb: Int,
        val upazilaUnions: Map<String, Set<String>>,
        val manifestSummary: DistrictManifestSummary,
        val errors: List<LoadErrorEntry>,
    )

    data class UnionSyncReport(
        val unionRecordCount: Int,
        val districtRecordCount: Int,
        val upazilaUnions: Map<String, Set<String>>,
        val manifestSummary: DistrictManifestSummary,
        val errors: List<LoadErrorEntry>,
        val usedUnionShard: Boolean,
    )

    private fun readBoundedBody(resp: okhttp3.Response): String? {
        val body = resp.body ?: return ""
        val contentLength = body.contentLength()
        if (contentLength > MAX_RESPONSE_BYTES) return null
        val stream = body.byteStream()
        val out = ByteArrayOutputStream(minOf(contentLength.coerceAtLeast(16384).toInt(), 131072))
        val buf = ByteArray(32768)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read == -1) break
            total += read
            if (total > MAX_RESPONSE_BYTES) return null
            out.write(buf, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    suspend fun fetchWithDiagnostics(
        primaryUrl: String,
        mirrorUrl: String? = null,
        extraMirrorUrls: List<String> = emptyList(),
        maxRetries: Int = config.maxRetries,
        allowMirrorFallback: Boolean = true,
        useFastProbeClient: Boolean = false,
        shortCircuitOn404: Boolean = false,
    ): FetchResult<String> = withContext(Dispatchers.IO) {
        val client = if (useFastProbeClient) probeClient else httpClient
        val pref = preferredHostPrefix
        val urlsToTry = buildList {
            add(primaryUrl to false)
            if (allowMirrorFallback) {
                val seen = mutableSetOf(primaryUrl)
                if (!mirrorUrl.isNullOrBlank() && seen.add(mirrorUrl)) {
                    add(mirrorUrl to true)
                }
                for (extra in extraMirrorUrls) {
                    if (extra.isNotBlank() && seen.add(extra)) {
                        add(extra to true)
                    }
                }
            }
        }.let { list ->
            if (pref != null && list.size > 1) {
                list.sortedByDescending { (u, _) -> u.startsWith(pref) }
            } else list
        }
        var lastFailure: FetchResult.Failure? = null
        var totalAttempts = 0
        val overallStart = System.currentTimeMillis()

        for ((url, isMirror) in urlsToTry) {
            var attempt = 0
            while (attempt < maxRetries) {
                attempt++
                totalAttempts++
                val start = System.currentTimeMillis()
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "ShadowVoterAndroid/2027")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val latency = System.currentTimeMillis() - start
                        val code = resp.code
                        if (resp.isSuccessful) {
                            val body = readBoundedBody(resp)
                            if (body == null) {
                                lastFailure = FetchResult.Failure(
                                    url = url,
                                    httpCode = code,
                                    errorType = "TOO_LARGE",
                                    message = "ফাইলের আকার সীমার বেশি (>16MB)",
                                    attempts = totalAttempts,
                                    latencyMs = latency,
                                )
                                break
                            }
                            if (body.isBlank()) {
                                lastFailure = FetchResult.Failure(
                                    url = url,
                                    httpCode = code,
                                    errorType = "EMPTY_BODY",
                                    message = "HTTP $code কিন্তু রেসপন্স খালি",
                                    attempts = totalAttempts,
                                    latencyMs = latency,
                                    isNotFound = false,
                                )
                                break
                            }
                            val detectedHost = when {
                                url.startsWith("https://cdn.jsdelivr.net/") -> "https://cdn.jsdelivr.net/"
                                url.contains(".github.io/") -> "https://${BangladeshData.REPO_OWNER}.github.io/"
                                else -> "https://raw.githubusercontent.com/"
                            }
                            persistPreferredHost(detectedHost)
                            return@withContext FetchResult.Success(
                                data = body,
                                url = url,
                                httpCode = code,
                                attempts = totalAttempts,
                                latencyMs = System.currentTimeMillis() - overallStart,
                                usedMirror = isMirror,
                            )
                        }
                        if (code == 404) {
                            lastFailure = FetchResult.Failure(
                                url = url,
                                httpCode = 404,
                                errorType = "MISSING",
                                message = "ফাইল পাওয়া যায়নি (HTTP 404)",
                                attempts = totalAttempts,
                                latencyMs = latency,
                                isNotFound = true,
                            )
                            if (shortCircuitOn404) {
                                return@withContext lastFailure!!
                            }
                            break
                        }
                        lastFailure = FetchResult.Failure(
                            url = url,
                            httpCode = code,
                            errorType = "HTTP_ERROR",
                            message = "সার্ভার ত্রুটি HTTP $code (${resp.message})",
                            attempts = totalAttempts,
                            latencyMs = latency,
                        )
                        if (code != 429 && code < 500) break
                    }
                } catch (oom: OutOfMemoryError) {
                    System.gc()
                    return@withContext FetchResult.Failure(
                        url = url,
                        httpCode = null,
                        errorType = "OUT_OF_MEMORY",
                        message = "মেমরি সীমা অতিক্রম করেছে: ফাইলটি খুব বড়",
                        attempts = totalAttempts,
                        latencyMs = System.currentTimeMillis() - start,
                    )
                } catch (e: SocketTimeoutException) {
                    val latency = System.currentTimeMillis() - start
                    lastFailure = FetchResult.Failure(
                        url = url,
                        httpCode = null,
                        errorType = "TIMEOUT",
                        message = "টাইমআউট (${config.readTimeoutSeconds}s): ${e.message ?: "কোনো সাড়া নেই"}",
                        attempts = totalAttempts,
                        latencyMs = latency,
                    )
                } catch (e: UnknownHostException) {
                    val latency = System.currentTimeMillis() - start
                    lastFailure = FetchResult.Failure(
                        url = url,
                        httpCode = null,
                        errorType = "DNS_ERROR",
                        message = "হোস্ট পাওয়া যায়নি (DNS): ${e.message ?: url}",
                        attempts = totalAttempts,
                        latencyMs = latency,
                    )
                    // Jump immediately to the next CDN/mirror host instead of retrying a DNS-blocked host.
                    break
                } catch (e: IOException) {
                    val latency = System.currentTimeMillis() - start
                    lastFailure = FetchResult.Failure(
                        url = url,
                        httpCode = null,
                        errorType = "NETWORK",
                        message = "নেটওয়ার্ক ত্রুটি: ${e.message ?: e.javaClass.simpleName}",
                        attempts = totalAttempts,
                        latencyMs = latency,
                    )
                } catch (e: Exception) {
                    val latency = System.currentTimeMillis() - start
                    lastFailure = FetchResult.Failure(
                        url = url,
                        httpCode = null,
                        errorType = "UNEXPECTED",
                        message = e.message ?: e.javaClass.simpleName,
                        attempts = totalAttempts,
                        latencyMs = latency,
                    )
                    break
                }
                if (attempt < maxRetries) {
                    delay(300L * attempt)
                }
            }
        }
        lastFailure ?: FetchResult.Failure(
            url = primaryUrl,
            httpCode = null,
            errorType = "NETWORK",
            message = "অজানা নেটওয়ার্ক ব্যর্থতা",
            attempts = totalAttempts,
            latencyMs = System.currentTimeMillis() - overallStart,
        )
    }

    suspend fun loadUnionsWithDiagnostics(): UnionLoadResult = withContext(Dispatchers.IO) {
        val merged = linkedMapOf<String, MutableMap<String, MutableSet<String>>>()
        val errors = mutableListOf<LoadErrorEntry>()
        var localLoaded = false
        var remoteLoaded = false
        var remoteSourceUsed = ""

        fun mergeInto(source: Map<String, Map<String, List<String>>>) {
            source.forEach { (dis, upMap) ->
                val targetDis = merged.getOrPut(dis) { linkedMapOf() }
                upMap.forEach { (up, unions) ->
                    val targetUnions = targetDis.getOrPut(up) { linkedSetOf() }
                    unions.forEach { if (it.isNotBlank()) targetUnions.add(it.trim()) }
                }
            }
        }

        mergeInto(BangladeshData.BUNDLED_UNIONS)
        localLoaded = BangladeshData.BUNDLED_UNIONS.isNotEmpty()

        val assetResult = runCatching {
            context.assets.open("bd_unions.js").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
        assetResult.onSuccess { text ->
            runCatching { VoterDecoder.decodeUnionsJs(text) }
                .onSuccess {
                    mergeInto(it)
                    localLoaded = true
                }
                .onFailure { e ->
                    errors.add(
                        LoadErrorEntry(
                            district = "ALL",
                            sourceId = "local_asset",
                            fileType = "bd_unions",
                            url = "assets://bd_unions.js",
                            httpCode = null,
                            errorType = "DECODE_ERROR",
                            message = "লোকাল bd_unions.js ডিকোড ব্যর্থ: ${e.message}",
                            attempts = 1,
                        ),
                    )
                }
        }

        val pagesUrl = "${BangladeshData.MAIN_PAGES_BASE}bd_unions.js"
        val cdnUrl = "${BangladeshData.MAIN_CDN_BASE}bd_unions.js"
        val rawUrl = "${BangladeshData.MAIN_RAW_BASE}bd_unions.js"
        var remoteOptionalUnavailable = false
        when (
            val res = fetchWithDiagnostics(
                primaryUrl = pagesUrl,
                mirrorUrl = cdnUrl,
                extraMirrorUrls = listOf(rawUrl),
                maxRetries = 1,
            )
        ) {
            is FetchResult.Success -> {
                try {
                    val decoded = VoterDecoder.decodeUnionsJs(res.data)
                    mergeInto(decoded)
                    remoteLoaded = true
                    remoteSourceUsed = when {
                        res.url.contains("jsdelivr.net") -> "jsDelivr CDN"
                        res.url.contains("github.io") -> "GitHub Pages"
                        else -> "GitHub Raw Mirror"
                    }
                } catch (oom: OutOfMemoryError) {
                    System.gc()
                    errors.add(
                        LoadErrorEntry(
                            district = "ALL",
                            sourceId = "bd_unions_remote",
                            fileType = "bd_unions",
                            url = res.url,
                            httpCode = res.httpCode,
                            errorType = "OUT_OF_MEMORY",
                            message = "bd_unions.js পার্স করার সময় মেমরি পূর্ণ হয়েছে",
                            attempts = res.attempts,
                        ),
                    )
                } catch (e: Exception) {
                    errors.add(
                        LoadErrorEntry(
                            district = "ALL",
                            sourceId = "bd_unions_remote",
                            fileType = "bd_unions",
                            url = res.url,
                            httpCode = res.httpCode,
                            errorType = "DECODE_ERROR",
                            message = "bd_unions.js পার্স ব্যর্থ: ${e.message}",
                            attempts = res.attempts,
                        ),
                    )
                }
            }
            is FetchResult.Failure -> {
                // Remote bd_unions.js is optional; do not alarm users on 404 or DNS/offline errors when local/auto-extracted unions are active.
                if (res.isNotFound || res.errorType == "DNS_ERROR" || res.errorType == "NETWORK" || res.errorType == "TIMEOUT") {
                    remoteOptionalUnavailable = true
                } else {
                    errors.add(
                        LoadErrorEntry(
                            district = "ALL",
                            sourceId = "bd_unions_remote",
                            fileType = "bd_unions",
                            url = res.url,
                            httpCode = res.httpCode,
                            errorType = res.errorType,
                            message = "bd_unions.js লোড ব্যর্থ: ${res.message}",
                            attempts = res.attempts,
                        ),
                    )
                }
            }
        }

        val finalMap = merged.mapValues { (_, upMap) ->
            upMap.mapValues { (_, set) -> set.toList() }
        }
        val totalUnions = finalMap.values.sumOf { upMap -> upMap.values.sumOf { it.size } }
        val statusLabel = when {
            remoteLoaded -> "ইউনিয়ন ডাটা প্রস্তুত ($remoteSourceUsed)"
            remoteOptionalUnavailable && localLoaded -> "স্থানীয় ইউনিয়ন ডাটা চালু (জেলা লোডে স্বয়ংক্রিয় যুক্ত হবে)"
            localLoaded -> "স্থানীয় ইউনিয়ন ডাটা চালু (রিমোট ত্রুটি)"
            else -> "জেলা লোড হলে ইউনিয়ন স্বয়ংক্রিয়ভাবে যুক্ত হবে"
        }
        UnionLoadResult(
            unions = finalMap,
            state = UnionLoadState(
                isLoading = false,
                localLoaded = localLoaded,
                remoteLoaded = remoteLoaded,
                remoteSourceUsed = remoteSourceUsed,
                totalDistricts = finalMap.size,
                totalUnions = totalUnions,
                errorMessage = if (!remoteLoaded && !remoteOptionalUnavailable) errors.lastOrNull()?.message else null,
                statusLabel = statusLabel,
            ),
            errors = errors,
        )
    }

    private fun DistrictSource.extraMirrorsFor(relPath: String): List<String> = buildList {
        cdnBase?.let { add(it + relPath) }
        fallbackBase?.let { add(it + relPath) }
    }

    fun buildCandidateSources(districtBn: String): List<DistrictSource> {
        val en = BangladeshData.BN_TO_EN[districtBn] ?: return emptyList()
        val list = mutableListOf<DistrictSource>()
        list.add(
            DistrictSource(
                sourceId = "main",
                repoName = "main",
                primaryBase = "${BangladeshData.MAIN_PAGES_BASE}$en/",
                mirrorBase = "${BangladeshData.MAIN_CDN_BASE}$en/",
                cdnBase = "${BangladeshData.MAIN_RAW_BASE}$en/",
                folder = en,
            ),
        )
        for (n in 1..config.totalDatabases) {
            val repo = "Bangladesh-voter-database-$n"
            val fallback = if (districtBn == "মানিকগঞ্জ" && n == 14) {
                "https://cdn.jsdelivr.net/gh/${BangladeshData.REPO_OWNER}/$repo@${BangladeshData.MANIKGANJ_SHA}/$en/"
            } else null
            // Prefer jsDelivr CDN first (fast global edge + avoids ISP DNS blocks on raw.githubusercontent.com)
            list.add(
                DistrictSource(
                    sourceId = "db-$n",
                    repoName = repo,
                    primaryBase = BangladeshData.cdnBase(repo, en),
                    mirrorBase = "https://${BangladeshData.REPO_OWNER}.github.io/$repo/$en/",
                    cdnBase = "https://raw.githubusercontent.com/${BangladeshData.REPO_OWNER}/$repo/main/$en/",
                    fallbackBase = fallback,
                    folder = en,
                ),
            )
        }
        val orderedList = if (districtBn == "মানিকগঞ্জ") {
            val idx14 = list.indexOfFirst { it.sourceId == "db-14" }
            if (idx14 > 1) {
                val item = list.removeAt(idx14)
                list.add(1, item)
            }
            list
        } else list
        return orderedList
    }

    private data class ProbedDistrictSource(
        val source: DistrictSource,
        val prefetched: Map<String, FetchResult.Success<String>> = emptyMap(),
        val overridePrimaryBase: String? = null,
    )

    suspend fun findAllDistrictSources(
        districtBn: String,
        onError: (LoadErrorEntry) -> Unit = {},
    ): Pair<List<DistrictSource>, Int> {
        val (probed, total) = findAllDistrictSourcesWithPrefetch(districtBn, onError)
        return probed.map { it.source } to total
    }

    private suspend fun findAllDistrictSourcesWithPrefetch(
        districtBn: String,
        onError: (LoadErrorEntry) -> Unit = {},
    ): Pair<List<ProbedDistrictSource>, Int> = coroutineScope {
        val candidates = buildCandidateSources(districtBn)
        if (candidates.isEmpty()) return@coroutineScope emptyList<ProbedDistrictSource>() to 0
        val cachedIds = cachedDistrictSources[districtBn]
        val toProbe = if (!cachedIds.isNullOrEmpty()) {
            candidates.filter { it.sourceId in cachedIds }.ifEmpty { candidates }
        } else candidates

        suspend fun probeList(list: List<DistrictSource>): List<ProbedDistrictSource> {
            val probeSem = Semaphore(12)
            return list.map { src ->
                async {
                    probeSem.withPermit {
                        val primaryProbe = "meta-${src.folder}.js"
                        val prefetched = mutableMapOf<String, FetchResult.Success<String>>()
                        var overrideBase: String? = null
                        var lastErr: LoadErrorEntry? = null
                        val res = fetchWithDiagnostics(
                            primaryUrl = src.primaryBase + primaryProbe,
                            mirrorUrl = src.mirrorBase + primaryProbe,
                            extraMirrorUrls = src.extraMirrorsFor(primaryProbe),
                            maxRetries = 1,
                            useFastProbeClient = true,
                            shortCircuitOn404 = true,
                        )
                        if (res is FetchResult.Success) {
                            prefetched[primaryProbe] = res
                        } else {
                            if (res is FetchResult.Failure && !res.isNotFound) {
                                lastErr = LoadErrorEntry(
                                    district = districtBn,
                                    sourceId = src.sourceId,
                                    fileType = "probe",
                                    url = res.url,
                                    httpCode = res.httpCode,
                                    errorType = res.errorType,
                                    message = res.message,
                                    attempts = res.attempts,
                                )
                            }
                            if (src.sourceId == "main" || src.fallbackBase != null) {
                                val alt = fetchWithDiagnostics(
                                    primaryUrl = src.primaryBase + "manifest.json",
                                    mirrorUrl = src.mirrorBase + "manifest.json",
                                    extraMirrorUrls = src.extraMirrorsFor("manifest.json"),
                                    maxRetries = 1,
                                    useFastProbeClient = true,
                                    shortCircuitOn404 = true,
                                )
                                if (alt is FetchResult.Success) prefetched["manifest.json"] = alt
                            }
                            if (prefetched.isEmpty() && src.fallbackBase != null) {
                                val fb = fetchWithDiagnostics(
                                    primaryUrl = src.fallbackBase + primaryProbe,
                                    maxRetries = 1,
                                    allowMirrorFallback = false,
                                    useFastProbeClient = true,
                                    shortCircuitOn404 = true,
                                )
                                if (fb is FetchResult.Success) {
                                    prefetched[primaryProbe] = fb
                                    overrideBase = src.fallbackBase
                                }
                            }
                        }
                        if (prefetched.isEmpty() && lastErr != null) onError(lastErr)
                        if (prefetched.isNotEmpty()) ProbedDistrictSource(src, prefetched, overrideBase) else null
                    }
                }
            }.awaitAll().filterNotNull()
        }

        var hits = probeList(toProbe)
        // If cached source IDs returned nothing (stale cache), fall back to full 17-repo scan automatically
        if (hits.isEmpty() && toProbe.size < candidates.size) {
            persistDistrictSources(districtBn, null)
            hits = probeList(candidates)
        }

        if (hits.isNotEmpty()) {
            persistDistrictSources(districtBn, hits.map { it.source.sourceId }.toSet())
        }
        hits to candidates.size
    }

    /**
     * Streams every decoded chunk directly to Room via [onChunkRecords] so heap usage stays tiny
     * even for huge districts across all 16 databases.
     */
    suspend fun loadDistrictAggregatedStreaming(
        districtBn: String,
        divisionBn: String,
        onChunkRecords: suspend (List<VoterRecord>) -> Unit,
        getCurrentDbCount: suspend () -> Int,
        onProgress: (LoaderProgress) -> Unit = {},
    ): DistrictSyncReport = coroutineScope {
        val overallStart = System.currentTimeMillis()
        val allErrors = mutableListOf<LoadErrorEntry>()
        val errorMutex = Mutex()
        val mergedUpMap = mutableMapOf<String, MutableSet<String>>()
        val placeMutex = Mutex()
        val dbWriteMutex = Mutex()

        suspend fun logError(e: LoadErrorEntry) {
            errorMutex.withLock {
                if (allErrors.size < MAX_ERROR_LOGS_IN_RAM) {
                    allErrors.add(e)
                }
            }
        }

        suspend fun persistChunkAndPlaces(records: List<VoterRecord>, places: Map<String, Set<String>>) {
            if (records.isNotEmpty()) {
                dbWriteMutex.withLock { onChunkRecords(records) }
            }
            if (places.isNotEmpty()) {
                placeMutex.withLock {
                    places.forEach { (up, unions) ->
                        mergedUpMap.getOrPut(up) { mutableSetOf() }.addAll(unions)
                    }
                }
            }
        }

        onProgress(
            LoaderProgress(
                active = true,
                district = districtBn,
                phaseLabel = "$districtBn: ১৬টি ডাটাবেজ + main স্ক্যান হচ্ছে...",
                progress = 0.08f,
            ),
        )

        val (sources, totalChecked) = findAllDistrictSourcesWithPrefetch(districtBn) { e ->
            if (allErrors.size < MAX_ERROR_LOGS_IN_RAM) allErrors.add(e)
        }

        BangladeshData.BD_DATA[divisionBn]?.get(districtBn).orEmpty()
            .forEach { mergedUpMap.getOrPut(it) { mutableSetOf() } }

        if (sources.isEmpty()) {
            val summary = DistrictManifestSummary(
                district = districtBn,
                totalSourcesChecked = totalChecked,
                sourcesFound = 0,
                sourcesSucceeded = 0,
                expectedFiles = 0,
                loadedFiles = 0,
                failedFiles = allErrors.count { it.errorType != "MISSING" },
                notFoundFiles = 0,
                totalRawRecords = 0,
                uniqueRecords = getCurrentDbCount(),
                totalUpazilas = mergedUpMap.size,
                totalUnions = mergedUpMap.values.sumOf { it.size },
                durationMs = System.currentTimeMillis() - overallStart,
                lastSyncedAt = System.currentTimeMillis(),
                status = VerificationStatus.FAILED,
                sourceReports = emptyList(),
            )
            onProgress(LoaderProgress(active = false))
            return@coroutineScope DistrictSyncReport(
                uniqueRecordsInDb = summary.uniqueRecords,
                upazilaUnions = mergedUpMap,
                manifestSummary = summary,
                errors = allErrors,
            )
        }

        val sourceReports = mutableListOf<SourceLoadReport>()
        var totalExpectedFiles = 0
        var totalLoadedFiles = 0
        var totalFailedFiles = 0
        var totalNotFoundFiles = 0
        var totalRawRecords = 0
        val workerLimit = config.maxConcurrency.coerceIn(2, 10)
        val sem = Semaphore(workerLimit)
        val activeWorkers = AtomicInteger(0)

        for ((sIdx, probed) in sources.withIndex()) {
            val src = probed.source
            val srcStart = System.currentTimeMillis()
            var mirrorUsed = false
            var manifestFound = false
            var loadedMeta = 0
            val expectedMeta = 2
            var loadedSample = 0
            var failedCount = 0
            var notFoundCount = 0
            var retriedCount = 0
            var srcRecordsParsed = 0
            var combinedHint = VoterDecoder.ManifestHint()
            var activePrimaryBase = probed.overridePrimaryBase ?: src.primaryBase
            val activeMirrorBase = src.mirrorBase

            val progressBase = 0.12f + (sIdx.toFloat() / sources.size) * 0.85f
            val progressSpan = 0.85f / sources.size

            onProgress(
                LoaderProgress(
                    active = true,
                    district = districtBn,
                    phaseLabel = "$districtBn [${src.sourceId}]: meta/manifest যাচাই (${sIdx + 1}/${sources.size})",
                    progress = progressBase,
                    currentSourceIndex = sIdx + 1,
                    totalSourcesFound = sources.size,
                    recordsSoFar = totalRawRecords,
                ),
            )

            // 1) meta-<folder>.js + manifest.json + default sample-<folder>.js ALL in parallel!
            val defaultSamplePath = "sample-${src.folder}.js"
            val defaultSampleDeferred = async {
                fetchWithDiagnostics(
                    primaryUrl = activePrimaryBase + defaultSamplePath,
                    mirrorUrl = activeMirrorBase + defaultSamplePath,
                    extraMirrorUrls = src.extraMirrorsFor(defaultSamplePath),
                    maxRetries = config.maxRetries,
                )
            }
            val metaFiles = listOf("meta-${src.folder}.js", "manifest.json")
            val metaResults = metaFiles.map { mf ->
                async {
                    val pre = probed.prefetched[mf]
                    if (pre != null) {
                        mf to pre
                    } else {
                        mf to fetchWithDiagnostics(
                            primaryUrl = activePrimaryBase + mf,
                            mirrorUrl = activeMirrorBase + mf,
                            extraMirrorUrls = src.extraMirrorsFor(mf),
                            maxRetries = 1,
                            useFastProbeClient = true,
                            shortCircuitOn404 = true,
                        )
                    }
                }
            }.awaitAll()
            for ((mf, res) in metaResults) {
                when (res) {
                    is FetchResult.Success -> {
                        if (res.usedMirror) mirrorUsed = true
                        if (res.attempts > 1) retriedCount += (res.attempts - 1)
                        loadedMeta++
                        manifestFound = true
                        try {
                            val decoded = VoterDecoder.decodePayload(res.data, src.sourceId, res.url, districtBn, divisionBn)
                            srcRecordsParsed += decoded.records.size
                            combinedHint = VoterDecoder.ManifestHint(
                                explicitChunkPaths = (combinedHint.explicitChunkPaths + decoded.manifestHint.explicitChunkPaths).distinct(),
                                totalChunks = listOfNotNull(combinedHint.totalChunks, decoded.manifestHint.totalChunks).maxOrNull(),
                                samplePaths = (combinedHint.samplePaths + decoded.manifestHint.samplePaths).distinct(),
                                hasManifestInfo = combinedHint.hasManifestInfo || decoded.manifestHint.hasManifestInfo,
                            )
                            persistChunkAndPlaces(decoded.records, decoded.upazilaUnions)
                        } catch (oom: OutOfMemoryError) {
                            System.gc()
                            failedCount++
                            logError(
                                LoadErrorEntry(
                                    district = districtBn,
                                    sourceId = src.sourceId,
                                    fileType = "meta",
                                    url = res.url,
                                    httpCode = res.httpCode,
                                    errorType = "OUT_OF_MEMORY",
                                    message = "মেমরি পূর্ণ: meta ডিকোড বাদ দেওয়া হয়েছে",
                                    attempts = res.attempts,
                                ),
                            )
                        } catch (e: Exception) {
                            failedCount++
                            logError(
                                LoadErrorEntry(
                                    district = districtBn,
                                    sourceId = src.sourceId,
                                    fileType = "meta",
                                    url = res.url,
                                    httpCode = res.httpCode,
                                    errorType = "DECODE_ERROR",
                                    message = e.message ?: "Meta decode failed",
                                    attempts = res.attempts,
                                ),
                            )
                        }
                    }
                    is FetchResult.Failure -> {
                        if (res.isNotFound) {
                            notFoundCount++
                            if (mf.startsWith("meta-") && src.fallbackBase != null) {
                                val fb = fetchWithDiagnostics(
                                    primaryUrl = src.fallbackBase + mf,
                                    maxRetries = 2,
                                    allowMirrorFallback = false,
                                )
                                if (fb is FetchResult.Success) {
                                    activePrimaryBase = src.fallbackBase
                                    loadedMeta++
                                    manifestFound = true
                                    runCatching {
                                        VoterDecoder.decodePayload(fb.data, src.sourceId, fb.url, districtBn, divisionBn)
                                    }.onSuccess { decoded ->
                                        srcRecordsParsed += decoded.records.size
                                        combinedHint = decoded.manifestHint
                                        persistChunkAndPlaces(decoded.records, decoded.upazilaUnions)
                                    }
                                }
                            }
                        } else {
                            failedCount++
                            logError(
                                LoadErrorEntry(
                                    district = districtBn,
                                    sourceId = src.sourceId,
                                    fileType = "meta",
                                    url = res.url,
                                    httpCode = res.httpCode,
                                    errorType = res.errorType,
                                    message = res.message,
                                    attempts = res.attempts,
                                ),
                            )
                        }
                    }
                }
            }

            // 2) sample-<folder>.js (already in-flight!) + any extra manifest samples in parallel
            val sampleList = (listOf(defaultSamplePath) + combinedHint.samplePaths).distinct()
            val expectedSample = sampleList.size
            val sampleResults = sampleList.map { sf ->
                async {
                    if (sf == defaultSamplePath) {
                        sf to defaultSampleDeferred.await()
                    } else {
                        sf to fetchWithDiagnostics(
                            primaryUrl = activePrimaryBase + sf,
                            mirrorUrl = activeMirrorBase + sf,
                            extraMirrorUrls = src.extraMirrorsFor(sf),
                            maxRetries = config.maxRetries,
                        )
                    }
                }
            }.awaitAll()
            for ((_, res) in sampleResults) {
                when (res) {
                    is FetchResult.Success -> {
                        if (res.usedMirror) mirrorUsed = true
                        if (res.attempts > 1) retriedCount += (res.attempts - 1)
                        loadedSample++
                        try {
                            val decoded = VoterDecoder.decodePayload(res.data, src.sourceId, res.url, districtBn, divisionBn)
                            srcRecordsParsed += decoded.records.size
                            persistChunkAndPlaces(decoded.records, decoded.upazilaUnions)
                            if (decoded.records.isNotEmpty()) {
                                onProgress(
                                    LoaderProgress(
                                        active = true,
                                        district = districtBn,
                                        phaseLabel = "$districtBn [${src.sourceId}]: প্রাথমিক ডাটা প্রস্তুত (${totalRawRecords + srcRecordsParsed} রেকর্ড)",
                                        progress = progressBase + 0.04f * progressSpan,
                                        currentSourceIndex = sIdx + 1,
                                        totalSourcesFound = sources.size,
                                        loadedFiles = totalLoadedFiles + loadedMeta + loadedSample,
                                        expectedFiles = totalExpectedFiles + expectedMeta + expectedSample,
                                        failedFiles = totalFailedFiles + failedCount,
                                        recordsSoFar = totalRawRecords + srcRecordsParsed,
                                        activeWorkers = 1,
                                    ),
                                )
                            }
                        } catch (oom: OutOfMemoryError) {
                            System.gc()
                            failedCount++
                            logError(
                                LoadErrorEntry(
                                    district = districtBn,
                                    sourceId = src.sourceId,
                                    fileType = "sample",
                                    url = res.url,
                                    httpCode = res.httpCode,
                                    errorType = "OUT_OF_MEMORY",
                                    message = "মেমরি পূর্ণ: sample ডিকোড বাদ দেওয়া হয়েছে",
                                    attempts = res.attempts,
                                ),
                            )
                        } catch (e: Exception) {
                            failedCount++
                            logError(
                                LoadErrorEntry(
                                    district = districtBn,
                                    sourceId = src.sourceId,
                                    fileType = "sample",
                                    url = res.url,
                                    httpCode = res.httpCode,
                                    errorType = "DECODE_ERROR",
                                    message = e.message ?: "Sample decode failed",
                                    attempts = res.attempts,
                                ),
                            )
                        }
                    }
                    is FetchResult.Failure -> {
                        if (res.isNotFound) notFoundCount++
                        else {
                            failedCount++
                            logError(
                                LoadErrorEntry(
                                    district = districtBn,
                                    sourceId = src.sourceId,
                                    fileType = "sample",
                                    url = res.url,
                                    httpCode = res.httpCode,
                                    errorType = res.errorType,
                                    message = res.message,
                                    attempts = res.attempts,
                                ),
                            )
                        }
                    }
                }
            }

            // 3) Chunked manifest execution OR adaptive probing (bounded batches = flat RAM!)
            val hintTotal = combinedHint.totalChunks
            val explicitChunks: List<String> = when {
                combinedHint.explicitChunkPaths.isNotEmpty() -> combinedHint.explicitChunkPaths
                hintTotal != null && hintTotal > 0 -> (0 until hintTotal).map { "data/c$it.js" }
                else -> emptyList()
            }

            val discoveryMode: String
            val expectedChunks: Int
            var loadedChunks = 0

            if (explicitChunks.isNotEmpty()) {
                discoveryMode = "manifest"
                expectedChunks = explicitChunks.size
                val doneCounter = AtomicInteger(0)
                val loadedCounter = AtomicInteger(0)
                val failCounter = AtomicInteger(0)
                val nfCounter = AtomicInteger(0)
                val retryCounter = AtomicInteger(0)
                val parsedCounter = AtomicInteger(0)
                val mirrorHit = AtomicBoolean(mirrorUsed)

                // Sliding-window Channel pool: zero wave-barrier stalling, flat workerLimit memory
                val workQueue = Channel<String>(capacity = Channel.UNLIMITED)
                explicitChunks.forEach { workQueue.trySend(it) }
                workQueue.close()

                val workerJobs = List(minOf(workerLimit, explicitChunks.size)) {
                    launch {
                        for (relPath in workQueue) {
                            val w = activeWorkers.incrementAndGet()
                            try {
                                val res = fetchWithDiagnostics(
                                    primaryUrl = activePrimaryBase + relPath,
                                    mirrorUrl = activeMirrorBase + relPath,
                                    extraMirrorUrls = src.extraMirrorsFor(relPath),
                                    maxRetries = config.maxRetries,
                                )
                                when (res) {
                                    is FetchResult.Success -> {
                                        if (res.usedMirror) mirrorHit.set(true)
                                        if (res.attempts > 1) retryCounter.addAndGet(res.attempts - 1)
                                        loadedCounter.incrementAndGet()
                                        try {
                                            val decoded = VoterDecoder.decodePayload(res.data, src.sourceId, res.url, districtBn, divisionBn)
                                            parsedCounter.addAndGet(decoded.records.size)
                                            persistChunkAndPlaces(decoded.records, decoded.upazilaUnions)
                                        } catch (oom: OutOfMemoryError) {
                                            System.gc()
                                            failCounter.incrementAndGet()
                                            logError(
                                                LoadErrorEntry(
                                                    district = districtBn,
                                                    sourceId = src.sourceId,
                                                    fileType = "data",
                                                    url = res.url,
                                                    httpCode = res.httpCode,
                                                    errorType = "OUT_OF_MEMORY",
                                                    message = "চাঙ্ক ডিকোডে মেমরি পূর্ণ",
                                                    attempts = res.attempts,
                                                ),
                                            )
                                        } catch (e: Exception) {
                                            failCounter.incrementAndGet()
                                            logError(
                                                LoadErrorEntry(
                                                    district = districtBn,
                                                    sourceId = src.sourceId,
                                                    fileType = "data",
                                                    url = res.url,
                                                    httpCode = res.httpCode,
                                                    errorType = "DECODE_ERROR",
                                                    message = e.message ?: "Chunk decode failed",
                                                    attempts = res.attempts,
                                                ),
                                            )
                                        }
                                    }
                                    is FetchResult.Failure -> {
                                        if (res.isNotFound) nfCounter.incrementAndGet()
                                        else failCounter.incrementAndGet()
                                        logError(
                                            LoadErrorEntry(
                                                district = districtBn,
                                                sourceId = src.sourceId,
                                                fileType = "data",
                                                url = res.url,
                                                httpCode = res.httpCode,
                                                errorType = res.errorType,
                                                message = res.message,
                                                attempts = res.attempts,
                                            ),
                                        )
                                    }
                                }
                            } finally {
                                activeWorkers.decrementAndGet()
                                val d = doneCounter.incrementAndGet()
                                if (d % 2 == 0 || d == expectedChunks) {
                                    onProgress(
                                        LoaderProgress(
                                            active = true,
                                            district = districtBn,
                                            phaseLabel = "$districtBn [${src.sourceId}]: $d/$expectedChunks চাঙ্ক (ম্যানিফেস্ট)",
                                            progress = progressBase + (d.toFloat() / expectedChunks) * progressSpan,
                                            currentSourceIndex = sIdx + 1,
                                            totalSourcesFound = sources.size,
                                            loadedFiles = totalLoadedFiles + loadedMeta + loadedSample + loadedCounter.get(),
                                            expectedFiles = totalExpectedFiles + expectedMeta + expectedSample + expectedChunks,
                                            failedFiles = totalFailedFiles + failedCount + failCounter.get(),
                                            recordsSoFar = totalRawRecords + srcRecordsParsed + parsedCounter.get(),
                                            activeWorkers = w,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
                workerJobs.forEach { it.join() }

                loadedChunks += loadedCounter.get()
                failedCount += failCounter.get()
                notFoundCount += nfCounter.get()
                retriedCount += retryCounter.get()
                srcRecordsParsed += parsedCounter.get()
                if (mirrorHit.get()) mirrorUsed = true
            } else {
                discoveryMode = "adaptive_probe"
                var nextIdx = 0
                var consecutive404 = 0
                var maxDiscovered = 0
                val hardSafetyLimit = 5000

                while (nextIdx < hardSafetyLimit && consecutive404 < config.adaptiveConsecutive404Stop) {
                    val batchIndices = (nextIdx until minOf(nextIdx + workerLimit, hardSafetyLimit)).toList()
                    nextIdx += batchIndices.size

                    val batchOutcomes = batchIndices.map { i ->
                        async {
                            sem.withPermit {
                                activeWorkers.incrementAndGet()
                                try {
                                    val relPath = "data/c$i.js"
                                    val res = fetchWithDiagnostics(
                                        primaryUrl = activePrimaryBase + relPath,
                                        mirrorUrl = activeMirrorBase + relPath,
                                        extraMirrorUrls = src.extraMirrorsFor(relPath),
                                        maxRetries = config.maxRetries,
                                        shortCircuitOn404 = preferredHostPrefix != null,
                                    )
                                    if (res is FetchResult.Success) {
                                        var parsedCount = 0
                                        var decodeErr: LoadErrorEntry? = null
                                        try {
                                            val decoded = VoterDecoder.decodePayload(res.data, src.sourceId, res.url, districtBn, divisionBn)
                                            parsedCount = decoded.records.size
                                            persistChunkAndPlaces(decoded.records, decoded.upazilaUnions)
                                        } catch (oom: OutOfMemoryError) {
                                            System.gc()
                                            decodeErr = LoadErrorEntry(
                                                district = districtBn,
                                                sourceId = src.sourceId,
                                                fileType = "data",
                                                url = res.url,
                                                httpCode = res.httpCode,
                                                errorType = "OUT_OF_MEMORY",
                                                message = "চাঙ্ক ডিকোডে মেমরি পূর্ণ",
                                                attempts = res.attempts,
                                            )
                                        } catch (e: Exception) {
                                            decodeErr = LoadErrorEntry(
                                                district = districtBn,
                                                sourceId = src.sourceId,
                                                fileType = "data",
                                                url = res.url,
                                                httpCode = res.httpCode,
                                                errorType = "DECODE_ERROR",
                                                message = e.message ?: "Chunk decode failed",
                                                attempts = res.attempts,
                                            )
                                        }
                                        // Release raw response body immediately!
                                        ChunkOutcome.Loaded(i, res.usedMirror, (res.attempts - 1).coerceAtLeast(0), parsedCount, decodeErr)
                                    } else {
                                        val fail = res as FetchResult.Failure
                                        ChunkOutcome.Failed(i, fail)
                                    }
                                } finally {
                                    activeWorkers.decrementAndGet()
                                }
                            }
                        }
                    }.awaitAll().sortedBy { it.index }

                    for (out in batchOutcomes) {
                        when (out) {
                            is ChunkOutcome.Loaded -> {
                                consecutive404 = 0
                                maxDiscovered = out.index + 1
                                if (out.usedMirror) mirrorUsed = true
                                retriedCount += out.retries
                                loadedChunks++
                                srcRecordsParsed += out.parsedCount
                                out.decodeError?.let {
                                    failedCount++
                                    logError(it)
                                }
                            }
                            is ChunkOutcome.Failed -> {
                                val res = out.failure
                                if (res.isNotFound) {
                                    consecutive404++
                                    if (maxDiscovered == 0 || consecutive404 <= 3) notFoundCount++
                                } else {
                                    consecutive404 = 0
                                    failedCount++
                                    logError(
                                        LoadErrorEntry(
                                            district = districtBn,
                                            sourceId = src.sourceId,
                                            fileType = "data",
                                            url = res.url,
                                            httpCode = res.httpCode,
                                            errorType = res.errorType,
                                            message = res.message,
                                            attempts = res.attempts,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    val adaptiveFraction = (nextIdx.toFloat() / (nextIdx + 220f)).coerceIn(0f, 0.96f)
                    onProgress(
                        LoaderProgress(
                            active = true,
                            district = districtBn,
                            phaseLabel = "$districtBn [${src.sourceId}]: স্ক্যান #$nextIdx ($loadedChunks লোড, ${totalRawRecords + srcRecordsParsed} রেকর্ড)",
                            progress = progressBase + adaptiveFraction * progressSpan,
                            currentSourceIndex = sIdx + 1,
                            totalSourcesFound = sources.size,
                            loadedFiles = totalLoadedFiles + loadedMeta + loadedSample + loadedChunks,
                            expectedFiles = totalExpectedFiles + expectedMeta + expectedSample + maxDiscovered,
                            failedFiles = totalFailedFiles + failedCount,
                            recordsSoFar = totalRawRecords + srcRecordsParsed,
                            activeWorkers = workerLimit,
                        ),
                    )
                }
                expectedChunks = maxDiscovered
            }

            val srcStatus = when {
                srcRecordsParsed > 0 && failedCount == 0 && discoveryMode == "manifest" -> VerificationStatus.VERIFIED
                srcRecordsParsed > 0 && failedCount == 0 -> VerificationStatus.ADAPTIVE
                srcRecordsParsed > 0 && failedCount > 0 -> VerificationStatus.PARTIAL
                else -> VerificationStatus.FAILED
            }

            sourceReports.add(
                SourceLoadReport(
                    sourceId = src.sourceId,
                    repoName = src.repoName,
                    primaryUrl = activePrimaryBase,
                    mirrorUsed = mirrorUsed,
                    manifestFound = manifestFound,
                    discoveryMode = discoveryMode,
                    expectedMetaCount = expectedMeta,
                    loadedMetaCount = loadedMeta,
                    expectedSampleCount = expectedSample,
                    loadedSampleCount = loadedSample,
                    expectedDataChunks = expectedChunks,
                    loadedDataChunks = loadedChunks,
                    failedCount = failedCount,
                    notFoundCount = notFoundCount,
                    retriedCount = retriedCount,
                    recordsParsed = srcRecordsParsed,
                    durationMs = System.currentTimeMillis() - srcStart,
                    status = srcStatus,
                ),
            )

            totalExpectedFiles += expectedMeta + expectedSample + expectedChunks
            totalLoadedFiles += loadedMeta + loadedSample + loadedChunks
            totalFailedFiles += failedCount
            totalNotFoundFiles += notFoundCount
            totalRawRecords += srcRecordsParsed
        }

        val uniqueDbCount = getCurrentDbCount()
        val succeededSources = sourceReports.count { it.recordsParsed > 0 }
        if (succeededSources == 0) {
            persistDistrictSources(districtBn, null)
        }
        val overallStatus = when {
            succeededSources > 0 && totalFailedFiles == 0 && sourceReports.all { it.discoveryMode == "manifest" } ->
                VerificationStatus.VERIFIED
            succeededSources > 0 && totalFailedFiles == 0 -> VerificationStatus.ADAPTIVE
            succeededSources > 0 -> VerificationStatus.PARTIAL
            else -> VerificationStatus.FAILED
        }

        val summary = DistrictManifestSummary(
            district = districtBn,
            totalSourcesChecked = totalChecked,
            sourcesFound = sources.size,
            sourcesSucceeded = succeededSources,
            expectedFiles = totalExpectedFiles,
            loadedFiles = totalLoadedFiles,
            failedFiles = totalFailedFiles,
            notFoundFiles = totalNotFoundFiles,
            totalRawRecords = totalRawRecords,
            uniqueRecords = uniqueDbCount,
            totalUpazilas = mergedUpMap.size,
            totalUnions = mergedUpMap.values.sumOf { it.size },
            durationMs = System.currentTimeMillis() - overallStart,
            lastSyncedAt = System.currentTimeMillis(),
            status = overallStatus,
            sourceReports = sourceReports,
        )

        onProgress(LoaderProgress(active = false))

        DistrictSyncReport(
            uniqueRecordsInDb = uniqueDbCount,
            upazilaUnions = mergedUpMap,
            manifestSummary = summary,
            errors = allErrors,
        )
    }

    private fun resolveUnionShardPaths(
        unionFiles: Map<String, Map<String, List<String>>>,
        upazilaBn: String,
        unionBn: String,
    ): List<String> {
        if (unionFiles.isEmpty()) return emptyList()
        val normUp = BanglaUtils.normPlace(upazilaBn)
        val normUn = BanglaUtils.normPlace(unionBn)
        if (normUn.isEmpty()) return emptyList()
        val matched = linkedSetOf<String>()
        unionFiles.forEach { (upKey, unMap) ->
            val nu = BanglaUtils.normPlace(upKey)
            val upMatches = normUp.isEmpty() || nu == "সাধারন" || nu == "সাধারণ" ||
                nu == normUp || nu.contains(normUp) || normUp.contains(nu)
            if (upMatches) {
                unMap.forEach { (unKey, paths) ->
                    val nun = BanglaUtils.normPlace(unKey)
                    if (nun == normUn || nun.contains(normUn) || normUn.contains(nun)) {
                        matched.addAll(paths)
                    }
                }
            }
        }
        return matched.toList()
    }

    /**
     * Union-First Fast Loader:
     * 1) Checks union_index.json / meta-*.js / manifest.json (or convention unions/<up>/<un>.js|.json)
     *    for an individual ~26k-record union shard.
     * 2) If found, downloads & decodes ONLY that union file in <1s!
     * 3) If no union shard exists on the repo yet, transparently falls back to district chunk streaming.
     */
    suspend fun loadUnionAggregatedStreaming(
        districtBn: String,
        divisionBn: String,
        upazilaBn: String,
        unionBn: String,
        onChunkRecords: suspend (List<VoterRecord>) -> Unit,
        getCurrentDistrictCount: suspend () -> Int,
        getCurrentUnionCount: suspend () -> Int,
        onProgress: (LoaderProgress) -> Unit = {},
    ): UnionSyncReport = coroutineScope {
        val overallStart = System.currentTimeMillis()
        val allErrors = mutableListOf<LoadErrorEntry>()
        val errorMutex = Mutex()
        val mergedUpMap = mutableMapOf<String, MutableSet<String>>()
        val placeMutex = Mutex()
        val dbWriteMutex = Mutex()

        suspend fun logError(e: LoadErrorEntry) {
            errorMutex.withLock {
                if (allErrors.size < MAX_ERROR_LOGS_IN_RAM) allErrors.add(e)
            }
        }

        suspend fun persistChunkAndPlaces(records: List<VoterRecord>, places: Map<String, Set<String>>) {
            if (records.isNotEmpty()) {
                dbWriteMutex.withLock { onChunkRecords(records) }
            }
            if (places.isNotEmpty()) {
                placeMutex.withLock {
                    places.forEach { (up, unions) ->
                        mergedUpMap.getOrPut(up) { mutableSetOf() }.addAll(unions)
                    }
                }
            }
        }

        onProgress(
            LoaderProgress(
                active = true,
                district = districtBn,
                phaseLabel = "$unionBn: ইউনিয়ন ফাইল খোঁজা হচ্ছে...",
                progress = 0.08f,
            ),
        )

        val (sources, totalChecked) = findAllDistrictSourcesWithPrefetch(districtBn) { e ->
            if (allErrors.size < MAX_ERROR_LOGS_IN_RAM) allErrors.add(e)
        }

        if (sources.isEmpty()) {
            val districtReport = loadDistrictAggregatedStreaming(
                districtBn = districtBn,
                divisionBn = divisionBn,
                onChunkRecords = onChunkRecords,
                getCurrentDbCount = getCurrentDistrictCount,
                onProgress = onProgress,
            )
            return@coroutineScope UnionSyncReport(
                unionRecordCount = getCurrentUnionCount(),
                districtRecordCount = districtReport.uniqueRecordsInDb,
                upazilaUnions = districtReport.upazilaUnions,
                manifestSummary = districtReport.manifestSummary,
                errors = districtReport.errors,
                usedUnionShard = false,
            )
        }

        data class ShardCandidate(
            val probed: ProbedDistrictSource,
            val activeBase: String,
            val shardPaths: List<String>,
            val prefetchedSuccess: FetchResult.Success<String>? = null,
        )

        val normUp = BanglaUtils.normPlace(upazilaBn)
        val normUn = BanglaUtils.normPlace(unionBn)

        val shardMatches = sources.map { probed ->
            async {
                val src = probed.source
                val activeBase = probed.overridePrimaryBase ?: src.primaryBase
                val metaFiles = listOf("union_index.json", "meta-${src.folder}.js", "manifest.json")
                val metaResults = metaFiles.map { mf ->
                    async {
                        val pre = probed.prefetched[mf]
                        if (pre != null) mf to pre
                        else mf to fetchWithDiagnostics(
                            primaryUrl = activeBase + mf,
                            mirrorUrl = src.mirrorBase + mf,
                            extraMirrorUrls = src.extraMirrorsFor(mf),
                            maxRetries = 1,
                            useFastProbeClient = true,
                            shortCircuitOn404 = true,
                        )
                    }
                }.awaitAll()

                var unionFilesMap = emptyMap<String, Map<String, List<String>>>()
                for ((_, res) in metaResults) {
                    if (res is FetchResult.Success) {
                        runCatching {
                            VoterDecoder.decodePayload(res.data, src.sourceId, res.url, districtBn, divisionBn)
                        }.onSuccess { decoded ->
                            decoded.upazilaUnions.forEach { (u, set) ->
                                mergedUpMap.getOrPut(u) { mutableSetOf() }.addAll(set)
                            }
                            if (decoded.manifestHint.unionFiles.isNotEmpty()) {
                                val combined = linkedMapOf<String, MutableMap<String, MutableList<String>>>()
                                fun mergeInto(m: Map<String, Map<String, List<String>>>) {
                                    m.forEach { (up, unMap) ->
                                        val tu = combined.getOrPut(up) { linkedMapOf() }
                                        unMap.forEach { (un, ps) ->
                                            val list = tu.getOrPut(un) { mutableListOf() }
                                            ps.forEach { if (it !in list) list.add(it) }
                                        }
                                    }
                                }
                                mergeInto(unionFilesMap)
                                mergeInto(decoded.manifestHint.unionFiles)
                                unionFilesMap = combined
                            }
                        }
                    }
                }

                val explicitShards = resolveUnionShardPaths(unionFilesMap, upazilaBn, unionBn)
                if (explicitShards.isNotEmpty()) {
                    return@async ShardCandidate(probed, activeBase, explicitShards)
                }

                // Fast convention probe (1-shot probe for pre-split unions/<up>/<un>.js|.json)
                if (normUp.isNotEmpty() && normUn.isNotEmpty()) {
                    for (ext in listOf("js", "json")) {
                        val rel = "unions/$normUp/$normUn.$ext"
                        val probeRes = fetchWithDiagnostics(
                            primaryUrl = activeBase + rel,
                            mirrorUrl = src.mirrorBase + rel,
                            extraMirrorUrls = src.extraMirrorsFor(rel),
                            maxRetries = 1,
                            useFastProbeClient = true,
                            shortCircuitOn404 = true,
                        )
                        if (probeRes is FetchResult.Success) {
                            return@async ShardCandidate(probed, activeBase, listOf(rel), probeRes)
                        }
                    }
                }
                null
            }
        }.awaitAll().filterNotNull()

        if (shardMatches.isEmpty()) {
            // No union-split files hosted yet for this district -> seamlessly stream district chunks
            val districtReport = loadDistrictAggregatedStreaming(
                districtBn = districtBn,
                divisionBn = divisionBn,
                onChunkRecords = onChunkRecords,
                getCurrentDbCount = getCurrentDistrictCount,
                onProgress = onProgress,
            )
            return@coroutineScope UnionSyncReport(
                unionRecordCount = getCurrentUnionCount(),
                districtRecordCount = districtReport.uniqueRecordsInDb,
                upazilaUnions = districtReport.upazilaUnions,
                manifestSummary = districtReport.manifestSummary,
                errors = districtReport.errors,
                usedUnionShard = false,
            )
        }

        // Fast Union-Only Download Path (~26k records)
        val totalShardFiles = shardMatches.sumOf { it.shardPaths.size }
        val doneCounter = AtomicInteger(0)
        val parsedCounter = AtomicInteger(0)
        val failCounter = AtomicInteger(0)
        val loadedCounter = AtomicInteger(0)
        val workerLimit = config.maxConcurrency.coerceIn(2, 10)
        val sourceReports = mutableListOf<SourceLoadReport>()

        onProgress(
            LoaderProgress(
                active = true,
                district = districtBn,
                phaseLabel = "⚡ $unionBn: ইউনিয়ন ফাইল লোড হচ্ছে ($totalShardFiles টি)...",
                progress = 0.25f,
                expectedFiles = totalShardFiles,
            ),
        )

        val tasks = shardMatches.flatMap { match ->
            match.shardPaths.map { path -> Triple(match, path, match.prefetchedSuccess?.takeIf { match.shardPaths.size == 1 }) }
        }
        val workQueue = Channel<Triple<ShardCandidate, String, FetchResult.Success<String>?>>(Channel.UNLIMITED)
        tasks.forEach { workQueue.trySend(it) }
        workQueue.close()

        val jobs = List(minOf(workerLimit, tasks.size.coerceAtLeast(1))) {
            launch {
                for ((match, relPath, preRes) in workQueue) {
                    val src = match.probed.source
                    val res = preRes ?: fetchWithDiagnostics(
                        primaryUrl = match.activeBase + relPath,
                        mirrorUrl = src.mirrorBase + relPath,
                        extraMirrorUrls = src.extraMirrorsFor(relPath),
                        maxRetries = config.maxRetries,
                    )
                    when (res) {
                        is FetchResult.Success -> {
                            loadedCounter.incrementAndGet()
                            try {
                                val decoded = VoterDecoder.decodePayload(res.data, src.sourceId, res.url, districtBn, divisionBn)
                                parsedCounter.addAndGet(decoded.records.size)
                                persistChunkAndPlaces(decoded.records, decoded.upazilaUnions)
                            } catch (e: Exception) {
                                failCounter.incrementAndGet()
                                logError(
                                    LoadErrorEntry(
                                        district = districtBn,
                                        sourceId = src.sourceId,
                                        fileType = "union_shard",
                                        url = res.url,
                                        httpCode = res.httpCode,
                                        errorType = "DECODE_ERROR",
                                        message = e.message ?: "Union decode failed",
                                        attempts = res.attempts,
                                    ),
                                )
                            }
                        }
                        is FetchResult.Failure -> {
                            failCounter.incrementAndGet()
                            logError(
                                LoadErrorEntry(
                                    district = districtBn,
                                    sourceId = src.sourceId,
                                    fileType = "union_shard",
                                    url = res.url,
                                    httpCode = res.httpCode,
                                    errorType = res.errorType,
                                    message = res.message,
                                    attempts = res.attempts,
                                ),
                            )
                        }
                    }
                    val done = doneCounter.incrementAndGet()
                    onProgress(
                        LoaderProgress(
                            active = true,
                            district = districtBn,
                            phaseLabel = "⚡ $unionBn: $done/$totalShardFiles ফাইল (${parsedCounter.get()} রেকর্ড)",
                            progress = 0.25f + (done.toFloat() / totalShardFiles.coerceAtLeast(1)) * 0.72f,
                            loadedFiles = loadedCounter.get(),
                            expectedFiles = totalShardFiles,
                            failedFiles = failCounter.get(),
                            recordsSoFar = parsedCounter.get(),
                            activeWorkers = 1,
                        ),
                    )
                }
            }
        }
        jobs.forEach { it.join() }

        val unionCount = getCurrentUnionCount()
        val districtCount = getCurrentDistrictCount()
        val parsed = parsedCounter.get()
        val failed = failCounter.get()
        shardMatches.forEach { match ->
            sourceReports.add(
                SourceLoadReport(
                    sourceId = match.probed.source.sourceId,
                    repoName = match.probed.source.repoName,
                    primaryUrl = match.activeBase,
                    mirrorUsed = false,
                    manifestFound = true,
                    discoveryMode = "union_shard",
                    expectedMetaCount = 1,
                    loadedMetaCount = 1,
                    expectedSampleCount = 0,
                    loadedSampleCount = 0,
                    expectedDataChunks = match.shardPaths.size,
                    loadedDataChunks = loadedCounter.get(),
                    failedCount = failed,
                    notFoundCount = 0,
                    retriedCount = 0,
                    recordsParsed = parsed,
                    durationMs = System.currentTimeMillis() - overallStart,
                    status = if (parsed > 0 && failed == 0) VerificationStatus.VERIFIED else if (parsed > 0) VerificationStatus.PARTIAL else VerificationStatus.FAILED,
                ),
            )
        }
        val summary = DistrictManifestSummary(
            district = districtBn,
            totalSourcesChecked = totalChecked,
            sourcesFound = shardMatches.size,
            sourcesSucceeded = if (parsed > 0) shardMatches.size else 0,
            expectedFiles = totalShardFiles,
            loadedFiles = loadedCounter.get(),
            failedFiles = failed,
            notFoundFiles = 0,
            totalRawRecords = parsed,
            uniqueRecords = districtCount,
            totalUpazilas = mergedUpMap.size,
            totalUnions = mergedUpMap.values.sumOf { it.size },
            durationMs = System.currentTimeMillis() - overallStart,
            lastSyncedAt = System.currentTimeMillis(),
            status = if (parsed > 0 && failed == 0) VerificationStatus.VERIFIED else if (parsed > 0) VerificationStatus.PARTIAL else VerificationStatus.FAILED,
            sourceReports = sourceReports,
        )
        onProgress(LoaderProgress(active = false))

        UnionSyncReport(
            unionRecordCount = maxOf(unionCount, parsed),
            districtRecordCount = districtCount,
            upazilaUnions = mergedUpMap,
            manifestSummary = summary,
            errors = allErrors,
            usedUnionShard = true,
        )
    }

    private sealed class ChunkOutcome(val index: Int) {
        class Loaded(
            index: Int,
            val usedMirror: Boolean,
            val retries: Int,
            val parsedCount: Int,
            val decodeError: LoadErrorEntry?,
        ) : ChunkOutcome(index)

        class Failed(index: Int, val failure: FetchResult.Failure) : ChunkOutcome(index)
    }

    private fun deriveRetryMirrors(url: String): List<String> = buildList {
        val owner = BangladeshData.REPO_OWNER
        val rawPrefix = "https://raw.githubusercontent.com/$owner/"
        val pagesPrefix = "https://$owner.github.io/"
        val cdnPrefix = "https://cdn.jsdelivr.net/gh/$owner/"
        when {
            url.startsWith(rawPrefix) -> {
                val rest = url.removePrefix(rawPrefix) // repo/main/path...
                val parts = rest.split("/", limit = 3)
                if (parts.size == 3) {
                    add("$cdnPrefix${parts[0]}@${parts[1]}/${parts[2]}")
                    add("$pagesPrefix${parts[0]}/${parts[2]}")
                }
            }
            url.startsWith(pagesPrefix) -> {
                val rest = url.removePrefix(pagesPrefix) // repo/path...
                val parts = rest.split("/", limit = 2)
                if (parts.size == 2) {
                    add("$cdnPrefix${parts[0]}@main/${parts[1]}")
                    add("$rawPrefix${parts[0]}/main/${parts[1]}")
                }
            }
            url.startsWith(cdnPrefix) -> {
                val rest = url.removePrefix(cdnPrefix) // repo@branch/path...
                val slashIdx = rest.indexOf('/')
                if (slashIdx > 0) {
                    val repoBranch = rest.substring(0, slashIdx)
                    val path = rest.substring(slashIdx + 1)
                    val repo = repoBranch.substringBefore('@')
                    val branch = repoBranch.substringAfter('@', "main")
                    add("$pagesPrefix$repo/$path")
                    add("$rawPrefix$repo/$branch/$path")
                }
            }
        }
    }

    suspend fun retryFailedUrlsStreaming(
        districtBn: String,
        divisionBn: String,
        failedEntries: List<LoadErrorEntry>,
        onChunkRecords: suspend (List<VoterRecord>) -> Unit,
    ): Pair<Int, List<LoadErrorEntry>> = coroutineScope {
        val batchSize = config.maxConcurrency.coerceIn(2, 8)
        val recoveredCount = AtomicInteger(0)
        val stillFailed = mutableListOf<LoadErrorEntry>()
        val mutex = Mutex()
        val dbMutex = Mutex()

        val retryable = failedEntries.filter { it.url.startsWith("http") && it.errorType != "MISSING" }
        for (batch in retryable.chunked(batchSize)) {
            batch.map { entry ->
                async {
                    val mirrors = deriveRetryMirrors(entry.url)
                    val res = fetchWithDiagnostics(
                        primaryUrl = entry.url,
                        mirrorUrl = mirrors.firstOrNull(),
                        extraMirrorUrls = mirrors.drop(1),
                        maxRetries = 2,
                        allowMirrorFallback = true,
                    )
                    when (res) {
                        is FetchResult.Success -> {
                            try {
                                val decoded = VoterDecoder.decodePayload(res.data, entry.sourceId, res.url, districtBn, divisionBn)
                                if (decoded.records.isNotEmpty()) {
                                    dbMutex.withLock { onChunkRecords(decoded.records) }
                                    recoveredCount.addAndGet(decoded.records.size)
                                }
                            } catch (e: Throwable) {
                                mutex.withLock {
                                    stillFailed.add(
                                        entry.copy(
                                            errorType = if (e is OutOfMemoryError) "OUT_OF_MEMORY" else "DECODE_ERROR",
                                            message = e.message ?: "Decode failed",
                                            timestamp = System.currentTimeMillis(),
                                        ),
                                    )
                                }
                            }
                        }
                        is FetchResult.Failure -> {
                            mutex.withLock {
                                stillFailed.add(
                                    entry.copy(
                                        httpCode = res.httpCode,
                                        errorType = res.errorType,
                                        message = res.message,
                                        attempts = entry.attempts + res.attempts,
                                        timestamp = System.currentTimeMillis(),
                                    ),
                                )
                            }
                        }
                    }
                }
            }.awaitAll()
        }
        recoveredCount.get() to stillFailed
    }
}
