package com.jootaanim.ottrank

import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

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

/** 연도별 아카이브 메타(v1.0.7) — 그 해에 기록된 daily 스냅샷 수와 첫·마지막 날짜. */
data class ArchiveMeta(val days: Int, val from: String, val to: String, val partial: Boolean)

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
    /**
     * 장르 필터 보강(v1.0.3) — country -> platformKey("all"|ott id) -> genreId -> 장르 전용 순위(상위 100).
     * 목록에 100개가 안 되는 장르만 JustWatch 장르 필터로 따로 모은 것이다(기존 Top 100 목록은 그대로).
     * 예전 데이터(byGenre 없음)는 비어 있어 기존처럼 current 목록을 장르로 걸러 보여 준다.
     */
    val byGenre: Map<String, Map<String, Map<String, List<TitleItem>>>> = emptyMap(),
    /**
     * 기간별 장르 목록(v1.0.4) — period -> country -> platformKey("all"|ott id) -> genreId -> 목록(최대 100).
     * 현재는 KR 전체(OTT="all")의 1일·1주·1달·1년만 채워진다. 없으면 기존 기간 목록을 장르로 걸러 보여 준다.
     */
    val periodByGenre: Map<String, Map<String, Map<String, Map<String, List<TitleItem>>>>> = emptyMap(),
    /**
     * 연도별 과거 순위 아카이브(v1.0.7) — rankings.json 의 archiveYears(예: [2028, 2027], 내림차순)와
     * archiveMeta(연도별 기록 일수·기간). 연도별 순위 본문은 history/yearly/{YYYY}.json 에 따로 있어
     * 선택한 연도를 누를 때만 내려받아 RankingData(periods["year"]) 로 읽는다.
     */
    val archiveYears: List<Int> = emptyList(),
    val archiveMeta: Map<String, ArchiveMeta> = emptyMap(),
    /** 연도 아카이브 파일의 기록 시작·종료 날짜(일반 rankings.json 에서는 빈 문자열). */
    val archiveFrom: String = "",
    val archiveTo: String = "",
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
        val byGenre = LinkedHashMap<String, Map<String, Map<String, List<TitleItem>>>>()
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
                // 장르 필터 보강 목록(선택 필드 — 없으면 빈 맵)
                val gAll = LinkedHashMap<String, Map<String, List<TitleItem>>>()
                cobj.optJSONObject("byGenre")?.let { bg ->
                    val gkeys = bg.keys()
                    while (gkeys.hasNext()) {
                        val key = gkeys.next()
                        val gobj = bg.optJSONObject(key) ?: continue
                        val gmap = LinkedHashMap<String, List<TitleItem>>()
                        val gids = gobj.keys()
                        while (gids.hasNext()) {
                            val gid = gids.next()
                            gmap[gid] = parseItems(gobj.optJSONArray(gid))
                        }
                        if (gmap.isNotEmpty()) gAll[key] = gmap
                    }
                }
                if (gAll.isNotEmpty()) byGenre[code] = gAll
            }
        }
        val periods = LinkedHashMap<String, Map<String, Map<String, List<TitleItem>>>>()
        val periodByGenre = LinkedHashMap<String, Map<String, Map<String, Map<String, List<TitleItem>>>>>()
        root.optJSONObject("periods")?.let { p ->
            val pkeys = p.keys()
            while (pkeys.hasNext()) {
                val pid = pkeys.next()
                val pobj = p.optJSONObject(pid) ?: continue
                val byCountry = LinkedHashMap<String, Map<String, List<TitleItem>>>()
                val genreByCountry = LinkedHashMap<String, Map<String, Map<String, List<TitleItem>>>>()
                val ckeys = pobj.keys()
                while (ckeys.hasNext()) {
                    val code = ckeys.next()
                    val cobj = pobj.optJSONObject(code) ?: continue
                    val lists = LinkedHashMap<String, List<TitleItem>>()
                    val lkeys = cobj.keys()
                    while (lkeys.hasNext()) {
                        val key = lkeys.next()
                        if (key == "byGenre") {
                            // 기간별 장르 목록(선택 필드) — platformKey -> genreId -> 목록
                            val bg = cobj.optJSONObject(key) ?: continue
                            val pg = LinkedHashMap<String, Map<String, List<TitleItem>>>()
                            val pkeys2 = bg.keys()
                            while (pkeys2.hasNext()) {
                                val pkey = pkeys2.next()
                                val pgo = bg.optJSONObject(pkey) ?: continue
                                val gmap = LinkedHashMap<String, List<TitleItem>>()
                                val gids = pgo.keys()
                                while (gids.hasNext()) {
                                    val gid = gids.next()
                                    gmap[gid] = parseItems(pgo.optJSONArray(gid))
                                }
                                if (gmap.isNotEmpty()) pg[pkey] = gmap
                            }
                            if (pg.isNotEmpty()) genreByCountry[code] = pg
                            continue
                        }
                        lists[key] = parseItems(cobj.optJSONArray(key))
                    }
                    byCountry[code] = lists
                }
                periods[pid] = byCountry
                if (genreByCountry.isNotEmpty()) periodByGenre[pid] = genreByCountry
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
        val archiveYears = ArrayList<Int>()
        root.optJSONArray("archiveYears")?.let { arr ->
            for (i in 0 until arr.length()) {
                val y = arr.optInt(i, 0)
                if (y >= 2000) archiveYears.add(y)
            }
        }
        val archiveMeta = LinkedHashMap<String, ArchiveMeta>()
        root.optJSONObject("archiveMeta")?.let { o ->
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val m = o.optJSONObject(k) ?: continue
                archiveMeta[k] = ArchiveMeta(
                    days = m.optInt("days", 0),
                    from = m.optString("from", ""),
                    to = m.optString("to", ""),
                    partial = m.optBoolean("partial", false),
                )
            }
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
            byGenre = byGenre,
            periodByGenre = periodByGenre,
            archiveYears = archiveYears,
            archiveMeta = archiveMeta,
            archiveFrom = root.optString("from", ""),
            archiveTo = root.optString("to", ""),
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

/** 장르 트렌드 한 줄 — 장르 id · 그 목록 안 포함 작품 수 · 목록 대비 비중(%). */
data class GenreShare(val id: String, val count: Int, val percent: Int)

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
    /** 연도별 아카이브 파일(history/yearly/{YYYY}.json)의 periods 키(v1.0.7). */
    const val ARCHIVE_PERIOD = "year"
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

    /** 영화·시리즈 같은 형식이 아닌 실제 장르 id 인지. */
    fun isDetailGenre(genre: String): Boolean =
        genre != GENRE_ALL && genre != GENRE_MOVIE && genre != GENRE_SERIES

    /** 장르별 목록(현재 기간) — byGenre 보강 목록이 있으면 그것, 없으면 기존 목록에서 걸러 낸다. 장르 트렌드 탭에서 쓴다. */
    fun genreItems(data: RankingData, country: String, platform: String, genre: String, period: String = P_NOW): List<TitleItem> =
        listFor(data, country, platform, genre, period).items

    private fun netflixKey(period: String): String? = when (period) {
        P_7D -> "week"
        P_30D -> "month"
        P_365D -> "year"
        else -> null
    }

    fun listFor(data: RankingData, country: String, platform: String, genre: String, period: String): RankResult {
        if (period == P_NOW) {
            // 장르 필터 보강 목록(byGenre)이 있으면 그 장르 전용 순위(최대 100)를 보여 준다.
            if (isDetailGenre(genre)) {
                val boosted = data.byGenre[country]?.get(platform)?.get(genre)
                if (!boosted.isNullOrEmpty()) {
                    return RankResult(boosted, TitleItem.SRC_JW, partial = false, samples = 0, days = 0)
                }
            }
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
        // v1.0.4 — 기간 + 장르(예: 1일 · 예능·리얼리티) 는 기간별 장르 목록(최대 100)을 먼저 본다.
        // (KR 전체에만 수집 · 다른 국가·OTT 는 기존 기간 목록을 장르로 걸러 폴백)
        if (isDetailGenre(genre)) {
            val boostedPeriod = data.periodByGenre[period]?.get(country)?.get(platform)?.get(genre)
            if (!boostedPeriod.isNullOrEmpty()) {
                return RankResult(
                    items = boostedPeriod,
                    sourceKind = TitleItem.SRC_JW,
                    partial = meta?.partial ?: true,
                    samples = meta?.samples ?: 0,
                    days = meta?.days ?: 0,
                )
            }
        }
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

    /** 장르 비중: 목록에서 장르 태그가 붙은 작품 수 내림차순(같으면 장르 id 순). */
    fun genreCounts(items: List<TitleItem>): List<Pair<String, Int>> {
        val map = HashMap<String, Int>()
        for (it in items) {
            for (g in it.genres) map[g] = (map[g] ?: 0) + 1
        }
        return map.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }
    }

    /**
     * 장르 트렌드(v1.0.5) — 선택한 TOP 목록(예: 전체 TOP 100) 안에서
     * 장르 태그가 붙은 작품 수와 그 목록 대비 비중(%)을 내림차순으로 계산한다.
     * 한 작품이 여러 장르를 가질 수 있어 비중 합이 100% 를 넘을 수 있다.
     */
    fun genreShares(items: List<TitleItem>): List<GenreShare> {
        val total = items.size
        if (total == 0) return emptyList()
        return genreCounts(items).map { (id, count) ->
            GenreShare(id, count, Math.round(count * 100f / total))
        }
    }

    /**
     * 연도별 아카이브(v1.0.7) — 선택한 연도의 연간 누적 목록을 읽는다.
     * 아카이브 파일은 periods["year"] 에 국가×OTT×장르 목록을 담고 있어 listFor 를 그대로 쓴다.
     */
    fun archiveListFor(archive: RankingData, country: String, platform: String, genre: String): RankResult =
        listFor(archive, country, platform, genre, ARCHIVE_PERIOD)

    /** 연도 드롭다운에 보여 줄 연도 목록(내림차순) — rankings.json 의 archiveYears. */
    fun archiveYearOptions(data: RankingData): List<Int> {
        val years = LinkedHashSet<Int>()
        for (y in data.archiveYears) if (y >= 2000) years.add(y)
        if (years.isEmpty()) {
            data.updatedAtKst.take(4).toIntOrNull()?.let { if (it >= 2000) years.add(it) }
        }
        return years.sortedDescending()
    }

    /** 그 해에 기록된 일수 — archiveMeta[YYYY].days, 없으면 null. */
    fun archiveDays(data: RankingData, year: Int): Int? = data.archiveMeta[year.toString()]?.days

    /** 선택한 연도의 연간 누적 목록이 실제로 들어 있는지. */
    fun hasArchive(archive: RankingData?): Boolean =
        archive != null && !archive.periods[ARCHIVE_PERIOD].isNullOrEmpty()

    /**
     * 기간별 국가 목록 맵 — 현재(now)는 data.current[country], 1일·1주·1달·1년은 data.periods[period][country].
     * OTT 비교 탭(v1.0.6)이 두 섹션 모두 이 맵에서 읽어 선택한 기간 기준으로 보여 준다.
     */
    fun listsForPeriod(data: RankingData, country: String, period: String): Map<String, List<TitleItem>> =
        if (period == P_NOW) {
            data.current[country] ?: emptyMap()
        } else {
            data.periods[period]?.get(country) ?: emptyMap()
        }

    /** 국내(선택 국가) OTT별 1위 목록 — 비교 탭에서 사용. period 를 주면 그 기간 누적 목록에서 읽는다. */
    fun topByPlatform(data: RankingData, country: String, period: String = P_NOW): List<Pair<Platform, List<TitleItem>>> {
        val lists = listsForPeriod(data, country, period)
        val out = ArrayList<Pair<Platform, List<TitleItem>>>()
        for (p in availablePlatforms(data, country)) {
            if (p.id == PLATFORM_ALL) continue
            val list = lists[p.id] ?: continue
            if (list.isNotEmpty()) out.add(p to list)
        }
        return out
    }

    // ───────────────────────── 프로그램명 검색 (v1.0.2) ─────────────────────────

    /**
     * 검색 비교용 정규화 — 유니코드 NFKC · 소문자 · 문자/숫자만 남긴다.
     *  - 대소문자 무시: "MISSION" == "mission"
     *  - 공백 무시: "시 그널" == "시그널", "mission cross" == "Mission: Cross 2"
     *  - 문장부호(콜론·하이픈·따옴표 등)도 무시해 사용자가 자연스럽게 입력한 제목과 맞춘다.
     */
    fun normalizeSearch(s: String): String {
        val nfkc = Normalizer.normalize(s, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
        val out = StringBuilder(nfkc.length)
        for (ch in nfkc) {
            if (ch.isLetterOrDigit()) out.append(ch)
        }
        return out.toString()
    }

    /**
     * 선택한 국가의 전체 데이터(JustWatch 현재·기간 누적 전체 OTT + Netflix 공식 Top 10)에서
     * 제목 부분 일치 검색. 같은 작품(id)이 여러 OTT·기간·Top 10 차트에 중복 등장하면 하나로 병합해
     *  - 모든 OTT 배지(플랫폼 합집합, 데이터 순서)
     *  - 가장 높은(숫자가 작은) 순위
     *  - 그 최고 순위가 속한 출처(JustWatch / Netflix 공식)
     * 를 가진 항목 하나로 돌려준다. 결과는 최고 순위 오름차순 · 제목 순으로 정렬한다.
     */
    // 검색 캐시 — 같은 데이터 객체·국가에 대해서는 병합·정규화를 한 번만 계산한다.
    // (TOP 100 수집으로 국가별 목록이 커져 입력할 때마다 전체 목록을 다시 훑지 않도록)
    private var searchIndexData: RankingData? = null
    private var searchIndexCountry: String = ""
    private var searchIndex: List<Pair<String, TitleItem>> = emptyList()

    @Synchronized
    private fun searchIndexFor(data: RankingData, country: String): List<Pair<String, TitleItem>> {
        if (searchIndexData === data && searchIndexCountry == country && searchIndex.isNotEmpty()) return searchIndex
        val groups = LinkedHashMap<String, MutableList<TitleItem>>()
        fun addAll(list: List<TitleItem>) {
            for (it in list) {
                val key = if (it.id.isNotBlank()) it.id else "t:" + normalizeSearch(it.title)
                groups.getOrPut(key) { ArrayList() }.add(it)
            }
        }
        // JustWatch 현재 — 전체 OTT 목록 + OTT별 목록 (Top 100)
        data.current[country]?.values?.forEach { addAll(it) }
        // JustWatch 기간 누적(1일·1주·1달·1년) — 전체 OTT + OTT별
        for (p in PERIODS) {
            if (p == P_NOW) continue
            data.periods[p]?.get(country)?.values?.forEach { addAll(it) }
        }
        // 연도별 아카이브(v1.0.7) — periods["year"] (연도 아카이브만 따로 읽었을 때도 그 해 안에서 검색)
        data.periods[ARCHIVE_PERIOD]?.get(country)?.values?.forEach { addAll(it) }
        data.periodByGenre[ARCHIVE_PERIOD]?.get(country)?.values?.forEach { gmap ->
            gmap.values.forEach { addAll(it) }
        }
        // Netflix 공식 Top 10 (주간·4주·52주)
        data.netflix?.countries?.get(country)?.let { byKey ->
            for (k in listOf("week", "month", "year")) addAll(byKey[k] ?: emptyList())
        }

        val out = ArrayList<Pair<String, TitleItem>>(groups.size)
        for (occurrences in groups.values) {
            if (occurrences.isEmpty()) continue
            val first = occurrences.first()
            // 최고 순위(숫자가 가장 작은 항목). 동률이면 JustWatch 를 우선한다.
            val best = occurrences.minWithOrNull(
                compareBy<TitleItem> { it.rank }.thenBy { if (it.source == TitleItem.SRC_NF) 1 else 0 }
            ) ?: first
            // 포스터·줄거리·장르·연도가 가장 풍부한 항목을 본문으로 삼는다.
            val rich = occurrences.maxByOrNull { o ->
                (if (o.poster.isNotBlank()) 2 else 0) +
                    (if (o.desc.isNotBlank()) 2 else 0) +
                    (if (o.year > 0) 1 else 0) +
                    o.genres.size +
                    (if (o.platforms.isNotEmpty()) 1 else 0)
            } ?: first

            // 모든 OTT 배지 — 등장한 모든 목록의 플랫폼 합집합(데이터 순서 유지).
            val platSet = LinkedHashSet<String>()
            for (o in occurrences) for (pid in o.platforms) platSet.add(pid)
            val ordered = ArrayList<String>(platSet.size)
            for (p in data.platforms) if (platSet.contains(p.id)) ordered.add(p.id)
            for (pid in platSet) if (data.platforms.none { it.id == pid }) ordered.add(pid)

            val merged = rich.copy(
                rank = best.rank,
                platforms = ordered,
                source = best.source,
                delta = best.delta,
                isNew = best.isNew,
                score = occurrences.maxOfOrNull { it.score } ?: rich.score,
                samples = occurrences.maxOfOrNull { it.samples } ?: rich.samples,
                weeks = occurrences.maxOfOrNull { it.weeks } ?: rich.weeks,
                views = occurrences.maxOfOrNull { it.views } ?: rich.views,
                hours = occurrences.maxOfOrNull { it.hours } ?: rich.hours,
            )
            out.add(normalizeSearch(merged.title) to merged)
        }
        searchIndexData = data
        searchIndexCountry = country
        searchIndex = out
        return out
    }

    /**
     * 선택한 국가의 전체 데이터(JustWatch 현재·기간 누적 전체 OTT + Netflix 공식 Top 10)에서
     * 제목 부분 일치 검색. 같은 작품(id)이 여러 OTT·기간·Top 10 차트에 중복 등장하면 하나로 병합해
     *  - 모든 OTT 배지(플랫폼 합집합, 데이터 순서)
     *  - 가장 높은(숫자가 작은) 순위
     *  - 그 최고 순위가 속한 출처(JustWatch / Netflix 공식)
     * 를 가진 항목 하나로 돌려준다. 결과는 최고 순위 오름차순 · 제목 순으로 정렬한다.
     */
    fun searchTitles(data: RankingData, country: String, query: String): List<TitleItem> {
        val q = normalizeSearch(query)
        if (q.isEmpty()) return emptyList()
        val index = searchIndexFor(data, country)
        val out = ArrayList<TitleItem>()
        for ((normTitle, item) in index) {
            if (normTitle.contains(q)) out.add(item)
        }
        out.sortWith(
            compareBy<TitleItem> { it.rank }
                .thenBy { normalizeSearch(it.title) }
                .thenBy { it.title }
        )
        return out
    }
}
