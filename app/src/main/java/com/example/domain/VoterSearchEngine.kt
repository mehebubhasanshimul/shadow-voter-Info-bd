package com.example.domain

import com.example.data.bangladesh.BangladeshData
import com.example.data.bangladesh.BanglaUtils
import com.example.data.model.SearchFilter
import com.example.data.model.SearchResultItem
import com.example.data.model.VoterRecord

object VoterSearchEngine {

    private fun fastLevenshtein(a: String, b: String, buf: IntArray): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        if (kotlin.math.abs(m - n) > 2 || m > 60 || n > 60) return 99
        for (j in 0..n) buf[j] = j
        for (i in 1..m) {
            var prev = buf[0]
            buf[0] = i
            val ca = a[i - 1]
            for (j in 1..n) {
                val temp = buf[j]
                buf[j] = if (ca == b[j - 1]) {
                    prev
                } else {
                    1 + minOf(prev, buf[j], buf[j - 1])
                }
                prev = temp
            }
        }
        return buf[n]
    }

    private fun fastFieldMatch(
        nq: String,
        pq: String,
        qTokens: List<String>,
        pqTokens: List<String>,
        nv: String,
        allowFuzzy: Boolean,
        buf: IntArray,
        pCache: HashMap<String, String>,
    ): Boolean {
        if (nq.isEmpty()) return true
        if (nv.isEmpty()) return false
        if (nv.contains(nq)) return true
        val pv = pCache.getOrPut(nv) { BanglaUtils.phoneticBn(nv) }
        if (pq.isNotEmpty() && pv.contains(pq)) return true

        val pvTokens = if (allowFuzzy || qTokens.size > 1) pv.split(" ").filter { it.isNotEmpty() } else emptyList()
        if (pqTokens.size > 1) {
            var allFound = true
            for (tok in pqTokens) {
                if (!pv.contains(tok)) {
                    if (!allowFuzzy) {
                        allFound = false
                        break
                    }
                    val maxDist = if (tok.length <= 3) 1 else 2
                    val tokenHit = pvTokens.any { vt ->
                        vt.contains(tok) || tok.contains(vt) || fastLevenshtein(tok, vt, buf) <= maxDist
                    }
                    if (!tokenHit) {
                        allFound = false
                        break
                    }
                }
            }
            if (allFound) return true
        }
        if (!allowFuzzy) return false
        val fullDist = if (pq.length <= 4) 1 else 2
        if (fastLevenshtein(pq, pv, buf) <= fullDist) return true
        return pqTokens.all { qt ->
            val maxDist = if (qt.length <= 3) 1 else 2
            pvTokens.any { vt -> vt.contains(qt) || fastLevenshtein(qt, vt, buf) <= maxDist }
        }
    }

    fun search(
        rows: List<VoterRecord>,
        filter: SearchFilter,
    ): Pair<List<SearchResultItem>, Long> {
        val tStart = System.nanoTime()
        if (rows.isEmpty()) return emptyList<SearchResultItem>() to 0L

        val up = BanglaUtils.normPlace(filter.upazila)
        val un = BanglaUtils.normPlace(filter.union)
        val seatAllowed: List<String>? = if (filter.seat.isNotBlank() && up.isEmpty() && filter.district.isNotBlank()) {
            BangladeshData.BD_SEATS[filter.district]?.get(filter.seat)?.map { BanglaUtils.normPlace(it) }
        } else null

        val wardQ = BanglaUtils.toEnNum(filter.ward.trim()).replace(Regex("^0+"), "")
        val areaQ = BanglaUtils.normBn(filter.area)
        val dobQ = BanglaUtils.toEnNum(filter.dob.trim())
        val genderQ = filter.gender.trim()
        val voterQ = BanglaUtils.toEnNum(filter.voterNo.trim())

        val nQ = BanglaUtils.normBn(filter.name)
        val fQ = BanglaUtils.normBn(filter.father)
        val mQ = BanglaUtils.normBn(filter.mother)
        val npQ = BanglaUtils.phoneticBn(filter.name)
        val fpQ = BanglaUtils.phoneticBn(filter.father)
        val mpQ = BanglaUtils.phoneticBn(filter.mother)
        val nTok = if (nQ.isNotEmpty()) nQ.split(" ").filter { it.isNotEmpty() } else emptyList()
        val fTok = if (fQ.isNotEmpty()) fQ.split(" ").filter { it.isNotEmpty() } else emptyList()
        val mTok = if (mQ.isNotEmpty()) mQ.split(" ").filter { it.isNotEmpty() } else emptyList()
        val npTok = if (npQ.isNotEmpty()) npQ.split(" ").filter { it.isNotEmpty() } else emptyList()
        val fpTok = if (fpQ.isNotEmpty()) fpQ.split(" ").filter { it.isNotEmpty() } else emptyList()
        val mpTok = if (mpQ.isNotEmpty()) mpQ.split(" ").filter { it.isNotEmpty() } else emptyList()
        val hasN = nQ.isNotEmpty()
        val hasF = fQ.isNotEmpty()
        val hasM = mQ.isNotEmpty()
        val activeCount = (if (hasN) 1 else 0) + (if (hasF) 1 else 0) + (if (hasM) 1 else 0)
        val levBuf = IntArray(128)
        val pCache = HashMap<String, String>(minOf(rows.size * 2, 4096))

        fun scan(allowFuzzy: Boolean): MutableList<SearchResultItem> {
            val out = mutableListOf<SearchResultItem>()
            for (r in rows) {
                if (genderQ.isNotEmpty() && r.gender != genderQ) continue
                if (wardQ.isNotEmpty() && !r.nWard.contains(wardQ)) continue
                if (voterQ.isNotEmpty() && !r.nVoter.contains(voterQ)) continue
                if (dobQ.isNotEmpty() && !r.nDob.contains(dobQ)) continue
                if (up.isNotEmpty() && r.nUp.isNotEmpty() && r.nUp != up && !r.nUp.contains(up)) continue
                if (un.isNotEmpty() && r.nUn.isNotEmpty() && r.nUn != un && !r.nUn.contains(un)) continue
                if (seatAllowed != null && r.nUp.isNotEmpty() && seatAllowed.none { su -> r.nUp == su || r.nUp.contains(su) }) continue
                if (areaQ.isNotEmpty() && !r.nAddr.contains(areaQ)) continue

                val mName = if (hasN) fastFieldMatch(nQ, npQ, nTok, npTok, r.nName, allowFuzzy, levBuf, pCache) else true
                val mFather = if (hasF) fastFieldMatch(fQ, fpQ, fTok, fpTok, r.nFather, allowFuzzy, levBuf, pCache) else true
                val mMother = if (hasM) fastFieldMatch(mQ, mpQ, mTok, mpTok, r.nMother, allowFuzzy, levBuf, pCache) else true

                if (activeCount == 1) {
                    if (!mName || !mFather || !mMother) continue
                } else if (activeCount >= 2) {
                    val hitCount = (if (hasN && mName) 1 else 0) +
                        (if (hasF && mFather) 1 else 0) +
                        (if (hasM && mMother) 1 else 0)
                    if (hitCount < 1) continue
                    if (hasN && !mName && !allowFuzzy) continue
                }

                val score = (if (hasN && mName) 10 else 0) +
                    (if (hasF && mFather) 5 else 0) +
                    (if (hasM && mMother) 5 else 0)
                val allMatched = mName && mFather && mMother
                out.add(SearchResultItem(r, hasN, hasF, hasM, mName, mFather, mMother, allMatched, score))
                if (allowFuzzy && out.size >= 250) break
            }
            return out
        }

        var matched = scan(allowFuzzy = false)
        if (matched.size < 20 && activeCount > 0) {
            matched = scan(allowFuzzy = true)
        }
        matched.sortWith(compareByDescending<SearchResultItem> { it.allMatched }.thenByDescending { it.score })
        val elapsedMs = maxOf(1L, (System.nanoTime() - tStart) / 1_000_000L)
        return matched to elapsedMs
    }

    fun findFamilyMembers(target: VoterRecord, allRows: List<VoterRecord>): List<VoterRecord> {
        val rAddr = BanglaUtils.normBn(target.address)
        val rFat = BanglaUtils.normBn(target.father)
        val rMot = BanglaUtils.normBn(target.mother)
        val rNam = BanglaUtils.normBn(target.name)

        return allRows.asSequence()
            .filter { x -> x.uniqueKey != target.uniqueKey && (target.voterNo.isBlank() || x.voterNo != target.voterNo) }
            .filter { x ->
                val xAddr = BanglaUtils.normBn(x.address)
                val xFat = BanglaUtils.normBn(x.father)
                val xMot = BanglaUtils.normBn(x.mother)
                val xNam = BanglaUtils.normBn(x.name)
                val sameAddr = rAddr.isNotEmpty() && xAddr.isNotEmpty() && xAddr == rAddr
                val sameParents = rFat.isNotEmpty() && xFat == rFat && rMot.isNotEmpty() && xMot == rMot
                val isParentOrChild = (rFat.isNotEmpty() && xNam == rFat) ||
                    (rMot.isNotEmpty() && xNam == rMot) ||
                    (xFat.isNotEmpty() && xFat == rNam) ||
                    (xMot.isNotEmpty() && xMot == rNam)
                sameAddr || sameParents || isParentOrChild
            }
            .take(30)
            .toList()
    }
}
