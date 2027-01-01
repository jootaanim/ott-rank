package com.jootaanim.ottrank

import org.json.JSONObject

/** 국가 — 이름은 한국어/영어 두 가지(기타 언어는 영어 폴백). */
data class Country(val code: String, val nameEn: String, val nameKo: String) {
    fun displayName(isKo: Boolean): String = if (isKo) nameKo else nameEn

    /** ISO 3166 alpha-2 → 국기 이모지. */
    fun flag(): String {
        if (code.length != 2) return ""
        val sb = StringBuilder()
        for (ch in code.uppercase()) {
            sb.append(Character.toChars(0x1F1E6 + (ch - 'A')))
        }
        return sb.toString()
    }
}

data class Platform(val id: String, val name: String, val colorHex: String)

data class Genre(val id: String, val nameEn: String, val nameKo: String) {
    fun displayName(isKo: Boolean): String = if (isKo) nameKo else nameEn
}

/** 목록 항목. type = "M"(영화) | "S"(시리즈). delta = null 은 비교 대상 없음(NEW 또는 신규 집계). */
data class TitleItem(
    val id: String,
    val title: String,
    val year: Int,
    val type: String,
    val genres: List<String>,
    val poster: String,
    val desc: String,
    val rank: Int,
    val platforms: List<String>,
    val delta: Int?,
    val isNew: Boolean,
    val score: Int = 0,
    val samples: Int = 0,
    val weeks: Int = 0,
    val views: Long = 0L,
    val hours: Long = 0L,
    val source: String = SRC_JW,
) {
    val isMovie: Boolean get() = type == "M"
    val isNetflixOfficial: Boolean get() = source == SRC_NF

    companion object {
        const val SRC_JW = "jw"
        const val SRC_NF = "nf"
    }
}

data class PeriodMeta(val days: Int, val samples: Int, val partial: Boolean)

data class NetflixData(
    val latestWeek: String,
    /** country -> "week"|"month"|"year" -> 목록 */
    val countries: Map<String, Map<String, List<TitleItem>>>,
)

data class RankingData(
    val updatedAt: String,
    val updatedAtKst: String,
    val intervalMinutes: Int,
    val collectDay: Int,
    val countries: List<Country>,
    val platforms: List<Platform>,
    val genres: List<Genre>,
    val periodMeta: Map<String, PeriodMeta>,
    /** country -> platformKey("all"|ott id) -> 목록 */
    val current: Map<String, Map<String, List<TitleItem>>>,
    /** period("1d".."365d") -> country -> platformKey -> 목록 */
    val periods: Map<String, Map<String, Map<String, List<TitleItem>>>>,
    val netflix: NetflixData?,
) {
    val countryCodes: List<String> get() = countries.map { it.code }
}

/** rankings.json 파서(org.json). */
object RankingParser {

