#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""초간단OTT인기순위 Google Play 스토어 등록 문구 10개 언어 생성.

실행: python3 tools/playstore_listings_10lang.py
출력: /workspace/downloads/ott-rank-store-v1.0.0/playstore_listings_10lang.{json,md}
"""
import json
import os

OUT_DIR = "/workspace/downloads/ott-rank-store-v1.0.1"
PKG = "com.jootaanim.ottrank"

LISTINGS = [
    {
        "lang": "ko", "locale": "ko-KR",
        "title": "초간단OTT인기순위 — OTT 순위 한눈에",
        "short": "넷플릭스·디즈니+·티빙 등 OTT 인기 순위, 국가별·장르별로 30분마다 갱신.",
        "full": """OTT에서 지금 뭐가 인기일까요? 초간단OTT인기순위가 한눈에 보여 드립니다.

넷플릭스, 디즈니+, 티빙, 웨이브, 쿠팡플레이, 왓챠, Prime Video, Apple TV+, HBO Max의 인기 순위를 국가별·OTT별·장르별로 30분마다 새로 불러옵니다.

■ 이런 걸 볼 수 있어요
• 실시간 순위 — 현재·1일·1주·1달·1년 기준으로 OTT별 인기 순위를 카드로 보여 줍니다. 순위 변동(▲/▼/NEW), 트렌드 지수, 제공 OTT 배지, 영화·시리즈 구분까지.
• 국가별 — 한국, 미국, 일본, 영국, 독일, 프랑스, 브라질, 대만, 인도네시아, 캐나다 10개국.
• 장르별 — 드라마, 액션·어드벤처, 코미디, 미스터리·스릴러, 로맨스, SF, 애니메이션, 다큐멘터리, 범죄, 판타지, 예능·리얼리티, 역사 12종 + 영화/시리즈 필터.
• OTT 비교 — OTT별 1~3위를 한눈에, 국가별 1위를 나란히 비교합니다.
• 장르 트렌드 — 상위 작품의 장르 비중을 막대 그래프로 보고, 장르별 인기 Top 3를 확인합니다.
• Netflix 공식 Top 10 — OTT를 Netflix로 고르면 1주·1달·1년 탭에서 Netflix 공식 Tudum Top 10(주간 조회수·시청시간, 4주·52주 누적)을 국가별로 보여 줍니다.
• 작품 상세 — 포스터, 연도, 장르, 제공 OTT, 순위 변동, 줄거리, 출처.
• 10개 언어 지원(한국어·영어·일본어·중국어 번체·스페인어·포르투갈어·독일어·프랑스어·인도네시아어·베트남어), 다크 모드 지원.

■ 데이터에 대해 정직하게
OTT 플랫폼들은 30분마다 갱신되는 공식 시청률(%)을 외부에 공개하지 않습니다. 그래서 이 앱은 가짜 퍼센트를 만들지 않고, JustWatch 공개 인기 순위와 Netflix 공식 Tudum Top 10을 바탕으로 한 '인기 순위'와 '트렌드 지수'를 보여 드립니다. 누적 데이터가 쌓이는 동안에는 수집 일차를 함께 표시합니다.

■ 무료 · 회원가입 없음
• 무료이며 회원가입·로그인이 없습니다.
• 기본 국가 설정과 데이터 캐시만 기기 안에 저장합니다.
• 화면 아래 Google AdMob 배너 광고가 표시됩니다.
• 앱은 OTT 플랫폼의 공식 앱이 아니며, 작품의 저작권은 각 권리자에게 있습니다.

문의: 운영자 psdus · psdus0331@gmail.com
개인정보처리방침: https://jootaanim.github.io/ott-rank/privacy-policy.html
""",
    },
    {
        "lang": "en", "locale": "en-US",
        "title": "Simple OTT Rank — OTT Charts",
        "short": "OTT popularity rankings by country and genre — refreshed every 30 minutes.",
        "full": """What is popular on OTT right now? Simple OTT Rank shows it at a glance.

Popularity rankings for Netflix, Disney+, TVING, wavve, Coupang Play, Watcha, Prime Video, Apple TV+ and HBO Max, refreshed every 30 minutes by country, OTT and genre.

