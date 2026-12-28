#!/usr/bin/env python3
"""초간단아이스케쥴 Play Store 등록 문구 10개 언어 생성·검증 (JSON + MD)."""
import json
import os

OUT_DIR = "/workspace/downloads/kids-schedule-store-v1.0.0"
PRIVACY = "https://jootaanim.github.io/kids-schedule/privacy-policy.html"
LIMITS = {"title": 30, "short_description": 80, "full_description": 4000, "release_notes": 500}

L = []


def add(locale, language, title, short, full, notes):
    L.append({
        "locale": locale, "language": language,
        "title": title.strip(), "short_description": short.strip(),
        "full_description": full.strip(), "release_notes": notes.strip(),
    })


add("ko-KR", "ko", "초간단아이스케쥴",
    "두 아이의 학교·학원·셔틀 일정을 병렬 시간표로 한눈에. 현재 시간 빨간 줄 표시.",
    """아이들 하루 일정을 한 화면에서 비교하는 가장 간단한 방법, 초간단아이스케쥴입니다.

요일 아래에 아이 컬럼을 나란히 두고 학교·학원·화상수업·예체능 일정을 파스텔 블록으로 정리해요. 지금 이 시각이 어디쯤인지 빨간 가로줄이 1분마다 알려 줍니다.

■ 병렬 시간표
• 요일 아래 아이별 컬럼을 나란히 놓아 두 아이의 하루를 한눈에 비교
• 오늘 / 월·화 / 수~금 / 전체 보기로 빠르게 전환
• 이전 주·이번 주·다음 주 이동
• 시간축 기본 13:00~21:30(30분 단위), 설정에서 시작·종료 시각 변경
• 오늘 요일은 인디고 헤더와 '오늘' 배지로 강조
• 셔틀 승차·하차 시간을 블록 안에 표시(예: 승차 5:30 · 하차 7:15)

■ 현재 시간 빨간 가로줄
• 모든 보기에서 오늘 요일 위에 현재 시각을 빨간 가로줄과 왼쪽 점으로 표시
• 1분마다 자동 갱신, 표시 범위를 벗어나면 숨김

■ 일정 추가·편집
• 빈 칸을 누르면 그 아이·날짜·시각이 채워진 채로 일정 추가
• 블록을 누르면 수정·삭제
• 일정명, 아이, 카테고리(5색), 매주 요일 반복 또는 특정 날짜만, 시작·종료 시간, 승차·하차 시간, 메모
• 범례를 눌러 카테고리별 표시·숨김

■ 공유·이미지 저장
• 지금 보이는 시간표를 깔끔한 PNG 이미지로 만들어 가족 카톡 등에 공유
• 갤러리에 저장

■ 설정
• 아이 1~4명 추가·이름 변경·색상 변경·삭제
• 카테고리 이름 변경
• 표시 시간 범위, 앱 언어(10개 언어 + 시스템 기본)
• 데이터 초기화, 샘플 데이터 다시 채우기

■ 개인정보와 저장
• 모든 일정은 기기 안에만 저장되며 외부 서버로 전송하지 않습니다.
• 회원가입·로그인·계정이 없습니다.
• 하단에는 Google AdMob 배너 광고가 표시되며, 광고 게재를 위해 인터넷 권한과 광고 ID를 사용합니다.
• 개인정보처리방침: """ + PRIVACY + """

■ 10개 언어 지원
• 한국어, 영어, 일본어, 중국어 번체, 스페인어, 포르투갈어(브라질), 독일어, 프랑스어, 인도네시아어, 베트남어
• 그 외 언어 기기에서는 영어로 표시됩니다.""",
    "v1.0.0 첫 출시 — 아이별 병렬 시간표, 현재 시간 빨간 가로줄, 셔틀 승차·하차, 이미지 공유, 10개 언어")