    fun parse(json: String): RankingData {
        val root = JSONObject(json)
        val countries = ArrayList<Country>()
        root.optJSONArray("countries")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                countries.add(Country(o.optString("code"), o.optString("nameEn"), o.optString("nameKo")))
            }
        }
        val platforms = ArrayList<Platform>()
        root.optJSONArray("platforms")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                platforms.add(Platform(o.optString("id"), o.optString("name"), o.optString("color", "#1F6FEB")))
            }
        }
        val genres = ArrayList<Genre>()
        root.optJSONArray("genres")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                genres.add(Genre(o.optString("id"), o.optString("nameEn"), o.optString("nameKo")))
            }
        }
        val periodMeta = LinkedHashMap<String, PeriodMeta>()
        root.optJSONObject("periodMeta")?.let { o ->
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val m = o.optJSONObject(k) ?: continue
                periodMeta[k] = PeriodMeta(m.optInt("days"), m.optInt("samples"), m.optBoolean("partial"))
            }
        }
        val current = LinkedHashMap<String, Map<String, List<TitleItem>>>()
        root.optJSONObject("current")?.let { cur ->
            val codes = cur.keys()
            while (codes.hasNext()) {
                val code = codes.next()
                val cobj = cur.optJSONObject(code) ?: continue
                val lists = LinkedHashMap<String, List<TitleItem>>()
                val lobj = cobj.optJSONObject("lists") ?: JSONObject()
                val lkeys = lobj.keys()
                while (lkeys.hasNext()) {
                    val key = lkeys.next()
                    lists[key] = parseItems(lobj.optJSONArray(key))
                }
                current[code] = lists
            }
        }
        val periods = LinkedHashMap<String, Map<String, Map<String, List<TitleItem>>>>()
        root.optJSONObject("periods")?.let { p ->
            val pkeys = p.keys()
            while (pkeys.hasNext()) {
                val pid = pkeys.next()
                val pobj = p.optJSONObject(pid) ?: continue
                val byCountry = LinkedHashMap<String, Map<String, List<TitleItem>>>()
                val ckeys = pobj.keys()
                while (ckeys.hasNext()) {
                    val code = ckeys.next()
                    val cobj = pobj.optJSONObject(code) ?: continue
                    val lists = LinkedHashMap<String, List<TitleItem>>()
                    val lkeys = cobj.keys()
                    while (lkeys.hasNext()) {
                        val key = lkeys.next()
                        lists[key] = parseItems(cobj.optJSONArray(key))
                    }
                    byCountry[code] = lists
                }
                periods[pid] = byCountry
            }
        }
        var netflix: NetflixData? = null
        root.optJSONObject("netflix")?.let { nf ->
            val week = nf.optString("latestWeek", "")
            val byCountry = LinkedHashMap<String, Map<String, List<TitleItem>>>()
            nf.optJSONObject("countries")?.let { cobj ->
                val codes = cobj.keys()
                while (codes.hasNext()) {
                    val code = codes.next()
                    val item = cobj.optJSONObject(code) ?: continue
                    val per = LinkedHashMap<String, List<TitleItem>>()
                    for (key in listOf("week", "month", "year")) {
                        val arr = item.optJSONArray(key) ?: continue
                        val list = ArrayList<TitleItem>()
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            val title = o.optString("title")
                            val season = o.optString("season", "")
                            val type = if (o.optString("type") == "TV") "S" else "M"
                            list.add(
                                TitleItem(
                                    id = "nf:$title:$season",
                                    title = title,
                                    year = 0,
                                    type = type,
                                    genres = emptyList(),
                                    // Netflix 공식 Top 10 항목에도 JustWatch 에서 매칭한 포스터 URL이 들어온다.
                                    poster = o.optString("poster", ""),
                                    desc = "",
                                    rank = o.optInt("rank", i + 1),
                                    platforms = listOf("nfx"),
                                    delta = null,
                                    isNew = false,
                                    score = o.optInt("score", 0),
                                    weeks = o.optInt("weeks", 0),
                                    views = o.optLong("views", 0L),
                                    hours = o.optLong("hours", 0L),
                                    source = TitleItem.SRC_NF,
                                )
                            )
                        }
                        per[key] = list
                    }
                    byCountry[code] = per
                }
            }
            netflix = NetflixData(latestWeek = week, countries = byCountry)
        }
        return RankingData(
            updatedAt = root.optString("updatedAt", ""),
            updatedAtKst = root.optString("updatedAtKst", ""),
            intervalMinutes = root.optInt("intervalMinutes", 30),
            collectDay = root.optInt("collectDay", 1),
            countries = countries,
            platforms = platforms,
            genres = genres,
            periodMeta = periodMeta,
            current = current,
            periods = periods,
            netflix = netflix,
        )
    }

    private fun parseItems(arr: org.json.JSONArray?): List<TitleItem> {
        val out = ArrayList<TitleItem>()
        if (arr == null) return out
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val title = o.optString("title")
            if (title.isBlank()) continue
            out.add(
                TitleItem(
                    id = id,
                    title = title,
                    year = o.optInt("year", 0),
                    type = o.optString("type", "S"),
                    genres = optStringList(o, "genres"),
                    poster = o.optString("poster", ""),
                    desc = o.optString("desc", ""),
                    rank = o.optInt("rank", i + 1),
                    platforms = optStringList(o, "platforms"),
                    delta = if (o.has("delta") && !o.isNull("delta")) o.optInt("delta") else null,
                    isNew = o.optBoolean("isNew", false),
                    score = o.optInt("score", 0),
                    samples = o.optInt("samples", 0),
                    weeks = o.optInt("weeks", 0),
                    views = o.optLong("views", 0L),
                    hours = o.optLong("hours", 0L),
                    source = o.optString("source", TitleItem.SRC_JW),
                )
            )
        }
        return out
    }

    private fun optStringList(o: JSONObject, key: String): List<String> {
        val arr = o.optJSONArray(key) ?: return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) out.add(arr.optString(i))
        return out
    }
}