■ What you can do
• Live ranking — see OTT popularity from Now · 1 Day · 1 Week · 1 Month · 1 Year, with rank change (▲/▼/NEW), trend score, provider badges and movie/series tags.
• By country — South Korea, United States, Japan, United Kingdom, Germany, France, Brazil, Taiwan, Indonesia, Canada.
• By genre — Drama, Action & Adventure, Comedy, Mystery & Thriller, Romance, Sci-Fi, Animation, Documentary, Crime, Fantasy, Reality, History, plus Movies/Series filters.
• OTT compare — Top 3 for every OTT in one place, and No.1 by country side by side.
• Genre trends — a genre-share bar chart and the Top 3 titles for each genre.
• Official Netflix Top 10 — pick Netflix and the 1 Week / 1 Month / 1 Year tabs show the official Netflix Tudum Top 10 (weekly views and hours, 4-week and 52-week cumulative) by country.
• Title details — poster, year, genres, providers, rank change, synopsis and source.
• 10 languages (English, Korean, Japanese, Chinese Traditional, Spanish, Portuguese, German, French, Indonesian, Vietnamese) and dark mode.

■ Honest about the data
OTT platforms do not publish official ratings (%) updated every 30 minutes. Instead of making up a percentage, this app shows popularity rankings and a trend score based on JustWatch public popularity rankings and the official Netflix Tudum Top 10. While history is still accumulating, the collection day is shown.

■ Free, no sign-up
• Free. No account, no login.
• Only your default country and a data cache are stored on your device.
• A Google AdMob banner appears at the bottom of the screen.
• This app is not an official app of any OTT platform; titles belong to their respective rights holders.

Contact: psdus · psdus0331@gmail.com
Privacy policy: https://jootaanim.github.io/ott-rank/privacy-policy.html
""",
    },
    {
        "lang": "ja", "locale": "ja-JP",
        "title": "かんたんOTT人気ランキング — OTT人気順位",
        "short": "OTT人気順位を国別・ジャンル別に30分ごとに更新。",
        "full": """いまOTTで何が人気？「かんたんOTT人気ランキング」がひと目でわかります。

Netflix、Disney+、TVING、wavve、Coupang Play、Watcha、Prime Video、Apple TV+、HBO Max の人気順位を、国別・OTT別・ジャンル別に30分ごとに更新します。

■ できること
• リアルタイム順位 — 「現在・1日・1週間・1か月・1年」で人気順位をカード表示。順位変動（▲/▼/NEW）、トレンド指数、配信OTTバッジ、映画/シリーズの区別つき。
• 国別 — 韓国、アメリカ、日本、イギリス、ドイツ、フランス、ブラジル、台湾、インドネシア、カナダの10か国。
• ジャンル別 — ドラマ、アクション・アドベンチャー、コメディ、ミステリー・スリラー、ロマンス、SF、アニメ、ドキュメンタリー、犯罪、ファンタジー、リアリティ、歴史の12種＋映画/シリーズフィルター。
• OTT比較 — OTTごとの1〜3位を一覧に、国ごとの1位を並べて比較。
• ジャンル動向 — 上位作品のジャンル比率を棒グラフで表示し、ジャンル別人気Top 3を確認。
• Netflix公式Top 10 — OTTでNetflixを選ぶと、1週間・1か月・1年のタブでNetflix公式Tudum Top 10（週間再生数・視聴時間、4週・52週累計）を国別に表示します。
• 作品詳細 — ポスター、年、ジャンル、配信OTT、順位変動、あらすじ、出典。
• 10言語対応（日本語・英語・韓国語・中国語繁体・スペイン語・ポルトガル語・ドイツ語・フランス語・インドネシア語・ベトナム語）、ダークモード対応。

■ データについて正直に
OTT各社は30分ごとに更新される公式視聴率(%)を公開していません。そのため本アプリは偽のパーセントを作らず、JustWatchの公開人気順位とNetflix公式Tudum Top 10にもとづく「人気順位」と「トレンド指数」を表示します。データが蓄積中のあいだは収集日数も表示します。

■ 無料・登録不要
• 無料。アカウントもログインもありません。
• 既定の国とデータキャッシュだけを端末内に保存します。
• 画面下部にGoogle AdMobのバナー広告が表示されます。
• 本アプリは各OTTの公式アプリではありません。作品の権利は各権利者に帰属します。