add("en-US", "en", "Simple Kids Schedule",
    "Kids' school, academy and shuttle plans side by side, with a red now line.",
    """The simplest way to see your kids' day at a glance — Simple Kids Schedule.

Each day header sits above one column per child, with pastel blocks for school, academy, online classes and sports. A red line shows where “now” is, updated every minute.

■ Side-by-side timetable
• One column per child under each weekday, so you can compare two kids at a glance
• Quick tabs: Today / Mon·Tue / Wed–Fri / All
• Move to the previous week, this week or the next week
• Time axis 1:00 PM–9:30 PM by default (30-minute rows); change start and end in Settings
• Today's weekday is highlighted with an indigo header and a Today badge
• Shuttle pickup and drop-off times shown inside the block (e.g. Pickup 5:30 · Drop-off 7:15)

■ Red current-time line
• On every view, a red horizontal line with a dot on the left marks the current time on today's weekday
• Updates automatically every minute and hides when outside the displayed hours

■ Add and edit events
• Tap an empty cell to add an event with that child, date and time filled in
• Tap a block to edit or delete it
• Name, child, category (5 colors), repeat weekly or one date only, start and end time, pickup and drop-off time, memo
• Tap a legend item to show or hide a category

■ Share and save an image
• Turn the timetable you are looking at into a clean PNG to share with family chat
• Save it to your gallery

■ Settings
• Add up to 4 children, rename them, change colors, delete
• Rename categories
• Display hours, app language (10 languages + system default)
• Reset all data, reload sample data

■ Privacy and storage
• Everything stays on your device and is never sent to a server.
• No sign-up, no login, no account.
• A Google AdMob banner is shown at the bottom; internet permission and the ad ID are used for ads.
• Privacy policy: """ + PRIVACY + """

■ 10 languages
• Korean, English, Japanese, Traditional Chinese, Spanish, Portuguese (Brazil), German, French, Indonesian, Vietnamese
• Other languages fall back to English.""",
    "v1.0.0 — first release: side-by-side timetable, red now line, shuttle times, share image, 10 languages")

add("ja-JP", "ja", "シンプル子どもスケジュール",
    "学校・塾・送迎の予定を子ども別に並べた時間割。現在時刻は赤い横線で表示。",
    """子どもの1日をひと目で比べられる、いちばんシンプルな時間割アプリです。

曜日の下に子どもごとの列を並べ、学校・塾・オンライン授業・習い事の予定をパステルのブロックで整理します。今がどのあたりかを赤い横線が1分ごとに教えてくれます。

■ 並列タイムテーブル
• 曜日の下に子ども別の列を並べ、2人の1日をひと目で比較
• 今日 / 月・火 / 水〜金 / 全体 をすぐ切り替え
• 前の週・今週・次の週へ移動
• 時間軸は既定で 13:00〜21:30（30分刻み）。設定で開始・終了時刻を変更
• 今日の曜日はインディゴのヘッダーと「今日」バッジで強調
• 送迎の乗車・降車時刻をブロック内に表示（例：乗車 5:30・降車 7:15）

■ 現在時刻の赤い横線
• すべての表示で、今日の曜日の上に現在時刻を赤い横線と左端の点で表示
• 1分ごとに自動更新し、表示範囲の外では非表示

■ 予定の追加・編集
• 空きマスを押すと、その子ども・日付・時刻が入力済みで予定を追加
• ブロックを押すと編集・削除
• 予定名、子ども、カテゴリ（5色）、毎週の曜日または特定の1日、開始・終了時刻、乗車・降車時刻、メモ
• 凡例を押すとカテゴリごとに表示・非表示

■ 共有・画像保存
• 表示中の時間割をきれいな PNG 画像にして家族のチャットへ共有
• ギャラリーに保存

■ 設定
• 子どもの追加（最大4人）・名前変更・色変更・削除
• カテゴリ名の変更
• 表示する時間帯、アプリの言語（10言語＋システムのデフォルト）
• データの初期化、サンプルデータの入れ直し

■ プライバシーと保存
• すべての予定は端末内にのみ保存され、外部サーバーには送信されません。
• 会員登録・ログイン・アカウントなし。
• 画面下部に Google AdMob のバナー広告を表示し、広告配信のためにインターネット権限と広告 ID を使用します。
• プライバシーポリシー: """ + PRIVACY + """

■ 10 言語対応
• 韓国語、英語、日本語、繁体字中国語、スペイン語、ポルトガル語（ブラジル）、ドイツ語、フランス語、インドネシア語、ベトナム語
• その他の言語は英語で表示されます。""",
    "v1.0.0 初回リリース — 子ども別タイムテーブル、現在時刻の赤い横線、送迎時刻、画像共有、10言語")

