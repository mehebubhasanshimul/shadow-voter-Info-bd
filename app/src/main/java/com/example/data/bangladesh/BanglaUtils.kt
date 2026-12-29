package com.example.data.bangladesh

import com.example.data.model.ClockState
import com.example.data.model.VoterRecord
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale

object BanglaUtils {

    private val BN_DIGITS = arrayOf("০", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯")
    private val BN_TO_EN_MAP = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9',
    )
    private val PUNCT_REGEX = Regex("[।,.()\\[\\]\\-_/\\\\:;'\"`]")
    private val MULTI_SPACE = Regex("\\s+")
    private val PLACE_SUFFIX = Regex("(উপজেলা|থানা|জেলা|ইউনিয়ন|ইউনিয়ন|পৌরসভা|সিটি কর্পোরেশন)")
    private val UNION_PREFIX = Regex("^(ইউনিয়ন|ইউনিয়ন|পৌরসভা)\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE)
    private val PO_REGEX = Regex("(ডাকঘর|পোস্ট|P\\.?O)", RegexOption.IGNORE_CASE)
    private val PO_PREFIX = Regex("^(ডাকঘর|পোস্ট অফিস|পোস্ট|P\\.?O\\.?)\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE)
    private val POSTCODE_REGEX = Regex("\\b(\\d{4})\\b")
    private val COUNTRY_REGEX = Regex("^(বাংলাদেশ|bangladesh)$", RegexOption.IGNORE_CASE)
    private val FOUR_DIGITS_REGEX = Regex("^[0-9০-৯]{4}$")

    fun toBnNum(value: Any?): String {
        val s = value?.toString() ?: ""
        val sb = StringBuilder(s.length)
        for (ch in s) {
            if (ch in '0'..'9') sb.append(BN_DIGITS[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    fun toEnNum(value: String?): String {
        if (value.isNullOrEmpty()) return ""
        val sb = StringBuilder(value.length)
        for (ch in value) {
            sb.append(BN_TO_EN_MAP[ch] ?: ch)
        }
        return sb.toString()
    }

    fun normBn(s: String?): String {
        if (s.isNullOrBlank()) return ""
        var out = Normalizer.normalize(s, Normalizer.Form.NFC)
        out = out
            .replace("\u09AF\u09BC", "\u09DF")
            .replace("\u09A1\u09BC", "\u09DC")
            .replace("\u09A2\u09BC", "\u09DD")
            .replace("\u200C", "")
            .replace("\u200D", "")
        out = PUNCT_REGEX.replace(out, " ")
        return MULTI_SPACE.replace(out, " ").trim().lowercase(Locale.ROOT)
    }

    fun normPlace(s: String?): String {
        if (s.isNullOrBlank()) return ""
        return MULTI_SPACE.replace(PLACE_SUFFIX.replace(normBn(s), ""), " ").trim()
    }

    private val HONORIFIC_PREFIX = Regex("^(মোঃ|মো:|মো\\.|মোহাম্মদ|মুহাম্মদ|মুহম্মদ|মোছাঃ|মোছা:|মোসাঃ|মোসা:|শেখ|সৈয়দ|সৈয়দ|মীর|কাজী|md\\.?|mohammad|muhammad|mohd\\.?|mst\\.?|mrs\\.?|mr\\.?)\\s+", RegexOption.IGNORE_CASE)

    /**
     * Collapses common Bengali spelling & vowel variations so misspelled names still match
     * (e.g., "সিমুল/সীমুল" == "শিমুল", "হোসাইন/হুসেন" == "হোসেন", "মনীর" == "মনির").
     */
    fun phoneticBn(s: String?): String {
        if (s.isNullOrBlank()) return ""
        var out = normBn(s)
        // Strip leading honorific prefixes repeatedly if stacked (e.g. "Md. Mohammad ...")
        repeat(2) { out = HONORIFIC_PREFIX.replace(out, "").trim() }
        val sb = StringBuilder(out.length)
        for (ch in out) {
            when (ch) {
                'ী', 'ৃ' -> sb.append('ি')
                'ূ' -> sb.append('ু')
                'ৈ' -> sb.append('ে')
                'ৌ' -> sb.append('ো')
                'শ', 'ষ' -> sb.append('স')
                'ণ' -> sb.append('ন')
                '\u09DC', '\u09DD' -> sb.append('র')
                '\u09DF' -> sb.append('য')
                'ৎ' -> sb.append('ত')
                'ঙ' -> sb.append('ং')
                'ঁ', 'ঃ' -> { /* drop nasalization/visarga for fuzzy match */ }
                else -> sb.append(ch)
            }
        }
        return MULTI_SPACE.replace(sb.toString(), " ").trim()
    }

    fun looksName(s: String?): Boolean {
        val len = s?.trim()?.length ?: 0
        return len in 2..60
    }

    data class SplitAddress(
        val village: String,
        val union: String,
        val upazila: String,
        val district: String,
    )

    fun splitAddress(addr: String): SplitAddress {
        val rawParts = addr.split(',', '।').map { it.trim() }.filter { it.isNotEmpty() }
        val filtered = rawParts.filterIndexed { idx, seg ->
            if (idx >= rawParts.size - 2) {
                if (COUNTRY_REGEX.matches(seg)) return@filterIndexed false
                if (FOUR_DIGITS_REGEX.matches(seg)) return@filterIndexed false
            }
            true
        }
        return when {
            filtered.size >= 4 -> SplitAddress(
                village = filtered.subList(0, filtered.size - 3).joinToString(", "),
                union = UNION_PREFIX.replace(filtered[filtered.size - 3], "").trim(),
                upazila = filtered[filtered.size - 2],
                district = filtered[filtered.size - 1],
            )
            filtered.size == 3 -> SplitAddress("", filtered[0], filtered[1], filtered[2])
            filtered.size == 2 -> SplitAddress("", "", filtered[0], filtered[1])
            else -> SplitAddress("", "", "", "")
        }
    }

    fun extractPostInfo(r: VoterRecord): Pair<String, String> {
        val addr = r.address
        val match = POSTCODE_REGEX.find(toEnNum(addr))
        val postcode = when {
            match != null -> toBnNum(match.groupValues[1])
            r.areaCode.isNotBlank() -> toBnNum(r.areaCode)
            else -> "-"
        }
        val parts = addr.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val poPart = parts.firstOrNull { PO_REGEX.containsMatchIn(it) }
        val postOffice = when {
            poPart != null -> PO_PREFIX.replace(poPart, "").trim().ifEmpty { r.union.ifEmpty { "-" } }
            r.union.isNotBlank() -> r.union
            else -> "-"
        }
        return postcode to postOffice
    }

    fun buildVoterKey(voterNo: String, name: String, father: String, dob: String, address: String): String {
        val vn = toEnNum(voterNo).trim()
        val n = normBn(name)
        val f = normBn(father)
        val d = toEnNum(dob).trim()
        return if (vn.length >= 6) "$vn|$n|$f" else "$n|$f|$d|${normBn(address).take(32)}"
    }

    fun getClockState(millis: Long = System.currentTimeMillis()): ClockState {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        val s = cal.get(Calendar.SECOND).toString().padStart(2, '0')
        val ampm = if (h >= 12) "PM" else "AM"
        val phase = when (h) {
            in 4..5 -> "🌅 ভোর"
            in 6..11 -> "☀️ সকাল"
            in 12..14 -> "🌤️ দুপুর"
            in 15..17 -> "🌇 বিকাল"
            in 18..19 -> "🌆 সন্ধ্যা"
            else -> "🌙 রাত"
        }
        val h12 = (if (h % 12 == 0) 12 else h % 12).toString().padStart(2, '0')
        val daysBn = arrayOf("রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার")
        val monthsEn = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val dayIdx = (cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
        val enDate = "${cal.get(Calendar.DAY_OF_MONTH)} ${monthsEn[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.YEAR)}"

        return ClockState(
            timeDisplay = "${toBnNum(h12)} : ${toBnNum(m)}",
            secondsDisplay = toBnNum(s),
            amPm = ampm,
            phase = phase,
            dayBn = daysBn[dayIdx],
            enDate = enDate,
            bnDate = getBanglaDate(cal),
            hijriDate = getHijriDate(cal),
        )
    }

    private fun isLeapYear(y: Int): Boolean = (y % 4 == 0 && y % 100 != 0) || (y % 400 == 0)

    private fun getBanglaDate(cal: Calendar): String {
        val gYear = cal.get(Calendar.YEAR)
        val today = Calendar.getInstance().apply {
            set(gYear, cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startThis = Calendar.getInstance().apply {
            set(gYear, Calendar.APRIL, 14, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val bnYear: Int
        var diffDays: Int
        if (!today.before(startThis)) {
            bnYear = gYear - 593
            diffDays = ((today.timeInMillis - startThis.timeInMillis) / 86_400_000L).toInt()
        } else {
            bnYear = gYear - 594
            val startPrev = Calendar.getInstance().apply {
                set(gYear - 1, Calendar.APRIL, 14, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            diffDays = ((today.timeInMillis - startPrev.timeInMillis) / 86_400_000L).toInt()
        }
        val falgunDays = if (isLeapYear(if (!today.before(startThis)) gYear + 1 else gYear)) 30 else 29
        val months = arrayOf(
            "বৈশাখ" to 31, "জ্যৈষ্ঠ" to 31, "আষাঢ়" to 31, "শ্রাবণ" to 31,
            "ভাদ্র" to 31, "আশ্বিন" to 31, "কার্তিক" to 30, "অগ্রহায়ণ" to 30,
            "পৌষ" to 30, "মাঘ" to 30, "ফাল্গুন" to falgunDays, "চৈত্র" to 30,
        )
        var mIdx = 0
        while (mIdx < months.lastIndex && diffDays >= months[mIdx].second) {
            diffDays -= months[mIdx].second
            mIdx++
        }
        return "${toBnNum(diffDays + 1)} ${months[mIdx].first} ${toBnNum(bnYear)}"
    }

    private fun getHijriDate(cal: Calendar): String {
        val hMonths = arrayOf(
            "মহররম", "সফর", "রবিউল আউয়াল", "রবিউস সানি",
            "জমাদিউল আউয়াল", "জমাদিউস সানি", "রজব", "শাবান",
            "রমজান", "শাওয়াল", "জিলকদ", "জিলহজ",
        )
        // Accurate tabular Islamic (Kuwaiti) conversion supporting API 24+
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = cal.get(Calendar.MONTH) + 1
        val year = cal.get(Calendar.YEAR)

        val jd = if (year > 1582 || (year == 1582 && month > 10) || (year == 1582 && month == 10 && day > 14)) {
            ((1461 * (year + 4800 + (month - 14) / 12)) / 4) +
                ((367 * (month - 2 - 12 * ((month - 14) / 12))) / 12) -
                ((3 * ((year + 4900 + (month - 14) / 12) / 100)) / 4) +
                day - 32075
        } else {
            367 * year - (7 * (year + 5001 + (month - 9) / 7)) / 4 + (275 * month) / 9 + day + 1729777
        }

        val l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        var l2 = l - 10631 * n + 354
        val j = ((10985 - l2) / 5316) * ((50 * l2) / 17719) + (l2 / 5670) * ((43 * l2) / 15238)
        l2 = l2 - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val hMonth = (24 * l2) / 709
        val hDay = l2 - (709 * hMonth) / 24
        val hYear = 30 * n + j - 30
        val monthName = hMonths[(hMonth - 1).coerceIn(0, 11)]
        return "${toBnNum(hDay)} $monthName ${toBnNum(hYear)} হিজরি"
    }
}