お問い合わせ: psdus · psdus0331@gmail.com
プライバシーポリシー: https://jootaanim.github.io/ott-rank/privacy-policy.html
""",
    },
    {
        "lang": "zh-TW", "locale": "zh-TW",
        "title": "簡易OTT人氣排行 — OTT人氣榜",
        "short": "OTT 人氣排行依國家與類型每 30 分鐘更新。",
        "full": """現在 OTT 上什麼最紅？「簡易OTT人氣排行」一眼看清楚。

Netflix、Disney+、TVING、wavve、Coupang Play、Watcha、Prime Video、Apple TV+、HBO Max 的人氣排行，依國家、OTT、類型每 30 分鐘更新。

■ 功能
• 即時排行 — 以「現在・1天・1週・1個月・1年」查看人氣排行卡片，含排名變動（▲/▼/NEW）、趨勢指數、上架 OTT 標籤、電影/影集區分。
• 依國家 — 韓國、美國、日本、英國、德國、法國、巴西、台灣、印尼、加拿大共 10 國。
• 依類型 — 劇情、動作冒險、喜劇、懸疑驚悚、浪漫、科幻、動畫、紀錄片、犯罪、奇幻、實境、歷史 12 種，加上電影/影集篩選。
• OTT 比較 — 各 OTT 前三名一覽，各國第一名並排比較。
• 類型趨勢 — 以長條圖顯示類型占比，並查看各類型人氣前三名。
• Netflix 官方 Top 10 — 將 OTT 選為 Netflix，1週・1個月・1年分頁會顯示 Netflix 官方 Tudum Top 10（週觀看次數、時數，4週・52週累計）。
• 作品詳情 — 海報、年份、類型、上架 OTT、排名變動、簡介、來源。
• 支援 10 種語言（繁體中文、英文、韓文、日文、西班牙文、葡萄牙文、德文、法文、印尼文、越南文）與深色模式。

■ 關於資料
OTT 平台並未公開每 30 分鐘更新的官方收視率（%）。本應用程式不製造假百分比，而是以 JustWatch 公開人氣排行與 Netflix 官方 Tudum Top 10 為基礎，顯示「人氣排行」與「趨勢指數」。累積資料期間會標示收集天數。

■ 免費・免註冊
• 免費，無帳號、無登入。
• 只在裝置內儲存預設國家與資料快取。
• 畫面下方顯示 Google AdMob 橫幅廣告。
• 本應用程式不是任何 OTT 的官方應用程式，作品權利屬各權利人。

聯絡：psdus · psdus0331@gmail.com
隱私權政策：https://jootaanim.github.io/ott-rank/privacy-policy.html
""",
    },
    {
        "lang": "es", "locale": "es-ES",
        "title": "Ranking OTT Simple — Top OTT",
        "short": "Ranking de popularidad OTT por país y género, cada 30 minutos.",
        "full": """¿Qué es lo más popular en las OTT ahora mismo? Ranking OTT Simple te lo muestra de un vistazo.

Rankings de popularidad de Netflix, Disney+, TVING, wavve, Coupang Play, Watcha, Prime Video, Apple TV+ y HBO Max, actualizados cada 30 minutos por país, OTT y género.

■ Qué puedes hacer
• Ranking en vivo — Ahora · 1 día · 1 semana · 1 mes · 1 año, con cambio de puesto (▲/▼/NUEVO), índice de tendencia, distintivos de OTT y etiqueta de película o serie.
• Por país — Corea del Sur, Estados Unidos, Japón, Reino Unido, Alemania, Francia, Brasil, Taiwán, Indonesia y Canadá (10 países).
• Por género — Drama, Acción y aventura, Comedia, Misterio y suspense, Romance, Ciencia ficción, Animación, Documental, Crimen, Fantasía, Realidad, Historia, más filtros de Películas y Series.
• Comparar OTT — Top 3 de cada OTT en una tarjeta y el N.º 1 de cada país lado a lado.
• Tendencias por género — gráfico de proporción de géneros y Top 3 de cada género.
• Top 10 oficial de Netflix — elige Netflix y las pestañas de 1 semana, 1 mes y 1 año muestran el Top 10 oficial de Netflix Tudum (reproducciones y horas semanales, acumulado de 4 y 52 semanas) por país.
• Detalles — póster, año, géneros, OTT, cambio de puesto, sinopsis y fuente.
• 10 idiomas (español, inglés, coreano, japonés, chino tradicional, portugués, alemán, francés, indonesio, vietnamita) y modo oscuro.