add("zh-TW", "zh", "簡單孩子行事曆",
    "用並排時間表一眼看懂孩子的學校、補習與接送行程，紅線標出現在時間。",
    """一眼比較孩子一整天行程，最簡單的方式就是「簡單孩子行事曆」。

每個星期標題下，為每個孩子各放一欄，用柔和色塊整理學校、補習、線上課程與才藝運動行程。紅色橫線會每分鐘更新，告訴您現在到了哪裡。

■ 並排時間表
• 星期下方並排顯示每個孩子的欄位，一眼比較兩個孩子的一天
• 快速切換：今天 / 週一·週二 / 週三~週五 / 全部
• 前往上一週、本週、下一週
• 時間軸預設 13:00~21:30（每 30 分鐘一格），可在設定中更改開始與結束時間
• 今天以靛藍標題與「今天」徽章強調
• 在區塊內顯示接送的上車、下車時間（例：上車 5:30 · 下車 7:15）

■ 紅色現在時間線
• 所有檢視中，在今天那一欄上方以紅色橫線與左端圓點標出目前時間
• 每分鐘自動更新，超出顯示時間範圍時自動隱藏

■ 新增與編輯行程
• 點空白格，即帶入該孩子、日期與時間來新增行程
• 點區塊即可編輯或刪除
• 行程名稱、孩子、分類（5 色）、每週重複或只此一天、開始與結束時間、上下車時間、備註
• 點圖例可依分類顯示或隱藏

■ 分享與儲存圖片
• 將目前看到的時間表做成乾淨的 PNG 圖片，分享到家人聊天室
• 儲存到相簿

■ 設定
• 新增最多 4 位孩子、更改名字、顏色、刪除
• 更改分類名稱
• 顯示時間範圍、應用程式語言（10 種語言＋系統預設）
• 重設所有資料、重新載入範例資料

■ 隱私與儲存
• 所有行程只儲存在您的裝置內，不會傳送到伺服器。
• 不需註冊、登入或帳號。
• 底部會顯示 Google AdMob 橫幅廣告，並使用網際網路權限與廣告 ID 來刊登廣告。
• 隱私權政策: """ + PRIVACY + """

■ 支援 10 種語言
• 韓文、英文、日文、繁體中文、西班牙文、葡萄牙文（巴西）、德文、法文、印尼文、越南文
• 其他語言將以英文顯示。""",
    "v1.0.0 首次推出 — 孩子並排時間表、紅色現在時間線、接送時間、圖片分享、10 種語言")