/** 한 목록의 출처·누적 상태. */
data class RankResult(
    val items: List<TitleItem>,
    /** "jw" = JustWatch 인기 순위, "netflix" = Netflix 공식 Top 10 */
    val sourceKind: String,
    val partial: Boolean,
    val samples: Int,
    val days: Int,
)

/**
 * 기간·국가·OTT·장르 선택을 실제 목록으로 바꾸는 순수 로직.
 *  - 현재: JustWatch 실시간 인기 순위(국가×OTT)
 *  - 1일·1주·1달·1년: 일별 스냅샷 누적 트렌드 지수(수집 초기에는 "누적 중" 표시)
 *  - OTT=Netflix 이고 장르=전체 이면 1주·1달·1년은 Netflix 공식 Tudum Top 10(주간/4주/52주) 사용
 */
object RankEngine {
    const val P_NOW = "now"
    const val P_1D = "1d"
    const val P_7D = "7d"
    const val P_30D = "30d"
    const val P_365D = "365d"
    val PERIODS = listOf(P_NOW, P_1D, P_7D, P_30D, P_365D)

    const val GENRE_ALL = "all"
    const val GENRE_MOVIE = "movie"
    const val GENRE_SERIES = "series"
    const val PLATFORM_ALL = "all"
    const val PLATFORM_NETFLIX = "nfx"

    fun periodLabelRes(period: String): Int = when (period) {
        P_1D -> R.string.period_1d
        P_7D -> R.string.period_7d
        P_30D -> R.string.period_30d
        P_365D -> R.string.period_365d
        else -> R.string.period_now
    }

    fun genreLabelRes(genreId: String): Int = when (genreId) {
        GENRE_ALL -> R.string.filter_all
        GENRE_MOVIE -> R.string.genre_movie
        GENRE_SERIES -> R.string.genre_series
        "drm" -> R.string.genre_drm
        "act" -> R.string.genre_act
        "cmy" -> R.string.genre_cmy
        "trl" -> R.string.genre_trl
        "rma" -> R.string.genre_rma
        "scf" -> R.string.genre_scf
        "ani" -> R.string.genre_ani
        "doc" -> R.string.genre_doc
        "crm" -> R.string.genre_crm
        "fnt" -> R.string.genre_fnt
        "rly" -> R.string.genre_rly
        "hst" -> R.string.genre_hst
        else -> R.string.filter_all
    }

    /** 장르 선택 목록: 전체 · 영화 · 시리즈 · (데이터에 있는) 장르들. */
    fun genreOptions(data: RankingData): List<String> {
        val out = ArrayList<String>()
        out.add(GENRE_ALL)
        out.add(GENRE_MOVIE)
        out.add(GENRE_SERIES)
        for (g in data.genres) out.add(g.id)
        return out
    }

    fun availablePlatforms(data: RankingData, country: String): List<Platform> {
        val keys = data.current[country]?.keys ?: emptySet()
        val out = ArrayList<Platform>()
        val all = data.platforms.firstOrNull { it.id == PLATFORM_ALL }
        if (all != null) out.add(all)
        for (p in data.platforms) {
            if (p.id != PLATFORM_ALL && keys.contains(p.id)) out.add(p)
        }
        return out
    }

    fun platformName(data: RankingData, id: String, allLabel: String): String {
        if (id == PLATFORM_ALL) return allLabel
        return data.platforms.firstOrNull { it.id == id }?.name ?: id
    }

    fun platformColor(data: RankingData, id: String): String =
        data.platforms.firstOrNull { it.id == id }?.colorHex ?: "#1F6FEB"

    fun filterByGenre(items: List<TitleItem>, genre: String): List<TitleItem> = when (genre) {
        GENRE_ALL -> items
        GENRE_MOVIE -> items.filter { it.isMovie }
        GENRE_SERIES -> items.filter { !it.isMovie }
        else -> items.filter { it.genres.contains(genre) }
    }

    private fun netflixKey(period: String): String? = when (period) {
        P_7D -> "week"
        P_30D -> "month"
        P_365D -> "year"
        else -> null
    }