■ Datos con honestidad
Las plataformas OTT no publican audiencias oficiales (%) cada 30 minutos. En lugar de inventar un porcentaje, la app muestra rankings de popularidad y un índice de tendencia basados en el ranking público de popularidad de JustWatch y en el Top 10 oficial de Netflix Tudum. Mientras los datos se acumulan, se muestra el día de recogida.

■ Gratis, sin registro
• Gratis. Sin cuenta ni inicio de sesión.
• Solo se guardan en tu dispositivo el país predeterminado y una caché de datos.
• En la parte inferior se muestra un anuncio de banner de Google AdMob.
• Esta app no es una app oficial de ninguna OTT; los títulos pertenecen a sus titulares.

Contacto: psdus · psdus0331@gmail.com
Política de privacidad: https://jootaanim.github.io/ott-rank/privacy-policy.html
""",
    },
    {
        "lang": "pt-BR", "locale": "pt-BR",
        "title": "Ranking OTT Simples — Top OTT",
        "short": "Ranking de popularidade OTT por país e gênero, a cada 30 minutos.",
        "full": """O que está em alta nas OTTS agora? O Ranking OTT Simples mostra tudo de relance.

Rankings de popularidade da Netflix, Disney+, TVING, wavve, Coupang Play, Watcha, Prime Video, Apple TV+ e HBO Max, atualizados a cada 30 minutos por país, OTT e gênero.

■ O que você pode fazer
• Ranking ao vivo — Agora · 1 dia · 1 semana · 1 mês · 1 ano, com variação de posição (▲/▼/NOVO), índice de tendência, selos de OTT e tag de filme ou série.
• Por país — Coreia do Sul, Estados Unidos, Japão, Reino Unido, Alemanha, França, Brasil, Taiwan, Indonésia e Canadá (10 países).
• Por gênero — Drama, Ação e aventura, Comédia, Mistério e suspense, Romance, Ficção científica, Animação, Documentário, Crime, Fantasia, Reality, História, além de filtros de Filmes e Séries.
• Comparar OTT — Top 3 de cada OTT em um cartão e o Nº 1 de cada país lado a lado.
• Tendências por gênero — gráfico de proporção de gêneros e Top 3 de cada gênero.
• Top 10 oficial da Netflix — escolha Netflix e as abas 1 semana, 1 mês e 1 ano mostram o Top 10 oficial da Netflix Tudum (visualizações e horas semanais, acumulado de 4 e 52 semanas) por país.
• Detalhes — pôster, ano, gêneros, OTTS, variação de posição, sinopse e fonte.
• 10 idiomas (português, inglês, coreano, japonês, chinês tradicional, espanhol, alemão, francês, indonésio, vietnamita) e modo escuro.

■ Sobre os dados
As plataformas OTT não divulgam audiência oficial (%) a cada 30 minutos. Em vez de inventar porcentagens, o app mostra rankings de popularidade e um índice de tendência com base no ranking público de popularidade do JustWatch e no Top 10 oficial da Netflix Tudum. Enquanto os dados acumulam, o dia de coleta é exibido.

■ Grátis, sem cadastro
• Grátis. Sem conta, sem login.
• Apenas o país padrão e um cache de dados ficam salvos no seu aparelho.
• Um anúncio em banner do Google AdMob aparece na parte inferior.
• Este app não é oficial de nenhuma OTT; os títulos pertencem aos seus detentores.

Contato: psdus · psdus0331@gmail.com
Política de privacidade: https://jootaanim.github.io/ott-rank/privacy-policy.html
""",
    },
    {
        "lang": "de", "locale": "de-DE",
        "title": "Einfaches OTT-Ranking",
        "short": "OTT-Beliebtheitsrangliste nach Land und Genre – alle 30 Minuten neu.",
        "full": """Was ist gerade auf OTT-Plattformen beliebt? Einfaches OTT-Ranking zeigt es auf einen Blick.

Beliebtheitsranglisten für Netflix, Disney+, TVING, wavve, Coupang Play, Watcha, Prime Video, Apple TV+ und HBO Max – alle 30 Minuten aktualisiert, nach Land, OTT und Genre.