add("es-ES", "es", "Agenda Infantil Simple",
    "Escuela, academia y transporte de tus hijos lado a lado. Línea roja de ahora.",
    """La forma más sencilla de ver el día de tus hijos de un vistazo: Agenda Infantil Simple.

Bajo cada día se coloca una columna por niño, con bloques en tonos pastel para escuela, academia, clases en línea y deportes. Una línea roja te dice dónde está el momento actual y se actualiza cada minuto.

■ Horario lado a lado
• Una columna por niño bajo cada día para comparar a dos niños de un vistazo
• Pestañas rápidas: Hoy / Lun·Mar / Mié–Vie / Todo
• Muévete a la semana anterior, esta semana o la siguiente
• Eje horario de 13:00 a 21:30 por defecto (filas de 30 minutos); cambia inicio y fin en Ajustes
• El día de hoy se resalta con encabezado índigo y la insignia Hoy
• Horas de subida y bajada del autobús dentro del bloque (ej.: Subida 5:30 · Bajada 7:15)

■ Línea roja de la hora actual
• En todas las vistas, una línea roja horizontal con un punto a la izquierda marca la hora actual sobre el día de hoy
• Se actualiza cada minuto y se oculta fuera del horario mostrado

■ Añadir y editar eventos
• Toca una celda vacía para añadir un evento con ese niño, fecha y hora ya completados
• Toca un bloque para editarlo o eliminarlo
• Nombre, niño, categoría (5 colores), repetir cada semana o solo una fecha, inicio y fin, subida y bajada, nota
• Toca la leyenda para mostrar u ocultar una categoría

■ Compartir y guardar imagen
• Convierte el horario que ves en un PNG limpio para compartir en el chat familiar
• Guárdalo en la galería

■ Ajustes
• Añade hasta 4 niños, cambia nombre y color, elimínalos
• Cambia los nombres de las categorías
• Horario visible, idioma de la app (10 idiomas + predeterminado del sistema)
• Restablecer todos los datos, cargar de nuevo los datos de ejemplo

■ Privacidad y almacenamiento
• Todo se guarda solo en tu dispositivo y nunca se envía a un servidor.
• Sin registro, sin inicio de sesión, sin cuenta.
• Abajo se muestra un banner de Google AdMob; se usan permiso de internet e ID de publicidad.
• Política de privacidad: """ + PRIVACY + """

■ 10 idiomas
• Coreano, inglés, japonés, chino tradicional, español, portugués (Brasil), alemán, francés, indonesio, vietnamita
• Otros idiomas se muestran en inglés.""",
    "v1.0.0 — primera versión: horario lado a lado, línea roja actual, transporte, compartir imagen, 10 idiomas")

add("pt-BR", "pt-BR", "Agenda Infantil Simples",
    "Escola, curso e transporte lado a lado. Linha vermelha da hora atual.",
    """A forma mais simples de ver o dia das crianças de uma só vez: Agenda Infantil Simples.

Abaixo de cada dia fica uma coluna por criança, com blocos em tons pastel para escola, curso, aulas on-line e esportes. Uma linha vermelha mostra onde está o momento atual e é atualizada a cada minuto.

■ Quadro lado a lado
• Uma coluna por criança em cada dia para comparar as duas crianças de relance
• Abas rápidas: Hoje / Seg·Ter / Qua–Sex / Tudo
• Vá para a semana anterior, esta semana ou a próxima
• Eixo de horário padrão 13:00–21:30 (linhas de 30 minutos); mude início e fim em Configurações
• O dia de hoje ganha destaque com cabeçalho índigo e o selo Hoje
• Horários de embarque e desembarque do transporte dentro do bloco (ex.: Embarque 5:30 · Desembarque 7:15)

■ Linha vermelha da hora atual
• Em todas as visualizações, uma linha vermelha horizontal com um ponto à esquerda marca a hora atual no dia de hoje
• Atualiza sozinha a cada minuto e some quando fora do horário exibido

■ Adicionar e editar eventos
• Toque em um espaço vazio para adicionar um evento já com criança, data e horário preenchidos
• Toque em um bloco para editar ou excluir
• Nome, criança, categoria (5 cores), repetir toda semana ou só uma data, início e fim, embarque e desembarque, nota
• Toque na legenda para mostrar ou ocultar uma categoria

■ Compartilhar e salvar imagem
• Transforme a agenda que está vendo em um PNG caprichado para compartilhar no chat da família
• Salve na galeria

■ Configurações
• Adicione até 4 crianças, mude nome e cor, exclua
• Renomeie categorias
• Faixa de horário, idioma do app (10 idiomas + padrão do sistema)
• Redefinir todos os dados, recarregar dados de exemplo

■ Privacidade e armazenamento
• Tudo fica salvo só no seu aparelho e nunca é enviado a um servidor.
• Sem cadastro, sem login, sem conta.
• Um banner do Google AdMob aparece na parte inferior; permissão de internet e ID de publicidade são usados.
• Política de privacidade: """ + PRIVACY + """

■ 10 idiomas
• Coreano, inglês, japonês, chinês tradicional, espanhol, português (Brasil), alemão, francês, indonésio, vietnamita
• Outros idiomas aparecem em inglês.""",
    "v1.0.0 — primeira versão: quadro lado a lado, linha vermelha atual, transporte, compartilhar imagem, 10 idiomas")

