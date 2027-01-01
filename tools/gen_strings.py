#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""초간단OTT인기순위 문자열 리소스 10개 언어 생성기.

기본(values/, 영어) + values-ko / ja / zh-rTW / es / pt-rBR / de / fr / in / vi.
실행: python3 tools/gen_strings.py
"""
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")

# Google 공식 테스트 AdMob ID — 실제 앱 ID·배너 단위는 발급 전까지 테스트 ID를 사용한다.
# (앱 ID: ca-app-pub-3940256099942544~3347511713 / 배너: .../6300978111)
ADMOB_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
PRIVACY_URL = "https://jootaanim.github.io/ott-rank/privacy-policy.html"
CONTACT_URL = "https://jootaanim.github.io/ott-rank/contact.html"
DATA_URL = "https://jootaanim.github.io/ott-rank/data/rankings.json"
VERSION_LABEL = "v1.0.3"

LANGS = [
    ("values", 0),          # en (default)
    ("values-ko", 1),
    ("values-ja", 2),
    ("values-zh-rTW", 3),
    ("values-es", 4),
    ("values-pt-rBR", 5),
    ("values-de", 6),
    ("values-fr", 7),
    ("values-in", 8),
    ("values-vi", 9),
]
HEADER = {
    "values": "English (default)",
    "values-ko": "한국어",
    "values-ja": "日本語",
    "values-zh-rTW": "繁體中文（台灣）",
    "values-es": "Español",
    "values-pt-rBR": "Português (Brasil)",
    "values-de": "Deutsch",
    "values-fr": "Français",
    "values-in": "Bahasa Indonesia",
    "values-vi": "Tiếng Việt",
}

S = {}


def k(key, *tr):
    assert len(tr) == 10, (key, len(tr))
    for t in tr:
        assert t.strip(), key
    S[key] = tr


# ── 앱 · 탭 ──
k("app_name",
  "Simple OTT Rank", "초간단OTT인기순위", "かんたんOTT人気ランキング", "簡易OTT人氣排行",
  "Ranking OTT Simple", "Ranking OTT Simples", "Einfaches OTT-Ranking", "Classement OTT Simple",
  "Peringkat OTT Sederhana", "Bảng Xếp Hạng OTT Đơn Giản")
k("tab_rank", "Rank", "실시간 순위", "ランキング", "即時排行", "Ranking", "Ranking", "Rangliste", "Classement", "Peringkat", "Xếp hạng")
k("tab_compare", "OTT Compare", "OTT 비교", "OTT比較", "OTT比較", "Comparar OTT", "Comparar OTT", "OTT-Vergleich", "Comparer OTT", "Bandingkan OTT", "So sánh OTT")
k("tab_genre", "Genres", "장르 트렌드", "ジャンル", "類型趨勢", "Géneros", "Gêneros", "Genres", "Genres", "Genre", "Thể loại")
k("tab_settings", "Settings", "설정", "設定", "設定", "Ajustes", "Configurações", "Einstellungen", "Paramètres", "Pengaturan", "Cài đặt")

# ── 홈 헤더 · 기간 칩 ──
k("header_sub", "OTT popularity · updates every 30 min", "OTT 인기 순위 · 30분마다 갱신", "OTT人気順位・30分ごとに更新", "OTT 人氣排行・每 30 分鐘更新",
  "Popularidad OTT · cada 30 min", "Popularidade OTT · a cada 30 min", "OTT-Beliebtheit · alle 30 Min.", "Popularité OTT · toutes les 30 min",
  "Popularitas OTT · tiap 30 menit", "Độ phổ biến OTT · mỗi 30 phút")
k("btn_refresh", "↻ Refresh", "↻ 갱신", "↻ 更新", "↻ 更新", "↻ Actualizar", "↻ Atualizar", "↻ Aktualisieren", "↻ Actualiser", "↻ Segarkan", "↻ Làm mới")
k("refreshing", "Loading…", "불러오는 중…", "読み込み中…", "載入中…", "Cargando…", "Carregando…", "Wird geladen…", "Chargement…", "Memuat…", "Đang tải…")
k("updated_at", "Updated %1$s", "업데이트 %1$s", "更新 %1$s", "更新於 %1$s", "Actualizado %1$s", "Atualizado %1$s", "Aktualisiert %1$s", "Mis à jour %1$s", "Diperbarui %1$s", "Cập nhật %1$s")
k("collect_day", "Day %1$d of collection", "수집 %1$d일차", "収集%1$d日目", "收集第 %1$d 天", "Día %1$d de recogida", "Dia %1$d de coleta", "Sammeltag %1$d", "Jour %1$d de collecte", "Hari ke-%1$d pengumpulan", "Ngày thu thập thứ %1$d")

k("period_now", "Now", "현재", "現在", "現在", "Ahora", "Agora", "Jetzt", "Maintenant", "Sekarang", "Hiện tại")
k("period_1d", "1 Day", "1일", "1日", "1日", "1 día", "1 dia", "1 Tag", "1 jour", "1 hari", "1 ngày")
k("period_7d", "1 Week", "1주", "1週間", "1週", "1 semana", "1 semana", "1 Woche", "1 semaine", "1 minggu", "1 tuần")
k("period_30d", "1 Month", "1달", "1か月", "1個月", "1 mes", "1 mês", "1 Monat", "1 mois", "1 bulan", "1 tháng")
k("period_365d", "1 Year", "1년", "1年", "1年", "1 año", "1 ano", "1 Jahr", "1 an", "1 tahun", "1 năm")

# ── 필터 ──
k("filter_country", "Country", "국가", "国", "國家", "País", "País", "Land", "Pays", "Negara", "Quốc gia")
k("filter_platform", "OTT", "OTT", "OTT", "OTT", "OTT", "OTT", "OTT", "OTT", "OTT", "OTT")
k("filter_genre", "Genre", "장르", "ジャンル", "類型", "Género", "Gênero", "Genre", "Genre", "Genre", "Thể loại")
k("filter_all", "All", "전체", "すべて", "全部", "Todos", "Todos", "Alle", "Tous", "Semua", "Tất cả")
k("filter_sheet_title_country", "Choose country", "국가 선택", "国を選択", "選擇國家", "Elegir país", "Escolher país", "Land wählen", "Choisir un pays", "Pilih negara", "Chọn quốc gia")
k("filter_sheet_title_platform", "Choose OTT", "OTT 선택", "OTTを選択", "選擇 OTT", "Elegir OTT", "Escolher OTT", "OTT wählen", "Choisir un OTT", "Pilih OTT", "Chọn OTT")
k("filter_sheet_title_genre", "Choose genre", "장르 선택", "ジャンルを選択", "選擇類型", "Elegir género", "Escolher gênero", "Genre wählen", "Choisir un genre", "Pilih genre", "Chọn thể loại")

# ── 장르 이름 ──
k("genre_movie", "Movies", "영화", "映画", "電影", "Películas", "Filmes", "Filme", "Films", "Film", "Phim")
k("genre_series", "Series", "시리즈", "シリーズ", "影集", "Series", "Séries", "Serien", "Séries", "Serial", "Phim bộ")
k("genre_drm", "Drama", "드라마", "ドラマ", "劇情", "Drama", "Drama", "Drama", "Drame", "Drama", "Chính kịch")
k("genre_act", "Action & Adventure", "액션·어드벤처", "アクション・アドベンチャー", "動作冒險", "Acción y aventura", "Ação e aventura", "Action & Abenteuer", "Action et aventure", "Aksi & Petualangan", "Hành động & Phiêu lưu")
k("genre_cmy", "Comedy", "코미디", "コメディ", "喜劇", "Comedia", "Comédia", "Komödie", "Comédie", "Komedi", "Hài")
k("genre_trl", "Mystery & Thriller", "미스터리·스릴러", "ミステリー・スリラー", "懸疑驚悚", "Misterio y suspense", "Mistério e suspense", "Mystery & Thriller", "Mystère et thriller", "Misteri & Thriller", "Bí ẩn & Giật gân")
k("genre_rma", "Romance", "로맨스", "ロマンス", "浪漫", "Romance", "Romance", "Romantik", "Romance", "Romansa", "Lãng mạn")
k("genre_scf", "Sci-Fi", "SF", "SF", "科幻", "Ciencia ficción", "Ficção científica", "Sci-Fi", "Science-fiction", "Fiksi ilmiah", "Khoa học viễn tưởng")
k("genre_ani", "Animation", "애니메이션", "アニメ", "動畫", "Animación", "Animação", "Animation", "Animation", "Animasi", "Hoạt hình")
k("genre_doc", "Documentary", "다큐멘터리", "ドキュメンタリー", "紀錄片", "Documental", "Documentário", "Dokumentation", "Documentaire", "Dokumenter", "Tài liệu")
k("genre_crm", "Crime", "범죄", "犯罪", "犯罪", "Crimen", "Crime", "Krimi", "Policier", "Kriminal", "Tội phạm")
k("genre_fnt", "Fantasy", "판타지", "ファンタジー", "奇幻", "Fantasía", "Fantasia", "Fantasy", "Fantastique", "Fantasi", "Giả tưởng")
k("genre_rly", "Variety & Reality", "예능·리얼리티", "バラエティ・リアリティ", "綜藝・實境", "Variedad y telerrealidad", "Variedades e reality", "Variety & Reality", "Divertissement et téléréalité", "Varietas & Realitas", "Giải trí & Thực tế")
k("genre_hst", "History", "역사", "歴史", "歷史", "Historia", "História", "Geschichte", "Histoire", "Sejarah", "Lịch sử")

# ── 프로그램명 검색창 (v1.0.2) ──
k("search_placeholder", "Search programs and movies", "프로그램명·영화 제목 검색", "番組名・映画タイトルを検索", "搜尋節目・電影名稱",
  "Buscar programas y películas", "Buscar programas e filmes", "Sendungen und Filme suchen", "Rechercher programmes et films",
  "Cari acara dan film", "Tìm chương trình, phim")
k("search_results_count", "%1$d results", "검색 결과 %1$d건", "検索結果 %1$d件", "搜尋結果 %1$d 筆",
  "%1$d resultados", "%1$d resultados", "%1$d Treffer", "%1$d résultats", "%1$d hasil", "%1$d kết quả")
k("search_empty_title", "No results for '%1$s'", "'%1$s' 검색 결과가 없어요", "「%1$s」の検索結果がありません", "找不到「%1$s」的搜尋結果",
  "No hay resultados para '%1$s'", "Nenhum resultado para '%1$s'", "Keine Treffer für '%1$s'", "Aucun résultat pour « %1$s »",
  "Tidak ada hasil untuk '%1$s'", "Không có kết quả cho '%1$s'")
k("search_empty_body", "Try a different keyword.", "다른 검색어로 찾아보세요.", "別のキーワードで検索してみてください。", "請試試其他關鍵字。",
  "Prueba con otra palabra.", "Tente outra palavra-chave.", "Versuchen Sie einen anderen Suchbegriff.", "Essayez un autre mot-clé.",
  "Coba kata kunci lain.", "Hãy thử từ khóa khác.")
k("search_clear", "Clear search", "검색어 지우기", "検索語を消去", "清除搜尋字詞", "Borrar búsqueda", "Limpar busca", "Suche löschen",
  "Effacer la recherche", "Hapus pencarian", "Xóa từ khóa")
k("search_best_rank", "Best #%1$d", "최고 %1$d위", "最高 %1$d位", "最高第 %1$d 名", "Mejor n.º %1$d", "Melhor nº %1$d", "Beste Nr. %1$d",
  "Meilleur n° %1$d", "Terbaik ke-%1$d", "Cao nhất hạng %1$d")
k("search_icon_desc", "Search", "검색", "検索", "搜尋", "Buscar", "Buscar", "Suchen", "Rechercher", "Cari", "Tìm kiếm")

# ── 카드 · 표기 ──
k("type_movie", "Movie", "영화", "映画", "電影", "Película", "Filme", "Film", "Film", "Film", "Phim")
# v1.0.3 — 카드 메타 줄에서 형식(TV/영화)을 장르와 구분하는 'TV' 칩. 10개 언어 공통 'TV'.
k("type_series", "TV", "TV", "TV", "TV", "TV", "TV", "TV", "TV", "TV", "TV")
# 순위 목록 더 보기 (TOP 100을 30개씩 펼쳐 본다)
k("load_more", "Show more · %1$d / %2$d", "더 보기 · %1$d / %2$d", "もっと見る · %1$d / %2$d", "顯示更多 · %1$d / %2$d",
  "Ver más · %1$d / %2$d", "Ver mais · %1$d / %2$d", "Mehr anzeigen · %1$d / %2$d", "Voir plus · %1$d / %2$d",
  "Lihat lainnya · %1$d / %2$d", "Xem thêm · %1$d / %2$d")
k("badge_new", "NEW", "NEW", "NEW", "NEW", "NUEVO", "NOVO", "NEU", "NOUVEAU", "BARU", "MỚI")
k("note_partial", "Day %1$d of collection — accumulating (%2$d of %3$d days)", "수집 %1$d일차 — %2$d/%3$d일 누적 중", "収集%1$d日目 — %2$d/%3$d日分を蓄積中", "收集第 %1$d 天 — 累積中（%2$d/%3$d 天）",
  "Día %1$d de recogida: acumulando (%2$d de %3$d días)", "Dia %1$d de coleta — acumulando (%2$d de %3$d dias)", "Sammeltag %1$d – wird gesammelt (%2$d von %3$d Tagen)",
  "Jour %1$d de collecte — cumul en cours (%2$d sur %3$d jours)", "Hari ke-%1$d — mengumpulkan (%2$d dari %3$d hari)", "Ngày thứ %1$d — đang tích lũy (%2$d/%3$d ngày)")
k("note_netflix_week", "Official Netflix Top 10 · week of %1$s", "Netflix 공식 Top 10 · %1$s 주", "Netflix公式 Top 10・%1$s週", "Netflix 官方 Top 10・%1$s 週",
  "Top 10 oficial de Netflix · semana del %1$s", "Top 10 oficial da Netflix · semana de %1$s", "Offizielle Netflix Top 10 · Woche vom %1$s",
  "Top 10 officiel Netflix · semaine du %1$s", "Top 10 resmi Netflix · pekan %1$s", "Top 10 chính thức của Netflix · tuần %1$s")
k("period_banner_title", "Day %1$d of collection · Accumulating (%2$d/%3$d days)", "수집 %1$d일차 · 데이터 누적 중 (%2$d/%3$d일)", "収集%1$d日目・データ蓄積中（%2$d/%3$d日）", "收集第 %1$d 天・資料累積中（%2$d/%3$d 天）",
  "Día %1$d de recogida · Acumulando (%2$d/%3$d días)", "Dia %1$d de coleta · Acumulando (%2$d/%3$d dias)", "Sammeltag %1$d · Daten werden gesammelt (%2$d/%3$d Tage)",
  "Jour %1$d de collecte · Cumul en cours (%2$d/%3$d jours)", "Hari ke-%1$d · Data terkumpul (%2$d/%3$d hari)", "Ngày thu thập thứ %1$d · Đang tích lũy dữ liệu (%2$d/%3$d ngày)")
k("period_banner_body", "Period data is still building up, so different periods may look similar. Compare real 1-week, 1-month and 1-year rankings in the official Netflix Top 10.",
  "아직 기간 데이터가 쌓이는 중이라 다른 기간과 비슷하게 보일 수 있어요. 실제 1주·1달·1년 비교는 Netflix 공식 Top 10에서 바로 볼 수 있어요.",
  "期間データを蓄積中のため、他の期間と似て見えることがあります。実際の1週間・1か月・1年の比較はNetflix公式 Top 10ですぐに確認できます。",
  "期間資料仍在累積中，不同期間看起來可能相似。實際的 1 週、1 個月、1 年比較可直接在 Netflix 官方 Top 10 查看。",
  "Los datos del periodo aún se están acumulando, así que distintos periodos pueden verse parecidos. Compara 1 semana, 1 mes y 1 año reales en el Top 10 oficial de Netflix.",
  "Os dados do período ainda estão sendo acumulados, então períodos diferentes podem parecer iguais. Compare 1 semana, 1 mês e 1 ano reais no Top 10 oficial da Netflix.",
  "Die Zeitraumdaten werden noch gesammelt, daher können verschiedene Zeiträume ähnlich aussehen. Echte 1-Woche-, 1-Monat- und 1-Jahr-Rankings gibt es direkt in den offiziellen Netflix Top 10.",
  "Les données de période sont encore en cours d’accumulation, différents périodes peuvent donc se ressembler. Comparez les vraies tendances 1 semaine, 1 mois et 1 an dans le Top 10 officiel Netflix.",
  "Data periode masih dikumpulkan, jadi periode berbeda bisa terlihat mirip. Bandingkan 1 minggu, 1 bulan, dan 1 tahun sebenarnya di Top 10 resmi Netflix.",
  "Dữ liệu theo kỳ vẫn đang được tích lũy nên các kỳ khác nhau có thể trông giống nhau. So sánh 1 tuần, 1 tháng, 1 năm thực tế ngay trong Top 10 chính thức của Netflix.")
k("period_banner_cta", "View official Netflix", "Netflix 공식 보기", "Netflix公式を見る", "查看 Netflix 官方",
  "Ver Netflix oficial", "Ver Netflix oficial", "Offizielles Netflix ansehen", "Voir le Netflix officiel", "Lihat Netflix resmi", "Xem Netflix chính thức")
k("note_basis", "OTTs don’t publish live ratings (%), so we show popularity ranks and a trend score.", "OTT는 실시간 시청률(%)을 공개하지 않아 인기 순위와 트렌드 지수로 보여 드려요.", "OTTはリアルタイム視聴率(%)を公開していないため、人気順位とトレンド指数で表示します。", "OTT 並未公開即時收視率（%），因此以人氣排行與趨勢指數呈現。",
  "Las OTT no publican audiencias (%) en vivo; mostramos ranking de popularidad e índice de tendencia.", "As OTTs não divulgam audiência (%) ao vivo; mostramos ranking de popularidade e índice de tendência.", "OTTs veröffentlichen keine Live-Einschaltquoten (%); wir zeigen Beliebtheitsrang und Trend-Index.",
  "Les OTT ne publient pas d’audience (%) en direct ; nous affichons un classement de popularité et un indice de tendance.", "OTT tidak merilis rating (%) langsung; kami menampilkan peringkat popularitas dan indeks tren.", "Các OTT không công bố tỷ suất xem (%) trực tiếp; chúng tôi hiển thị xếp hạng phổ biến và chỉ số xu hướng.")
k("label_trend_score", "Trend score", "트렌드 지수", "トレンド指数", "趨勢指數", "Índice de tendencia", "Índice de tendência", "Trend-Index", "Indice de tendance", "Indeks tren", "Chỉ số xu hướng")
k("label_views", "Weekly views", "주간 조회수", "週間再生数", "週觀看次數", "Reproducciones semanales", "Visualizações semanais", "Wochenaufrufe", "Vues hebdo", "Tayangan mingguan", "Lượt xem tuần")
k("label_hours", "Weekly hours", "주간 시청시간", "週間視聴時間", "週觀看時數", "Horas semanales", "Horas semanais", "Wochenstunden", "Heures hebdo", "Jam tayangan", "Giờ xem tuần")
k("label_weeks_top10", "%1$d weeks in Top 10", "Top 10 진입 %1$d주", "Top 10入り %1$d週", "進榜 %1$d 週", "%1$d semanas en el Top 10", "%1$d semanas no Top 10", "%1$d Wochen in den Top 10", "%1$d semaines dans le Top 10", "%1$d pekan di Top 10", "%1$d tuần trong Top 10")
k("label_source", "Source", "출처", "出典", "來源", "Fuente", "Fonte", "Quelle", "Source", "Sumber", "Nguồn")
k("source_justwatch", "JustWatch popularity rank", "JustWatch 인기 순위", "JustWatch 人気順位", "JustWatch 人氣排行", "Ranking de popularidad de JustWatch", "Ranking de popularidade do JustWatch", "JustWatch-Beliebtheitsrang", "Classement de popularité JustWatch", "Peringkat popularitas JustWatch", "Xếp hạng phổ biến JustWatch")
k("source_netflix", "Netflix Tudum Top 10", "Netflix Tudum Top 10", "Netflix Tudum Top 10", "Netflix Tudum Top 10", "Netflix Tudum Top 10", "Netflix Tudum Top 10", "Netflix Tudum Top 10", "Netflix Tudum Top 10", "Netflix Tudum Top 10", "Netflix Tudum Top 10")

# ── OTT 비교 ──
k("compare_platform_title", "Top 3 by OTT", "OTT별 1~3위", "OTT別 1〜3位", "各 OTT 前三名", "Top 3 por OTT", "Top 3 por OTT", "Top 3 je OTT", "Top 3 par OTT", "3 teratas per OTT", "Top 3 theo OTT")
k("compare_country_title", "No.1 by country", "국가별 1위 비교", "国別1位の比較", "各國第一名比較", "N.º 1 por país", "Nº 1 por país", "Nr. 1 je Land", "N°1 par pays", "Nomor 1 tiap negara", "Số 1 theo quốc gia")
k("compare_no_data", "No ranking for this OTT in this country", "이 국가에는 이 OTT 순위가 없어요", "この国ではこのOTTの順位がありません", "此國家沒有這家 OTT 的排行", "No hay ranking de esta OTT en este país", "Sem ranking desta OTT neste país", "Keine Rangliste für diesen OTT in diesem Land", "Pas de classement pour cet OTT dans ce pays", "Tidak ada peringkat OTT ini di negara ini", "Không có xếp hạng OTT này ở quốc gia này")

# ── 장르 트렌드 ──
k("genre_share_title", "Titles by genre", "장르별 작품 수", "ジャンル別作品数", "各類型作品數", "Títulos por género", "Títulos por gênero", "Titel je Genre", "Titres par genre", "Judul per genre", "Số tựa theo thể loại")
k("genre_top_title", "Top 3 by genre", "장르별 인기 Top 3", "ジャンル別 人気 Top 3", "各類型人氣前三名", "Top 3 por género", "Top 3 por gênero", "Top 3 je Genre", "Top 3 par genre", "3 teratas per genre", "Top 3 theo thể loại")
k("genre_share_basis", "Live on %1$s · titles per genre (%2$d genres)", "현재 %1$s · %2$d개 장르별 인기 작품 수", "現在の%1$s・%2$dジャンル別の人気作品数", "目前 %1$s・%2$d 個類型的人氣作品數",
  "En %1$s · títulos por género (%2$d géneros)", "Em %1$s · títulos por gênero (%2$d gêneros)", "Aktuell auf %1$s · Titel je Genre (%2$d Genres)",
  "Sur %1$s · titres par genre (%2$d genres)", "Di %1$s · judul per genre (%2$d genre)", "Trên %1$s · số tựa theo thể loại (%2$d thể loại)")
k("genre_titles_count", "%1$d titles", "%1$d개", "%1$d件", "%1$d 部", "%1$d títulos", "%1$d títulos", "%1$d Titel", "%1$d titres", "%1$d judul", "%1$d tựa")

# ── 설정 ──
k("settings_title", "Settings", "설정", "設定", "設定", "Ajustes", "Configurações", "Einstellungen", "Paramètres", "Pengaturan", "Cài đặt")
k("settings_sub", "App settings", "앱 설정", "アプリ設定", "應用程式設定", "Ajustes de la aplicación", "Configurações do app", "App-Einstellungen", "Paramètres de l’application", "Pengaturan aplikasi", "Cài đặt ứng dụng")
k("section_default_country", "Default country", "기본 국가", "既定の国", "預設國家", "País predeterminado", "País padrão", "Standardland", "Pays par défaut", "Negara bawaan", "Quốc gia mặc định")
k("default_country_desc", "The home screen opens on this country.", "앱을 열면 이 국가의 순위부터 보여 드려요.", "アプリを開くと、この国の順位から表示します。", "開啟應用程式時，先顯示這個國家的排行。",
  "Al abrir la app se muestra primero este país.", "Ao abrir o app, este país aparece primeiro.", "Beim Öffnen zeigt die App zuerst dieses Land.", "À l’ouverture, l’application affiche d’abord ce pays.", "Saat dibuka, aplikasi menampilkan negara ini lebih dulu.", "Khi mở ứng dụng, quốc gia này được hiển thị đầu tiên.")
k("section_data", "About the data", "데이터 안내", "データについて", "資料說明", "Sobre los datos", "Sobre os dados", "Über die Daten", "À propos des données", "Tentang data", "Về dữ liệu")
k("data_basis_title", "Popularity rank, not a ratings percentage", "시청률이 아니라 인기 순위예요", "視聴率ではなく人気順位です", "這不是收視率，而是人氣排行",
  "Es ranking de popularidad, no un porcentaje de audiencia", "É ranking de popularidade, não audiência em %", "Beliebtheitsrang, keine Einschaltquote", "Classement de popularité, pas un taux d’audience", "Ini peringkat popularitas, bukan persentase rating", "Đây là xếp hạng phổ biến, không phải tỷ suất xem")
k("data_basis_body", "OTT platforms do not publish official ratings (%) updated every 30 minutes. This app collects JustWatch public popularity rankings and the official Netflix Tudum Top 10 (weekly views and hours) every 30 minutes.",
  "OTT 플랫폼은 30분마다 갱신되는 공식 시청률(%)을 외부에 공개하지 않습니다. 이 앱은 JustWatch 공개 인기 순위와 Netflix 공식 Tudum Top 10(주간 조회수·시청시간)을 30분마다 모아 보여 드립니다.",
  "OTT各社は30分ごとに更新される公式視聴率(%)を公開していません。このアプリはJustWatchの公開人気順位とNetflix公式Tudum Top 10（週間再生数・視聴時間）を30分ごとに集めて表示します。",
  "OTT 平台不會公開每 30 分鐘更新的官方收視率（%）。本應用程式每 30 分鐘收集 JustWatch 公開人氣排行與 Netflix 官方 Tudum Top 10（週觀看次數、時數）並呈現。",
  "Las plataformas OTT no publican audiencias oficiales (%) cada 30 minutos. Esta app reúne cada 30 minutos el ranking público de popularidad de JustWatch y el Top 10 oficial de Netflix Tudum (reproducciones y horas semanales).",
  "As plataformas OTT não divulgam audiência oficial (%) a cada 30 minutos. Este app reúne a cada 30 minutos o ranking público de popularidade do JustWatch e o Top 10 oficial da Netflix Tudum (visualizações e horas semanais).",
  "OTT-Plattformen veröffentlichen keine offiziellen Einschaltquoten (%), die alle 30 Minuten aktualisiert werden. Diese App sammelt alle 30 Minuten die öffentliche Beliebtheitsrangliste von JustWatch und die offiziellen Netflix Tudum Top 10 (Wochenaufrufe und -stunden).",
  "Les plateformes OTT ne publient pas d’audience officielle (%) mise à jour toutes les 30 minutes. Cette application collecte toutes les 30 minutes le classement public de popularité JustWatch et le Top 10 officiel Netflix Tudum (vues et heures hebdomadaires).",
  "Platform OTT tidak merilis rating resmi (%) tiap 30 menit. Aplikasi ini mengumpulkan peringkat popularitas publik JustWatch dan Top 10 resmi Netflix Tudum (tayangan dan jam mingguan) setiap 30 menit.",
  "Các nền tảng OTT không công bố tỷ suất xem chính thức (%) mỗi 30 phút. Ứng dụng này thu thập xếp hạng phổ biến công khai của JustWatch và Top 10 chính thức của Netflix Tudum (lượt xem và giờ xem tuần) mỗi 30 phút.")
k("data_sources", "Data sources", "데이터 출처", "データ出典", "資料來源", "Fuentes de datos", "Fontes dos dados", "Datenquellen", "Sources des données", "Sumber data", "Nguồn dữ liệu")
k("source_justwatch_desc", "Popularity ranking by country, OTT and genre", "국가·OTT·장르별 인기 순위", "国・OTT・ジャンル別の人気順位", "依國家、OTT、類型的熱門排行",
  "Ranking de popularidad por país, OTT y género", "Ranking de popularidade por país, OTT e gênero", "Beliebtheitsrang nach Land, OTT und Genre", "Classement de popularité par pays, OTT et genre", "Peringkat popularitas per negara, OTT, dan genre", "Xếp hạng phổ biến theo quốc gia, OTT, thể loại")
k("source_netflix_desc", "Official weekly views, hours and country Top 10", "공식 주간 조회수·시청시간·국가별 Top 10", "公式の週間再生数・視聴時間・国別Top 10", "官方週觀看次數、時數與各國 Top 10",
  "Reproducciones, horas y Top 10 oficial por país", "Visualizações, horas e Top 10 oficiais por país", "Offizielle Wochenaufrufe, -stunden und Länder-Top-10", "Vues, heures et Top 10 officiels par pays", "Tayangan, jam, dan Top 10 resmi per negara", "Lượt xem, giờ và Top 10 chính thức theo quốc gia")
k("update_cycle", "Update cycle", "갱신 주기", "更新間隔", "更新週期", "Frecuencia de actualización", "Ciclo de atualização", "Aktualisierung", "Fréquence de mise à jour", "Siklus pembaruan", "Chu kỳ cập nhật")
k("update_cycle_value", "Every 30 minutes", "30분마다", "30分ごと", "每 30 分鐘", "Cada 30 minutos", "A cada 30 minutos", "Alle 30 Minuten", "Toutes les 30 minutes", "Setiap 30 menit", "Mỗi 30 phút")
k("period_guide", "“Now” shows the live popularity rank. 1 day · 1 week · 1 month · 1 year show a trend score accumulated over the period (the collection day is shown while it builds up).",
  "‘현재’는 실시간 인기 순위, 1일·1주·1달·1년은 그 기간 동안 누적한 트렌드 지수예요. (쌓이는 동안에는 수집 일차를 함께 보여 드려요.)",
  "「現在」はリアルタイム人気順位、1日・1週間・1か月・1年はその期間の蓄積トレンド指数です（蓄積中は収集日数も表示します）。",
  "「現在」為即時人氣排行，1 天・1 週・1 個月・1 年為該期間累積的趨勢指數（累積期間會標示收集天數）。",
  "«Ahora» muestra el ranking de popularidad en vivo. 1 día · 1 semana · 1 mes · 1 año muestran un índice de tendencia acumulado en el periodo (se indica el día de recogida mientras se acumula).",
  "“Agora” mostra o ranking de popularidade ao vivo. 1 dia · 1 semana · 1 mês · 1 ano mostram um índice de tendência acumulado no período (o dia de coleta aparece enquanto acumula).",
  "„Jetzt“ zeigt den Live-Beliebtheitsrang. 1 Tag · 1 Woche · 1 Monat · 1 Jahr zeigen einen über den Zeitraum gesammelten Trend-Index (während des Sammelns wird der Sammeltag angezeigt).",
  "« Maintenant » affiche le classement de popularité en direct. 1 jour · 1 semaine · 1 mois · 1 an affichent un indice de tendance cumulé sur la période (le jour de collecte s’affiche pendant l’accumulation).",
  "“Sekarang” menampilkan peringkat popularitas langsung. 1 hari · 1 minggu · 1 bulan · 1 tahun menampilkan indeks tren yang terkumpul selama periode itu (hari pengumpulan ditampilkan saat masih mengumpulkan).",
  "“Hiện tại” hiển thị xếp hạng phổ biến trực tiếp. 1 ngày · 1 tuần · 1 tháng · 1 năm hiển thị chỉ số xu hướng tích lũy trong kỳ (ngày thu thập được hiển thị trong lúc tích lũy).")
k("section_info", "Info", "정보", "情報", "資訊", "Información", "Informações", "Info", "Infos", "Informasi", "Thông tin")
k("contact_info_title", "Contact & App info", "문의하기 · 앱 정보", "お問い合わせ・アプリ情報", "聯絡與應用程式資訊", "Contacto e información", "Contato e informações", "Kontakt & App-Info", "Contact et infos", "Kontak & info aplikasi", "Liên hệ & thông tin ứng dụng")
k("privacy_policy", "Privacy policy", "개인정보처리방침", "プライバシーポリシー", "隱私權政策", "Política de privacidad", "Política de privacidade", "Datenschutzerklärung", "Politique de confidentialité", "Kebijakan privasi", "Chính sách quyền riêng tư")
k("app_version", "App version", "앱 버전", "アプリ版", "應用程式版本", "Versión de la app", "Versão do app", "App-Version", "Version de l’application", "Versi aplikasi", "Phiên bản ứng dụng")
k("admob_notice", "A Google AdMob banner ad appears at the bottom of the screen.", "화면 아래에는 Google AdMob 배너 광고가 표시됩니다.", "画面下部にはGoogle AdMobのバナー広告が表示されます。", "畫面下方會顯示 Google AdMob 橫幅廣告。",
  "En la parte inferior se muestra un anuncio de banner de Google AdMob.", "Na parte inferior aparece um anúncio em banner do Google AdMob.", "Am unteren Bildschirmrand wird eine Google-AdMob-Banneranzeige eingeblendet.", "Une bannière Google AdMob s’affiche en bas de l’écran.", "Di bagian bawah layar tampil iklan banner Google AdMob.", "Quảng cáo biểu ngữ Google AdMob hiển thị ở cuối màn hình.")
k("contact_intro", "Tell us about any question or inconvenience. You can reach us directly below.", "궁금한 점이나 불편한 점을 알려 주세요. 아래로 직접 연락하실 수 있어요.", "ご不明な点やお困りごとをお知らせください。下から直接ご連絡いただけます。", "有任何疑問或不方便的地方，歡迎告訴我們。可透過下方直接聯絡。",
  "Cuéntanos cualquier duda o inconveniente. Puedes contactarnos directamente abajo.", "Conte qualquer dúvida ou inconveniente. Você pode falar conosco diretamente abaixo.", "Teilen Sie uns Fragen oder Probleme mit. Sie erreichen uns direkt unten.", "Signalez-nous toute question ou gêne. Vous pouvez nous joindre directement ci-dessous.", "Sampaikan pertanyaan atau kendala Anda. Anda dapat menghubungi kami langsung di bawah.", "Hãy cho chúng tôi biết mọi thắc mắc hoặc bất tiện. Bạn có thể liên hệ trực tiếp bên dưới.")
k("contact_operator_label", "Operator", "운영자", "運営者", "營運者", "Operador", "Operador", "Betreiber", "Opérateur", "Operator", "Người vận hành")
k("contact_email_label", "Email", "이메일", "メール", "電子郵件", "Correo", "E-mail", "E-Mail", "E-mail", "Email", "Email")
k("contact_open_email", "Send email", "메일 보내기", "メールを送る", "寄送郵件", "Enviar correo", "Enviar e-mail", "E-Mail senden", "Envoyer un e-mail", "Kirim email", "Gửi email")
k("contact_copy_email", "Copy email", "이메일 복사", "メールをコピー", "複製電子郵件", "Copiar correo", "Copiar e-mail", "E-Mail kopieren", "Copier l’e-mail", "Salin email", "Sao chép email")
k("contact_copy_done", "Email address copied", "이메일 주소를 복사했어요", "メールアドレスをコピーしました", "已複製電子郵件地址", "Correo copiado", "E-mail copiado", "E-Mail-Adresse kopiert", "Adresse e-mail copiée", "Alamat email disalin", "Đã sao chép địa chỉ email")
k("contact_copy_failed", "Couldn’t copy", "복사하지 못했어요", "コピーできませんでした", "無法複製", "No se pudo copiar", "Não foi possível copiar", "Kopieren fehlgeschlagen", "Copie impossible", "Gagal menyalin", "Không thể sao chép")
k("contact_page", "Open contact page", "문의 페이지 열기", "お問い合わせページを開く", "開啟聯絡頁面", "Abrir página de contacto", "Abrir página de contato", "Kontaktseite öffnen", "Ouvrir la page de contact", "Buka halaman kontak", "Mở trang liên hệ")
k("btn_close", "Close", "닫기", "閉じる", "關閉", "Cerrar", "Fechar", "Schließen", "Fermer", "Tutup", "Đóng")

# ── 작품 상세 ──
k("detail_title", "Title details", "작품 정보", "作品情報", "作品資訊", "Detalles", "Detalhes", "Titeldetails", "Détails du titre", "Detail judul", "Chi tiết tác phẩm")
k("detail_year", "Year", "연도", "年", "年份", "Año", "Ano", "Jahr", "Année", "Tahun", "Năm")
k("detail_genres", "Genres", "장르", "ジャンル", "類型", "Géneros", "Gêneros", "Genres", "Genres", "Genre", "Thể loại")
k("detail_platforms", "Available on", "제공 OTT", "配信OTT", "上架 OTT", "Disponible en", "Disponível em", "Verfügbar auf", "Disponible sur", "Tersedia di", "Có trên")
k("detail_rank", "Rank", "순위", "順位", "排行", "Puesto", "Posição", "Rang", "Rang", "Peringkat", "Hạng")
k("detail_rank_value", "#%1$d", "%1$d위", "%1$d位", "第 %1$d 名", "N.º %1$d", "Nº %1$d", "Nr. %1$d", "N° %1$d", "Ke-%1$d", "Hạng %1$d")
k("detail_no_platform", "Other OTT", "기타 OTT", "その他OTT", "其他 OTT", "Otras OTT", "Outras OTT", "Andere OTTs", "Autres OTT", "OTT lain", "OTT khác")

# ── 빈 화면 · 토스트 ──
k("empty_title", "No rankings to show", "표시할 순위가 없어요", "表示できる順位がありません", "沒有可顯示的排行", "No hay rankings para mostrar", "Nenhum ranking para mostrar", "Keine Rangliste vorhanden", "Aucun classement à afficher", "Tidak ada peringkat untuk ditampilkan", "Không có xếp hạng để hiển thị")
k("empty_body", "Try another country, OTT or genre.", "다른 국가·OTT·장르를 선택해 보세요.", "別の国・OTT・ジャンルをお試しください。", "請試試其他國家、OTT 或類型。", "Prueba con otro país, OTT o género.", "Tente outro país, OTT ou gênero.", "Versuchen Sie ein anderes Land, OTT oder Genre.", "Essayez un autre pays, OTT ou genre.", "Coba negara, OTT, atau genre lain.", "Hãy thử quốc gia, OTT hoặc thể loại khác.")
k("toast_updated", "Rankings refreshed", "순위를 새로 불러왔어요", "順位を更新しました", "已更新排行", "Ranking actualizado", "Ranking atualizado", "Rangliste aktualisiert", "Classement actualisé", "Peringkat diperbarui", "Đã cập nhật xếp hạng")
k("toast_offline", "Showing saved data (offline)", "저장된 데이터로 보여 드려요 (오프라인)", "保存済みデータを表示しています（オフライン）", "顯示已儲存的資料（離線）", "Mostrando datos guardados (sin conexión)", "Mostrando dados salvos (offline)", "Gespeicherte Daten werden angezeigt (offline)", "Données enregistrées affichées (hors ligne)", "Menampilkan data tersimpan (offline)", "Đang hiển thị dữ liệu đã lưu (ngoại tuyến)")
k("toast_refresh_failed", "Couldn’t load the latest data", "최신 데이터를 불러오지 못했어요", "最新データを取得できませんでした", "無法載入最新資料", "No se pudieron cargar los datos más recientes", "Não foi possível carregar os dados mais recentes", "Neueste Daten konnten nicht geladen werden", "Impossible de charger les données récentes", "Gagal memuat data terbaru", "Không thể tải dữ liệu mới nhất")
k("toast_cant_open_browser", "Couldn’t open the browser", "브라우저를 열지 못했어요", "ブラウザを開けませんでした", "無法開啟瀏覽器", "No se pudo abrir el navegador", "Não foi possível abrir o navegador", "Browser konnte nicht geöffnet werden", "Impossible d’ouvrir le navigateur", "Tidak dapat membuka peramban", "Không thể mở trình duyệt")

NON_TRANSLATABLE = [
    ("privacy_policy_url", PRIVACY_URL),
    ("contact_page_url", CONTACT_URL),
    ("data_url", DATA_URL),
    ("admob_banner_unit_id", ADMOB_BANNER_UNIT_ID),
    ("app_version_label", VERSION_LABEL),
    ("operator_name", "psdus"),
    ("contact_email", "psdus0331@gmail.com"),
    ("app_package", "com.jootaanim.ottrank"),
]


def esc(s: str) -> str:
    return (s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("'", "\\'").replace('"', "&quot;"))


def android_escape(s: str) -> str:
    out = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    out = out.replace("'", "\\'")
    out = out.replace('"', '\\"')
    return out


def main():
    keys = list(S.keys())
    for i, (folder, idx) in enumerate(LANGS):
        d = os.path.join(RES, folder)
        os.makedirs(d, exist_ok=True)
        lines = ['<?xml version="1.0" encoding="utf-8"?>', f"<!-- {HEADER[folder]} -->", "<resources>"]
        if folder == "values":
            for name, value in NON_TRANSLATABLE:
                lines.append(f'    <string name="{name}" translatable="false">{esc(value)}</string>')
        for key in keys:
            lines.append(f'    <string name="{key}">{android_escape(S[key][idx])}</string>')
        lines.append("</resources>")
        with open(os.path.join(d, "strings.xml"), "w", encoding="utf-8") as f:
            f.write("\n".join(lines) + "\n")
        print(f"wrote {folder}/strings.xml ({len(keys)} keys)")

    dbg = os.path.join(ROOT, "app", "src", "debug", "res", "values")
    os.makedirs(dbg, exist_ok=True)
    with open(os.path.join(dbg, "strings.xml"), "w", encoding="utf-8") as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
                '    <!-- 디버그 빌드 전용 Google 공식 테스트 배너 광고 단위 ID -->\n'
                '    <string name="admob_banner_unit_id" translatable="false">'
                'ca-app-pub-3940256099942544/6300978111</string>\n</resources>\n')
    print("wrote debug/res/values/strings.xml")

    xd = os.path.join(RES, "xml")
    os.makedirs(xd, exist_ok=True)
    tags = ["en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "in", "vi"]
    body = "\n".join(f'    <locale android:name="{t}" />' for t in tags)
    with open(os.path.join(xd, "locales_config.xml"), "w", encoding="utf-8") as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n'
                '<locale-config xmlns:android="http://schemas.android.com/apk/res/android">\n'
                + body + "\n</locale-config>\n")
    print("wrote xml/locales_config.xml")


if __name__ == "__main__":
    main()