■ Funktionen
• Live-Rangliste — Jetzt · 1 Tag · 1 Woche · 1 Monat · 1 Jahr mit Rangänderung (▲/▼/NEU), Trend-Index, OTT-Abzeichen und Film-/Serien-Kennzeichnung.
• Nach Land — Südkorea, USA, Japan, Großbritannien, Deutschland, Frankreich, Brasilien, Taiwan, Indonesien, Kanada (10 Länder).
• Nach Genre — Drama, Action & Abenteuer, Komödie, Mystery & Thriller, Romantik, Sci-Fi, Animation, Dokumentation, Krimi, Fantasy, Reality, Geschichte sowie Filter für Filme und Serien.
• OTT-Vergleich — Top 3 jedes OTTs auf einer Karte und Nr. 1 je Land nebeneinander.
• Genre-Trends — Genre-Anteil als Balkendiagramm und Top 3 je Genre.
• Offizielle Netflix Top 10 — OTT = Netflix zeigt in 1 Woche / 1 Monat / 1 Jahr die offiziellen Netflix-Tudum-Top-10 (Wochenaufrufe und -stunden, 4- und 52-Wochen-Summe) je Land.
• Titeldetails — Poster, Jahr, Genres, OTTs, Rangänderung, Beschreibung und Quelle.
• 10 Sprachen (Deutsch, Englisch, Koreanisch, Japanisch, Chinesisch Traditionell, Spanisch, Portugiesisch, Französisch, Indonesisch, Vietnamesisch) und Dunkelmodus.

■ Ehrlich zu den Daten
OTT-Plattformen veröffentlichen keine offiziellen Einschaltquoten (%), die alle 30 Minuten aktualisiert werden. Statt Zahlen zu erfinden, zeigt die App Beliebtheitsränge und einen Trend-Index auf Basis der öffentlichen JustWatch-Beliebtheitsrangliste und der offiziellen Netflix Tudum Top 10. Während sich die Historie aufbaut, wird der Sammeltag angezeigt.

■ Kostenlos, ohne Anmeldung
• Kostenlos. Kein Konto, kein Login.
• Nur Standardland und ein Daten-Cache werden auf dem Gerät gespeichert.
• Unten erscheint eine Google-AdMob-Banneranzeige.
• Diese App ist keine offizielle App einer OTT-Plattform; Titel gehören den jeweiligen Rechteinhabern.

Kontakt: psdus · psdus0331@gmail.com
Datenschutzerklärung: https://jootaanim.github.io/ott-rank/privacy-policy.html
""",
    },
    {
        "lang": "fr", "locale": "fr-FR",
        "title": "Classement OTT Simple",
        "short": "Classement de popularité OTT par pays et genre, toutes les 30 min.",
        "full": """Qu’est-ce qui est populaire sur les plateformes OTT en ce moment ? Classement OTT Simple vous le montre d’un coup d’œil.

Classements de popularité pour Netflix, Disney+, TVING, wavve, Coupang Play, Watcha, Prime Video, Apple TV+ et HBO Max, mis à jour toutes les 30 minutes par pays, OTT et genre.

■ Ce que vous pouvez faire
• Classement en direct — Maintenant · 1 jour · 1 semaine · 1 mois · 1 an, avec évolution du rang (▲/▼/NOUVEAU), indice de tendance, badges OTT et étiquette film/série.
• Par pays — Corée du Sud, États-Unis, Japon, Royaume-Uni, Allemagne, France, Brésil, Taïwan, Indonésie, Canada (10 pays).
• Par genre — Drame, Action et aventure, Comédie, Mystère et thriller, Romance, Science-fiction, Animation, Documentaire, Policier, Fantastique, Téléréalité, Histoire, plus filtres Films et Séries.
• Comparer les OTT — Top 3 de chaque OTT dans une carte et N°1 de chaque pays côte à côte.
• Tendances par genre — graphique de répartition des genres et Top 3 par genre.
• Top 10 officiel Netflix — choisissez Netflix et les onglets 1 semaine, 1 mois, 1 an affichent le Top 10 officiel Netflix Tudum (vues et heures hebdomadaires, cumul 4 et 52 semaines) par pays.
• Détails — affiche, année, genres, OTT, évolution du rang, résumé et source.
• 10 langues (français, anglais, coréen, japonais, chinois traditionnel, espagnol, portugais, allemand, indonésien, vietnamien) et mode sombre.