add("de-DE", "de", "Einfacher Kinderplan",
    "Schule, Kurse und Fahrdienst der Kinder nebeneinander. Rote Jetzt-Linie.",
    """Der einfachste Weg, den Tag der Kinder auf einen Blick zu sehen: Einfacher Kinderplan.

Unter jedem Wochentag steht eine Spalte pro Kind, mit Pastellblöcken für Schule, Nachhilfe, Online-Unterricht und Sport. Eine rote Linie zeigt, wo „jetzt“ ist, und aktualisiert sich jede Minute.

■ Stundenplan nebeneinander
• Eine Spalte pro Kind unter jedem Tag, um zwei Kinder auf einen Blick zu vergleichen
• Schnelle Reiter: Heute / Mo·Di / Mi–Fr / Alle
• Vorherige Woche, diese Woche, nächste Woche
• Zeitachse standardmäßig 13:00–21:30 (30-Minuten-Zeilen); Start und Ende in den Einstellungen änderbar
• Der heutige Tag wird mit indigofarbenem Kopf und Heute-Abzeichen hervorgehoben
• Abhol- und Bringzeiten des Fahrdiensts im Block (z. B. Abholung 5:30 · Bringen 7:15)

■ Rote Jetzt-Linie
• In allen Ansichten markiert eine rote waagerechte Linie mit Punkt links die aktuelle Uhrzeit am heutigen Tag
• Aktualisiert sich jede Minute und verschwindet außerhalb des angezeigten Zeitraums

■ Termine anlegen und bearbeiten
• Leere Zelle antippen, um einen Termin mit Kind, Datum und Uhrzeit vorausgefüllt anzulegen
• Block antippen zum Bearbeiten oder Löschen
• Name, Kind, Kategorie (5 Farben), jede Woche oder nur ein Datum, Start und Ende, Abholung und Bringen, Notiz
• Legende antippen, um eine Kategorie ein- oder auszublenden

■ Teilen und Bild speichern
• Den sichtbaren Plan als sauberes PNG-Bild für den Familienchat teilen
• In der Galerie speichern

■ Einstellungen
• Bis zu 4 Kinder hinzufügen, Namen und Farbe ändern, löschen
• Kategorienamen ändern
• Angezeigter Zeitraum, App-Sprache (10 Sprachen + Systemstandard)
• Alle Daten zurücksetzen, Beispieldaten neu laden

■ Datenschutz und Speicherung
• Alle Termine bleiben nur auf dem Gerät und werden nie an einen Server gesendet.
• Keine Anmeldung, kein Konto.
• Unten wird ein Google AdMob Banner gezeigt; dafür werden Internetberechtigung und Werbe-ID verwendet.
• Datenschutzerklärung: """ + PRIVACY + """

■ 10 Sprachen
• Koreanisch, Englisch, Japanisch, traditionelles Chinesisch, Spanisch, Portugiesisch (Brasilien), Deutsch, Französisch, Indonesisch, Vietnamesisch
• Andere Sprachen werden auf Englisch angezeigt.""",
    "v1.0.0 — erste Version: Plan nebeneinander, rote Jetzt-Linie, Fahrdienstzeiten, Bild teilen, 10 Sprachen")