    fun listFor(data: RankingData, country: String, platform: String, genre: String, period: String): RankResult {
        if (period == P_NOW) {
            val base = data.current[country]?.get(platform) ?: emptyList()
            return RankResult(filterByGenre(base, genre), TitleItem.SRC_JW, partial = false, samples = 0, days = 0)
        }
        // Netflix 공식 Top 10: OTT=Netflix · 장르=전체 · 1주/1달/1년
        if (platform == PLATFORM_NETFLIX && genre == GENRE_ALL) {
            val nk = netflixKey(period)
            val official = if (nk != null) data.netflix?.countries?.get(country)?.get(nk) else null
            if (!official.isNullOrEmpty()) {
                return RankResult(official, TitleItem.SRC_NF, partial = false, samples = 0, days = 0)
            }
        }
        val meta = data.periodMeta[period]
        val base = data.periods[period]?.get(country)?.get(platform) ?: emptyList()
        return RankResult(
            items = filterByGenre(base, genre),
            sourceKind = TitleItem.SRC_JW,
            partial = meta?.partial ?: true,
            samples = meta?.samples ?: 0,
            days = meta?.days ?: 0,
        )
    }

    /** 기간 누적 안내 배너를 띄우는 기간(현재 제외). */
    val ACCUMULATING_PERIODS = listOf(P_1D, P_7D, P_30D, P_365D)

    /** OTT=Netflix · 장르=전체 · 1주/1달/1년 — Netflix 공식 Top 10 을 보여 주는 조합. */
    fun isNetflixOfficialCombo(platform: String, genre: String, period: String): Boolean =
        platform == PLATFORM_NETFLIX && genre == GENRE_ALL &&
            (period == P_7D || period == P_30D || period == P_365D)

    /**
     * 기간 누적 안내 배너 표시 여부.
     *  - 기간이 1일·1주·1달·1년 중 하나이고
     *  - 화면에 보여 주는 목록이 아직 쌓이는 중(partial)인 JustWatch 누적 목록일 때만 true.
     *  - Netflix 공식 Top 10(SRC_NF) 조합은 공식 데이터라 partial=false 이고,
     *    혹시 partial 값이 와도 공식 목록이면 배너를 숨긴다.
     */
    fun showAccumulatingBanner(period: String, result: RankResult): Boolean {
        if (!ACCUMULATING_PERIODS.contains(period)) return false
        if (result.sourceKind == TitleItem.SRC_NF) return false
        return result.partial
    }

    /** 상세 화면용 — OTT별 목록에는 줄거리가 없으므로 전체 목록의 같은 작품에서 보강한다. */
    fun enrich(data: RankingData, country: String, item: TitleItem): TitleItem {
        if (item.source == TitleItem.SRC_NF || item.desc.isNotBlank()) return item
        val all = data.current[country]?.get(PLATFORM_ALL) ?: return item
        val same = all.firstOrNull { it.id == item.id } ?: return item
        return item.copy(
            desc = if (item.desc.isBlank()) same.desc else item.desc,
            poster = if (item.poster.isBlank()) same.poster else item.poster,
            genres = if (item.genres.isEmpty()) same.genres else item.genres,
            platforms = if (item.platforms.isEmpty()) same.platforms else item.platforms,
            year = if (item.year == 0) same.year else item.year,
        )
    }

    /** 순위 변동 표기: ▲2 / ▼1 / NEW / — */
    fun deltaLabel(item: TitleItem): String = when {
        item.source == TitleItem.SRC_NF -> "—"
        item.isNew -> "NEW"
        item.delta == null -> "—"
        item.delta > 0 -> "▲${item.delta}"
        item.delta < 0 -> "▼${-item.delta}"
        else -> "—"
    }

    /** 장르 비중: 목록에서 장르가 등장한 횟수 내림차순. */
    fun genreCounts(items: List<TitleItem>): List<Pair<String, Int>> {
        val map = HashMap<String, Int>()
        for (it in items) {
            for (g in it.genres) map[g] = (map[g] ?: 0) + 1
        }
        return map.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }
    }

    /** 국내(선택 국가) OTT별 1위 목록 — 비교 탭에서 사용. */
    fun topByPlatform(data: RankingData, country: String): List<Pair<Platform, List<TitleItem>>> {
        val out = ArrayList<Pair<Platform, List<TitleItem>>>()
        for (p in availablePlatforms(data, country)) {
            if (p.id == PLATFORM_ALL) continue
            val list = data.current[country]?.get(p.id) ?: continue
            if (list.isNotEmpty()) out.add(p to list)
        }
        return out
    }
}