■ Honnêteté sur les données
Les plateformes OTT ne publient pas d’audience officielle (%) mise à jour toutes les 30 minutes. Plutôt que d’inventer un pourcentage, l’application affiche des classements de popularité et un indice de tendance basés sur le classement public de popularité JustWatch et le Top 10 officiel Netflix Tudum. Pendant l’accumulation, le jour de collecte est indiqué.

■ Gratuit, sans inscription
• Gratuit. Sans compte ni connexion.
• Seuls le pays par défaut et un cache de données sont enregistrés sur l’appareil.
• Une bannière Google AdMob s’affiche en bas de l’écran.
• Cette application n’est pas une application officielle d’une plateforme OTT ; les titres appartiennent à leurs ayants droit.

Contact : psdus · psdus0331@gmail.com
Politique de confidentialité : https://jootaanim.github.io/ott-rank/privacy-policy.html
""",
    },
    {
        "lang": "id", "locale": "id-ID",
        "title": "Peringkat OTT Sederhana",
        "short": "Peringkat popularitas OTT per negara & genre, diperbarui tiap 30 menit.",
        "full": """Apa yang sedang populer di OTT sekarang? Peringkat OTT Sederhana menampilkannya sekilas.

Peringkat popularitas Netflix, Disney+, TVING, wavve, Coupang Play, Watcha, Prime Video, Apple TV+, dan HBO Max, diperbarui tiap 30 menit berdasarkan negara, OTT, dan genre.

■ Yang bisa Anda lakukan
• Peringkat langsung — Sekarang · 1 hari · 1 minggu · 1 bulan · 1 tahun, lengkap dengan perubahan peringkat (▲/▼/BARU), indeks tren, lencana OTT, dan tag film/serial.
• Per negara — Korea Selatan, Amerika Serikat, Jepang, Inggris, Jerman, Prancis, Brasil, Taiwan, Indonesia, Kanada (10 negara).
• Per genre — Drama, Aksi & Petualangan, Komedi, Misteri & Thriller, Romansa, Fiksi ilmiah, Animasi, Dokumenter, Kriminal, Fantasi, Realitas, Sejarah, plus filter Film dan Serial.
• Bandingkan OTT — 3 teratas tiap OTT dalam satu kartu dan nomor 1 tiap negara berdampingan.
• Tren genre — grafik porsi genre dan 3 teratas per genre.
• Top 10 resmi Netflix — pilih Netflix dan tab 1 minggu, 1 bulan, 1 tahun menampilkan Top 10 resmi Netflix Tudum (tayangan dan jam mingguan, akumulasi 4 dan 52 minggu) per negara.
• Detail judul — poster, tahun, genre, OTT, perubahan peringkat, sinopsis, dan sumber.
• 10 bahasa (Indonesia, Inggris, Korea, Jepang, Mandarin Tradisional, Spanyol, Portugis, Jerman, Prancis, Vietnam) dan mode gelap.

■ Tentang data
Platform OTT tidak merilis rating resmi (%) tiap 30 menit. Alih-alih membuat persentase palsu, aplikasi ini menampilkan peringkat popularitas dan indeks tren berdasarkan peringkat popularitas publik JustWatch dan Top 10 resmi Netflix Tudum. Selama data terkumpul, hari pengumpulan ditampilkan.

■ Gratis, tanpa pendaftaran
• Gratis. Tanpa akun, tanpa login.
• Hanya negara bawaan dan cache data yang disimpan di perangkat.
• Iklan banner Google AdMob tampil di bagian bawah layar.
• Aplikasi ini bukan aplikasi resmi platform OTT mana pun; judul milik pemegang haknya masing-masing.

Kontak: psdus · psdus0331@gmail.com
Kebijakan privasi: https://jootaanim.github.io/ott-rank/privacy-policy.html
""",
    },
    {
        "lang": "vi", "locale": "vi-VN",
        "title": "Bảng Xếp Hạng OTT Đơn Giản",
        "short": "Xếp hạng phổ biến OTT theo quốc gia & thể loại, cập nhật mỗi 30 phút.",
        "full": """Hiện nay OTT đang có gì hot? Bảng Xếp Hạng OTT Đơn Giản cho bạn thấy ngay.

Xếp hạng phổ biến của Netflix, Disney+, TVING, wavve, Coupang Play, Watcha, Prime Video, Apple TV+ và HBO Max, cập nhật mỗi 30 phút theo quốc gia, OTT và thể loại.