add("fr-FR", "fr", "Emploi du temps enfants simple",
    "École, cours et transport des enfants côte à côte. Ligne rouge actuelle.",
    """Le moyen le plus simple de voir la journée des enfants d'un coup d'œil : Emploi du temps enfants simple.

Sous chaque jour, une colonne par enfant, avec des blocs pastel pour l'école, les cours, les classes en ligne et le sport. Une ligne rouge indique où en est « maintenant » et se met à jour chaque minute.

■ Emploi du temps côte à côte
• Une colonne par enfant sous chaque jour pour comparer deux enfants d'un regard
• Onglets rapides : Aujourd'hui / Lun·Mar / Mer–Ven / Tout
• Semaine précédente, cette semaine, semaine suivante
• Axe horaire 13:00–21:30 par défaut (lignes de 30 minutes) ; début et fin modifiables dans Paramètres
• Le jour d'aujourd'hui est mis en avant avec un en-tête indigo et le badge Aujourd'hui
• Heures de montée et descente du transport dans le bloc (ex. : Montée 5:30 · Descente 7:15)

■ Ligne rouge de l'heure actuelle
• Dans toutes les vues, une ligne rouge horizontale avec un point à gauche marque l'heure actuelle sur le jour d'aujourd'hui
• Mise à jour chaque minute, masquée hors de la plage affichée

■ Ajouter et modifier un événement
• Touchez une case vide pour ajouter un événement prérempli avec l'enfant, la date et l'heure
• Touchez un bloc pour le modifier ou le supprimer
• Nom, enfant, catégorie (5 couleurs), chaque semaine ou une seule date, début et fin, montée et descente, note
• Touchez la légende pour afficher ou masquer une catégorie

■ Partager et enregistrer une image
• Transformez l'emploi du temps affiché en un PNG soigné à partager dans le chat familial
• Enregistrez-le dans la galerie

■ Paramètres
• Ajoutez jusqu'à 4 enfants, changez nom et couleur, supprimez
• Renommez les catégories
• Plage horaire, langue de l'app (10 langues + par défaut du système)
• Réinitialiser toutes les données, recharger les exemples

■ Confidentialité et stockage
• Tout reste sur votre appareil et n'est jamais envoyé à un serveur.
• Ni inscription, ni connexion, ni compte.
• Une bannière Google AdMob s'affiche en bas ; l'autorisation Internet et l'identifiant publicitaire sont utilisés.
• Politique de confidentialité : """ + PRIVACY + """

■ 10 langues
• Coréen, anglais, japonais, chinois traditionnel, espagnol, portugais (Brésil), allemand, français, indonésien, vietnamien
• Les autres langues s'affichent en anglais.""",
    "v1.0.0 — première version : emploi du temps côte à côte, ligne rouge actuelle, transport, partage d'image, 10 langues")