■ Bạn có thể làm gì
• Xếp hạng trực tiếp — Hiện tại · 1 ngày · 1 tuần · 1 tháng · 1 năm, kèm thay đổi hạng (▲/▼/MỚI), chỉ số xu hướng, nhãn OTT và phân biệt phim/series.
• Theo quốc gia — Hàn Quốc, Hoa Kỳ, Nhật Bản, Anh, Đức, Pháp, Brazil, Đài Loan, Indonesia, Canada (10 quốc gia).
• Theo thể loại — Chính kịch, Hành động & Phiêu lưu, Hài, Bí ẩn & Giật gân, Lãng mạn, Khoa học viễn tưởng, Hoạt hình, Tài liệu, Tội phạm, Giả tưởng, Thực tế, Lịch sử, cùng bộ lọc Phim và Phim bộ.
• So sánh OTT — Top 3 của từng OTT trong một thẻ và số 1 của từng quốc gia đặt cạnh nhau.
• Xu hướng thể loại — biểu đồ tỷ trọng thể loại và Top 3 theo thể loại.
• Top 10 chính thức của Netflix — chọn Netflix và các tab 1 tuần, 1 tháng, 1 năm sẽ hiển thị Top 10 chính thức Netflix Tudum (lượt xem và giờ xem tuần, tích lũy 4 và 52 tuần) theo quốc gia.
• Chi tiết tác phẩm — áp phích, năm, thể loại, OTT, thay đổi hạng, tóm tắt và nguồn.
• 10 ngôn ngữ (tiếng Việt, Anh, Hàn, Nhật, Trung phồn thể, Tây Ban Nha, Bồ Đào Nha, Đức, Pháp, Indonesia) và chế độ tối.

■ Về dữ liệu
Các nền tảng OTT không công bố tỷ suất xem chính thức (%) mỗi 30 phút. Thay vì tạo ra phần trăm giả, ứng dụng hiển thị xếp hạng phổ biến và chỉ số xu hướng dựa trên xếp hạng phổ biến công khai của JustWatch và Top 10 chính thức của Netflix Tudum. Trong lúc dữ liệu đang tích lũy, ngày thu thập được hiển thị.

■ Miễn phí, không cần đăng ký
• Miễn phí. Không tài khoản, không đăng nhập.
• Chỉ quốc gia mặc định và bộ nhớ đệm dữ liệu được lưu trên thiết bị.
• Quảng cáo biểu ngữ Google AdMob hiển thị ở cuối màn hình.
• Ứng dụng này không phải ứng dụng chính thức của nền tảng OTT nào; tác phẩm thuộc về các chủ sở hữu quyền.

Liên hệ: psdus · psdus0331@gmail.com
Chính sách quyền riêng tư: https://jootaanim.github.io/ott-rank/privacy-policy.html
""",
    },
]


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    out = []
    for it in LISTINGS:
        rec = {
            "lang": it["lang"], "locale": it["locale"], "package": PKG,
            "title": it["title"], "short_description": it["short"], "full_description": it["full"],
        }
        assert len(rec["title"]) <= 30, (it["lang"], len(rec["title"]))
        assert len(rec["short_description"]) <= 80, (it["lang"], len(rec["short_description"]))
        assert len(rec["full_description"]) <= 4000, (it["lang"], len(rec["full_description"]))
        out.append(rec)
    with open(os.path.join(OUT_DIR, "playstore_listings_10lang.json"), "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, indent=2)
    with open(os.path.join(OUT_DIR, "playstore_listings_10lang.md"), "w", encoding="utf-8") as f:
        f.write("# 초간단OTT인기순위 — Google Play 스토어 등록 문구 (10개 언어)\n\n")
        f.write(f"패키지: `{PKG}` · 버전 1.0.0\n\n")
        for r in out:
            f.write(f"## {r['lang']} ({r['locale']})\n\n")
            f.write(f"**앱 이름 (≤30자, {len(r['title'])}자)**: {r['title']}\n\n")
            f.write(f"**짧은 설명 (≤80자, {len(r['short_description'])}자)**: {r['short_description']}\n\n")
            f.write("**자세한 설명**:\n\n```\n" + r["full_description"] + "```\n\n")
    print("wrote", OUT_DIR, "listings:", len(out))


if __name__ == "__main__":
    main()