add("id", "id", "Jadwal Anak Sederhana",
    "Sekolah, bimbel, antar-jemput anak berdampingan. Garis merah waktu sekarang.",
    """Cara paling sederhana melihat hari anak-anak dalam satu pandangan: Jadwal Anak Sederhana.

Di bawah setiap hari ada satu kolom per anak, dengan blok warna pastel untuk sekolah, bimbel, kelas online, dan olahraga. Garis merah menunjukkan posisi waktu sekarang dan diperbarui setiap menit.

■ Jadwal berdampingan
• Satu kolom per anak di bawah tiap hari agar dua anak mudah dibandingkan
• Tab cepat: Hari ini / Sen·Sel / Rab–Jum / Semua
• Pindah ke minggu sebelumnya, minggu ini, minggu berikutnya
• Sumbu waktu bawaan 13:00–21:30 (baris 30 menit); ubah jam mulai dan selesai di Pengaturan
• Hari ini ditandai dengan kepala indigo dan lencana Hari ini
• Waktu antar dan jemput di dalam blok (contoh: Antar 5:30 · Jemput 7:15)

■ Garis merah waktu sekarang
• Di semua tampilan, garis merah mendatar dengan titik di kiri menandai waktu sekarang pada hari ini
• Diperbarui tiap menit dan disembunyikan bila di luar rentang jam yang ditampilkan

■ Tambah dan ubah jadwal
• Ketuk sel kosong untuk menambah jadwal dengan anak, tanggal, dan jam sudah terisi
• Ketuk blok untuk mengubah atau menghapus
• Nama, anak, kategori (5 warna), ulangi tiap minggu atau satu tanggal saja, jam mulai dan selesai, waktu antar dan jemput, catatan
• Ketuk legenda untuk menampilkan atau menyembunyikan kategori

■ Bagikan dan simpan gambar
• Ubah jadwal yang tampil menjadi PNG rapi untuk dibagikan ke grup keluarga
• Simpan ke galeri

■ Pengaturan
• Tambah hingga 4 anak, ubah nama dan warna, hapus
• Ubah nama kategori
• Rentang jam tampil, bahasa aplikasi (10 bahasa + bawaan sistem)
• Atur ulang semua data, muat ulang data contoh

■ Privasi dan penyimpanan
• Semua jadwal hanya tersimpan di perangkat dan tidak pernah dikirim ke server.
• Tanpa pendaftaran, tanpa login, tanpa akun.
• Banner Google AdMob tampil di bagian bawah; izin internet dan ID iklan digunakan untuk iklan.
• Kebijakan privasi: """ + PRIVACY + """

■ 10 bahasa
• Korea, Inggris, Jepang, Mandarin Tradisional, Spanyol, Portugis (Brasil), Jerman, Prancis, Indonesia, Vietnam
• Bahasa lain tampil dalam bahasa Inggris.""",
    "v1.0.0 — rilis pertama: jadwal berdampingan, garis merah waktu sekarang, antar-jemput, bagikan gambar, 10 bahasa")

add("vi-VN", "vi", "Lịch Học Bé Đơn Giản",
    "Trường, lớp học và xe đưa đón của bé song song. Vạch đỏ giờ hiện tại.",
    """Cách đơn giản nhất để nhìn cả ngày của các bé trong một khung: Lịch Học Bé Đơn Giản.

Dưới mỗi ngày là một cột cho mỗi bé, với các khối màu pastel cho trường học, lớp học thêm, học trực tuyến và thể thao. Vạch đỏ cho biết bây giờ đang ở đâu và tự cập nhật mỗi phút.

■ Thời khóa biểu song song
• Mỗi ngày có cột riêng cho từng bé để so sánh hai bé trong nháy mắt
• Chuyển nhanh: Hôm nay / T2·T3 / T4–T6 / Tất cả
• Chuyển tuần trước, tuần này, tuần sau
• Trục giờ mặc định 13:00–21:30 (mỗi dòng 30 phút); đổi giờ bắt đầu và kết thúc trong Cài đặt
• Ngày hôm nay được nhấn mạnh bằng đầu màu chàm và nhãn Hôm nay
• Giờ đón và trả xe nằm trong khối (ví dụ: Đón 5:30 · Trả 7:15)

■ Vạch đỏ giờ hiện tại
• Ở mọi chế độ xem, vạch ngang đỏ có chấm tròn bên trái đánh dấu giờ hiện tại trên ngày hôm nay
• Tự cập nhật mỗi phút và ẩn đi khi ngoài khung giờ hiển thị

■ Thêm và sửa lịch
• Chạm ô trống để thêm lịch đã điền sẵn bé, ngày và giờ
• Chạm khối để sửa hoặc xóa
• Tên, bé, nhóm (5 màu), lặp hằng tuần hoặc chỉ một ngày, giờ bắt đầu và kết thúc, giờ đón và trả, ghi chú
• Chạm chú giải để hiện hoặc ẩn nhóm

■ Chia sẻ và lưu ảnh
• Biến thời khóa biểu đang xem thành ảnh PNG gọn gàng để chia sẻ vào nhóm chat gia đình
• Lưu vào thư viện ảnh

■ Cài đặt
• Thêm tối đa 4 bé, đổi tên và màu, xóa
• Đổi tên nhóm
• Khung giờ hiển thị, ngôn ngữ ứng dụng (10 ngôn ngữ + theo hệ thống)
• Đặt lại toàn bộ dữ liệu, tải lại dữ liệu mẫu

■ Quyền riêng tư và lưu trữ
• Mọi lịch chỉ lưu trên máy của bạn và không bao giờ gửi lên máy chủ.
• Không đăng ký, không đăng nhập, không tài khoản.
• Google AdMob hiển thị biểu ngữ quảng cáo ở cuối; ứng dụng dùng quyền internet và ID quảng cáo.
• Chính sách quyền riêng tư: """ + PRIVACY + """

■ 10 ngôn ngữ
• Hàn, Anh, Nhật, Trung phồn thể, Tây Ban Nha, Bồ Đào Nha (Brazil), Đức, Pháp, Indonesia, Việt
• Ngôn ngữ khác sẽ hiển thị bằng tiếng Anh.""",
    "v1.0.0 — bản phát hành đầu tiên: thời khóa biểu song song, vạch đỏ giờ hiện tại, đưa đón, chia sẻ ảnh, 10 ngôn ngữ")


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    errors = []
    for x in L:
        for k, lim in LIMITS.items():
            if len(x[k]) > lim:
                errors.append(f"{x['locale']} {k} too long: {len(x[k])} > {lim}")
            if len(x[k]) == 0:
                errors.append(f"{x['locale']} {k} empty")
        for k in ("title", "short_description", "full_description", "release_notes"):
            if "토스" in x[k] or "toss" in x[k].lower():
                errors.append(f"{x['locale']} {k} has brand word")
    if errors:
        raise SystemExit("VALIDATION FAILED:\n" + "\n".join(errors))

    doc = {
        "app": "초간단아이스케쥴 (Simple Kids Schedule)",
        "package": "com.jootaanim.kidsschedule",
        "version_name": "1.0.0",
        "version_code": 1,
        "generated_on": "2026-12-28",
        "primary_language": "ko-KR",
        "privacy_policy_url": PRIVACY,
        "contact_email": "psdus0331@gmail.com",
        "limits": LIMITS,
        "supported_locales": [x["locale"] for x in L],
        "listings": L,
    }
    with open(os.path.join(OUT_DIR, "playstore_listings_10lang.json"), "w", encoding="utf-8") as f:
        json.dump(doc, f, ensure_ascii=False, indent=2)

    md = ["# 초간단아이스케쥴 v1.0.0 — Play Store 등록 문구 (10개 언어)", ""]
    md.append(f"- 패키지명: `com.jootaanim.kidsschedule` · 버전 `1.0.0` (versionCode 1)")
    md.append(f"- 개인정보처리방침: {PRIVACY}")
    md.append(f"- 문의: psdus0331@gmail.com")
    md.append("")
    for x in L:
        md.append(f"## {x['locale']} ({x['language']})")
        md.append("")
        md.append(f"**제목** ({len(x['title'])}/30): {x['title']}")
        md.append("")
        md.append(f"**간단 설명** ({len(x['short_description'])}/80): {x['short_description']}")
        md.append("")
        md.append(f"**출시 노트** ({len(x['release_notes'])}/500): {x['release_notes']}")
        md.append("")
        md.append(f"**전체 설명** ({len(x['full_description'])}/4000):")
        md.append("")
        md.append("```")
        md.append(x["full_description"])
        md.append("```")
        md.append("")
    with open(os.path.join(OUT_DIR, "playstore_listings_10lang.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(md))

    for x in L:
        print(x["locale"], "title", len(x["title"]), "short", len(x["short_description"]),
              "full", len(x["full_description"]), "notes", len(x["release_notes"]))
    print("OK ->", OUT_DIR)


if __name__ == "__main__":
    main()
