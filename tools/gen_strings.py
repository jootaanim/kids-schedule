#!/usr/bin/env python3
"""초간단아이스케쥴 문자열 리소스 10개 언어 생성기.

기본(values/, 영어) + values-ko / ja / zh-rTW / es / pt-rBR / de / fr / in / vi.
실행: python3 tools/gen_strings.py
"""
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")

# Google AdMob 배너 광고 단위 (초간단아이스케쥴 · banner_main, pub-4656291081553950)
ADMOB_BANNER_UNIT_ID = "ca-app-pub-4656291081553950/7641733861"
PRIVACY_URL = "https://jootaanim.github.io/kids-schedule/privacy-policy.html"
VERSION_LABEL = "v1.0.7"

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

# key: (en, ko, ja, zh-TW, es, pt-BR, de, fr, id, vi)
S = {}


def k(key, *tr):
    assert len(tr) == 10, key
    S[key] = tr


k("app_name",
  "Simple Kids Schedule", "초간단아이스케쥴", "シンプル子どもスケジュール", "簡單孩子行事曆",
  "Agenda Infantil Simple", "Agenda Infantil Simples", "Einfacher Kinderplan", "Emploi du temps enfants simple",
  "Jadwal Anak Sederhana", "Lịch Học Bé Đơn Giản")
k("tab_schedule", "Schedule", "시간표", "時間割", "時間表", "Horario", "Horário", "Stundenplan", "Emploi du temps", "Jadwal", "Thời khóa biểu")
k("tab_settings", "Settings", "설정", "設定", "設定", "Ajustes", "Configurações", "Einstellungen", "Paramètres", "Pengaturan", "Cài đặt")
k("share_button", "Share", "공유", "共有", "分享", "Compartir", "Compartilhar", "Teilen", "Partager", "Bagikan", "Chia sẻ")
k("btn_prev_week", "Previous week", "이전 주", "前の週", "上一週", "Semana anterior", "Semana anterior", "Vorherige Woche", "Semaine précédente", "Minggu sebelumnya", "Tuần trước")
k("btn_next_week", "Next week", "다음 주", "次の週", "下一週", "Semana siguiente", "Próxima semana", "Nächste Woche", "Semaine suivante", "Minggu berikutnya", "Tuần sau")
k("btn_this_week", "This week", "이번 주", "今週", "本週", "Esta semana", "Esta semana", "Diese Woche", "Cette semaine", "Minggu ini", "Tuần này")
k("seg_today", "Today", "오늘", "今日", "今天", "Hoy", "Hoje", "Heute", "Aujourd’hui", "Hari ini", "Hôm nay")
k("seg_mon_tue", "Mon·Tue", "월·화", "月・火", "週一·週二", "Lun·Mar", "Seg·Ter", "Mo·Di", "Lun·Mar", "Sen·Sel", "T2·T3")
k("seg_wed_fri", "Wed–Fri", "수~금", "水〜金", "週三~週五", "Mié–Vie", "Qua–Sex", "Mi–Fr", "Mer–Ven", "Rab–Jum", "T4–T6")
k("seg_sat_sun", "Sat·Sun", "토·일", "土・日", "週六·日", "Sáb·Dom", "Sáb·Dom", "Sa·So", "Sam·Dim", "Sab·Min", "T7·CN")
k("seg_all", "All", "전체", "全体", "全部", "Todo", "Tudo", "Alle", "Tout", "Semua", "Tất cả")
k("gutter_time", "Time", "시간", "時間", "時間", "Hora", "Hora", "Zeit", "Heure", "Jam", "Giờ")
k("day_today_badge", "Today", "오늘", "今日", "今天", "Hoy", "Hoje", "Heute", "Aujourd’hui", "Hari ini", "Hôm nay")

k("cat_school", "School & care", "학교·방과후", "学校・放課後", "學校·課後", "Escuela y cuidado", "Escola e apoio", "Schule & Betreuung", "École & garde", "Sekolah & pengasuhan", "Trường & trông trẻ")
k("cat_study", "Study & academy", "공부·학원", "勉強・塾", "讀書·補習", "Estudio y academia", "Estudo e curso", "Lernen & Nachhilfe", "Études & cours", "Belajar & bimbel", "Học & luyện thi")
k("cat_online", "Online & tutoring", "화상·과외", "オンライン・家庭教師", "線上·家教", "En línea y tutoría", "Online e reforço", "Online & Nachhilfe", "En ligne & soutien", "Daring & les privat", "Trực tuyến & gia sư")
k("cat_sport", "Arts & sports", "예체능·스포츠", "芸術・スポーツ", "才藝·運動", "Arte y deporte", "Arte e esporte", "Kunst & Sport", "Arts & sport", "Seni & olahraga", "Nghệ thuật & thể thao")
k("cat_other", "Other", "기타 일정", "その他", "其他行程", "Otros", "Outros", "Sonstiges", "Autres", "Lainnya", "Khác")

k("legend_toggle_hint", "Tap a category to show or hide it", "카테고리를 눌러 표시·숨김", "カテゴリを押して表示・非表示", "點選分類可顯示或隱藏",
  "Toca una categoría para mostrar u ocultar", "Toque uma categoria para mostrar ou ocultar", "Kategorie antippen zum Ein-/Ausblenden", "Touchez une catégorie pour l’afficher ou la masquer", "Ketuk kategori untuk tampil atau sembunyikan", "Chạm vào nhóm để hiện hoặc ẩn")
k("schedule_hint", "Tap an empty spot to add an event · Tap a block to edit", "빈 칸을 눌러 일정 추가 · 블록을 눌러 수정", "空きマスを押して追加・ブロックを押して編集", "點空白處新增行程 · 點方塊編輯",
  "Toca un espacio vacío para añadir · Toca un bloque para editar", "Toque um espaço vazio para adicionar · Toque um bloco para editar", "Leere Stelle antippen zum Hinzufügen · Block antippen zum Bearbeiten", "Touchez un espace vide pour ajouter · Touchez un bloc pour modifier", "Ketuk ruang kosong untuk menambah · Ketuk blok untuk mengubah", "Chạm ô trống để thêm · Chạm khối để sửa")

k("time_slot_format", "%1$s~%2$s", "%1$s~%2$s", "%1$s~%2$s", "%1$s~%2$s", "%1$s~%2$s", "%1$s~%2$s", "%1$s~%2$s", "%1$s~%2$s", "%1$s~%2$s", "%1$s~%2$s")
k("time_end_only", "~%1$s", "~%1$s", "~%1$s", "~%1$s", "~%1$s", "~%1$s", "~%1$s", "~%1$s", "~%1$s", "~%1$s")
k("time_start_only", "%1$s~", "%1$s~", "%1$s~", "%1$s~", "%1$s~", "%1$s~", "%1$s~", "%1$s~", "%1$s~", "%1$s~")
k("event_pickup_dropoff", "Pickup %1$s · Drop-off %2$s", "승차 %1$s · 하차 %2$s", "乗車 %1$s・降車 %2$s", "上車 %1$s · 下車 %2$s",
  "Subida %1$s · Bajada %2$s", "Embarque %1$s · Desembarque %2$s", "Abholung %1$s · Bringen %2$s", "Montée %1$s · Descente %2$s", "Antar %1$s · Turun %2$s", "Đón %1$s · Trả %2$s")
k("event_pickup_only", "Pickup %1$s", "승차 %1$s", "乗車 %1$s", "上車 %1$s", "Subida %1$s", "Embarque %1$s", "Abholung %1$s", "Montée %1$s", "Antar %1$s", "Đón %1$s")
k("event_dropoff_only", "Drop-off %1$s", "하차 %1$s", "降車 %1$s", "下車 %1$s", "Bajada %1$s", "Desembarque %1$s", "Bringen %1$s", "Descente %1$s", "Turun %1$s", "Trả %1$s")
k("week_range_format", "%1$s ~ %2$s", "%1$s ~ %2$s", "%1$s ~ %2$s", "%1$s ~ %2$s", "%1$s ~ %2$s", "%1$s ~ %2$s", "%1$s ~ %2$s", "%1$s ~ %2$s", "%1$s ~ %2$s", "%1$s ~ %2$s")

k("sample_school", "School", "학교", "学校", "學校", "Escuela", "Escola", "Schule", "École", "Sekolah", "Trường học")
k("sample_aftercare", "After-school", "학교 방과후", "放課後", "課後照顧", "Extraescolar", "Contraturno", "Hort", "Périscolaire", "Ekstra sekolah", "Bán trú")
k("sample_math", "Math Academy", "수학학원", "算数塾", "數學補習班", "Academia de mates", "Curso de matemática", "Mathe-Nachhilfe", "Cours de maths", "Bimbel Matematika", "Học thêm Toán")
k("sample_online", "Online English", "화상영어", "オンライン英会話", "線上英文", "Inglés en línea", "Inglês online", "Online-Englisch", "Anglais en ligne", "Inggris online", "Tiếng Anh online")
k("sample_language", "Language Class", "국어·논술", "国語教室", "國語寫作", "Clase de lengua", "Aula de língua", "Sprachkurs", "Cours de français", "Kelas bahasa", "Lớp Văn")
k("sample_piano", "Piano", "피아노", "ピアノ", "鋼琴", "Piano", "Piano", "Klavier", "Piano", "Piano", "Piano")
k("sample_swim", "Swimming", "수영", "水泳", "游泳", "Natación", "Natação", "Schwimmen", "Natation", "Renang", "Bơi lội")
k("sample_taekwondo", "Taekwondo", "태권도", "テコンドー", "跆拳道", "Taekwondo", "Taekwondo", "Taekwondo", "Taekwondo", "Taekwondo", "Taekwondo")
k("sample_care", "Daycare", "돌봄", "預かり", "托育", "Cuidado", "Creche", "Betreuung", "Garde", "Penitipan", "Trông trẻ")

k("editor_title_add", "Add event", "일정 추가", "予定を追加", "新增行程", "Añadir evento", "Adicionar evento", "Termin hinzufügen", "Ajouter un événement", "Tambah jadwal", "Thêm lịch")
k("editor_title_edit", "Edit event", "일정 수정", "予定を編集", "編輯行程", "Editar evento", "Editar evento", "Termin bearbeiten", "Modifier l’événement", "Ubah jadwal", "Sửa lịch")
k("field_title", "Event name", "일정명", "予定名", "行程名稱", "Nombre del evento", "Nome do evento", "Name des Termins", "Nom de l’événement", "Nama jadwal", "Tên lịch")
k("field_title_hint", "e.g. Math Academy", "예: 수학학원", "例：算数塾", "例：數學補習班", "Ej.: Academia de mates", "Ex.: Curso de matemática", "z. B. Mathe-Nachhilfe", "Ex. : Cours de maths", "Contoh: Bimbel Matematika", "VD: Học thêm Toán")
k("field_child", "Child", "아이", "お子さん", "孩子", "Niño", "Criança", "Kind", "Enfant", "Anak", "Bé")
k("field_category", "Category", "카테고리", "カテゴリ", "分類", "Categoría", "Categoria", "Kategorie", "Catégorie", "Kategori", "Nhóm")
k("field_repeat", "Repeat", "반복", "繰り返し", "重複", "Repetir", "Repetir", "Wiederholen", "Répéter", "Ulangi", "Lặp lại")
k("repeat_weekly", "Every week", "매주 반복", "毎週", "每週重複", "Cada semana", "Toda semana", "Jede Woche", "Chaque semaine", "Setiap minggu", "Hằng tuần")
k("repeat_once", "One date only", "특정 날짜만", "この日だけ", "只此一天", "Solo una fecha", "Só uma data", "Nur ein Datum", "Une seule date", "Satu tanggal", "Chỉ một ngày")
k("field_weekdays", "Days", "요일", "曜日", "星期", "Días", "Dias", "Wochentage", "Jours", "Hari", "Thứ")
k("field_date", "Date", "날짜", "日付", "日期", "Fecha", "Data", "Datum", "Date", "Tanggal", "Ngày")
k("field_start", "Start", "시작", "開始", "開始", "Inicio", "Início", "Beginn", "Début", "Mulai", "Bắt đầu")
k("field_end", "End", "종료", "終了", "結束", "Fin", "Fim", "Ende", "Fin", "Selesai", "Kết thúc")
k("field_pickup", "Shuttle pickup (optional)", "승차 시간 (선택)", "乗車時間（任意）", "上車時間（選填）", "Subida (opcional)", "Embarque (opcional)", "Abholung (optional)", "Montée (facultatif)", "Waktu antar (opsional)", "Giờ đón (tùy chọn)")
k("field_dropoff", "Shuttle drop-off (optional)", "하차 시간 (선택)", "降車時間（任意）", "下車時間（選填）", "Bajada (opcional)", "Desembarque (opcional)", "Bringen (optional)", "Descente (facultatif)", "Waktu jemput (opsional)", "Giờ trả (tùy chọn)")
k("value_none", "None", "없음", "なし", "無", "Ninguna", "Nenhum", "Keine", "Aucune", "Tidak ada", "Không")
k("field_memo", "Memo (optional)", "메모 (선택)", "メモ（任意）", "備註（選填）", "Nota (opcional)", "Nota (opcional)", "Notiz (optional)", "Note (facultatif)", "Catatan (opsional)", "Ghi chú (tùy chọn)")
k("field_memo_hint", "e.g. Bring a water bottle", "예: 물통 챙기기", "例：水筒を持たせる", "例：記得帶水壺", "Ej.: Llevar botella de agua", "Ex.: Levar garrafinha", "z. B. Trinkflasche mitgeben", "Ex. : Prendre une gourde", "Contoh: Bawa botol minum", "VD: Mang theo bình nước")
k("btn_save", "Save", "저장", "保存", "儲存", "Guardar", "Salvar", "Speichern", "Enregistrer", "Simpan", "Lưu")
k("btn_cancel", "Cancel", "취소", "キャンセル", "取消", "Cancelar", "Cancelar", "Abbrechen", "Annuler", "Batal", "Hủy")
k("btn_delete", "Delete", "삭제", "削除", "刪除", "Eliminar", "Excluir", "Löschen", "Supprimer", "Hapus", "Xóa")
k("btn_ok", "OK", "확인", "OK", "確定", "Aceptar", "OK", "OK", "OK", "Oke", "OK")
k("btn_close", "Close", "닫기", "閉じる", "關閉", "Cerrar", "Fechar", "Schließen", "Fermer", "Tutup", "Đóng")
k("btn_change", "Change", "변경", "変更", "變更", "Cambiar", "Alterar", "Ändern", "Modifier", "Ubah", "Đổi")
k("btn_reset", "Reset", "초기화", "リセット", "重設", "Restablecer", "Redefinir", "Zurücksetzen", "Réinitialiser", "Atur ulang", "Đặt lại")
k("btn_default", "Default", "기본값", "初期値", "預設", "Predeterminado", "Padrão", "Standard", "Par défaut", "Bawaan", "Mặc định")
k("toast_event_added", "Event added", "일정을 추가했어요", "予定を追加しました", "已新增行程", "Evento añadido", "Evento adicionado", "Termin hinzugefügt", "Événement ajouté", "Jadwal ditambahkan", "Đã thêm lịch")
k("toast_event_updated", "Event updated", "일정을 수정했어요", "予定を更新しました", "已更新行程", "Evento actualizado", "Evento atualizado", "Termin aktualisiert", "Événement modifié", "Jadwal diperbarui", "Đã cập nhật lịch")
k("toast_event_deleted", "Event deleted", "일정을 삭제했어요", "予定を削除しました", "已刪除行程", "Evento eliminado", "Evento excluído", "Termin gelöscht", "Événement supprimé", "Jadwal dihapus", "Đã xóa lịch")
k("err_title_required", "Please enter an event name", "일정명을 입력해 주세요", "予定名を入力してください", "請輸入行程名稱", "Escribe un nombre para el evento", "Digite um nome para o evento", "Bitte einen Namen eingeben", "Veuillez saisir un nom", "Masukkan nama jadwal", "Vui lòng nhập tên lịch")
k("err_time_order", "End time must be after the start time", "종료 시간은 시작 시간보다 늦어야 해요", "終了時間は開始時間より後にしてください", "結束時間必須晚於開始時間", "La hora de fin debe ser posterior a la de inicio", "O horário de término deve ser depois do início", "Die Endzeit muss nach der Startzeit liegen", "L’heure de fin doit être après le début", "Waktu selesai harus setelah waktu mulai", "Giờ kết thúc phải sau giờ bắt đầu")
k("err_no_weekday", "Pick at least one day", "요일을 하나 이상 선택해 주세요", "曜日を1つ以上選んでください", "請至少選擇一天", "Elige al menos un día", "Escolha pelo menos um dia", "Bitte mindestens einen Tag wählen", "Choisissez au moins un jour", "Pilih minimal satu hari", "Chọn ít nhất một ngày")
k("dialog_delete_event_title", "Delete event", "일정 삭제", "予定を削除", "刪除行程", "Eliminar evento", "Excluir evento", "Termin löschen", "Supprimer l’événement", "Hapus jadwal", "Xóa lịch")
k("dialog_delete_event_msg", "Delete \"%1$s\"?", "\"%1$s\" 일정을 삭제할까요?", "「%1$s」を削除しますか？", "要刪除「%1$s」嗎？", "¿Eliminar \"%1$s\"?", "Excluir \"%1$s\"?", "\"%1$s\" löschen?", "Supprimer « %1$s » ?", "Hapus \"%1$s\"?", "Xóa \"%1$s\"?")

k("settings_subtitle", "Manage kids, hours, categories and data", "아이·시간 범위·카테고리·데이터 관리", "お子さん・時間帯・カテゴリ・データ管理", "管理孩子、時間範圍、分類與資料",
  "Gestiona niños, horario, categorías y datos", "Gerencie crianças, horário, categorias e dados", "Kinder, Zeiten, Kategorien und Daten verwalten", "Gérez enfants, horaires, catégories et données", "Kelola anak, jam, kategori, dan data", "Quản lý bé, khung giờ, nhóm và dữ liệu")
k("section_kids", "Children", "아이 관리", "お子さんの管理", "孩子管理", "Niños", "Crianças", "Kinder", "Enfants", "Anak", "Quản lý bé")
k("kids_hint", "Add up to 4 children. You can change each child’s name and color.", "아이는 최대 4명까지 추가할 수 있고, 이름과 색상을 바꿀 수 있어요.", "お子さんは4人まで追加でき、名前と色を変更できます。", "最多可新增 4 位孩子，並可變更名字與顏色。", "Puedes añadir hasta 4 niños y cambiar su nombre y color.", "Adicione até 4 crianças e mude o nome e a cor de cada uma.", "Bis zu 4 Kinder hinzufügen; Name und Farbe sind änderbar.", "Ajoutez jusqu’à 4 enfants et changez leur nom et leur couleur.", "Tambahkan hingga 4 anak dan ubah nama serta warnanya.", "Thêm tối đa 4 bé, đổi được tên và màu của từng bé.")
k("btn_add_child", "+ Add child", "+ 아이 추가", "＋ お子さんを追加", "＋ 新增孩子", "+ Añadir niño", "+ Adicionar criança", "+ Kind hinzufügen", "+ Ajouter un enfant", "+ Tambah anak", "+ Thêm bé")
k("child_rename", "Name", "이름", "名前", "名字", "Nombre", "Nome", "Name", "Nom", "Nama", "Tên")
k("child_color", "Color", "색상", "色", "顏色", "Color", "Cor", "Farbe", "Couleur", "Warna", "Màu")
k("dialog_rename_child_title", "Child’s name", "아이 이름", "お子さんの名前", "孩子名字", "Nombre del niño", "Nome da criança", "Name des Kindes", "Nom de l’enfant", "Nama anak", "Tên của bé")
k("hint_name", "Enter a name", "이름을 입력하세요", "名前を入力", "請輸入名字", "Escribe un nombre", "Digite um nome", "Namen eingeben", "Saisissez un nom", "Masukkan nama", "Nhập tên")
k("dialog_rename_cat_title", "Category name", "카테고리 이름", "カテゴリ名", "分類名稱", "Nombre de la categoría", "Nome da categoria", "Kategoriename", "Nom de la catégorie", "Nama kategori", "Tên nhóm")
k("dialog_delete_child_title", "Delete child", "아이 삭제", "お子さんを削除", "刪除孩子", "Eliminar niño", "Excluir criança", "Kind löschen", "Supprimer l’enfant", "Hapus anak", "Xóa bé")
k("dialog_delete_child_msg", "Delete %1$s? Events for this child will also be deleted.", "%1$s을(를) 삭제할까요? 이 아이의 일정도 함께 삭제돼요.", "%1$sを削除しますか？このお子さんの予定も削除されます。", "要刪除 %1$s 嗎？這位孩子的行程也會一併刪除。", "¿Eliminar a %1$s? También se eliminarán sus eventos.", "Excluir %1$s? Os eventos desta criança também serão excluídos.", "%1$s löschen? Die Termine dieses Kindes werden ebenfalls gelöscht.", "Supprimer %1$s ? Ses événements seront aussi supprimés.", "Hapus %1$s? Jadwal anak ini juga akan dihapus.", "Xóa %1$s? Các lịch của bé này cũng sẽ bị xóa.")
k("toast_max_children", "You can add up to 4 children", "아이는 최대 4명까지 추가할 수 있어요", "お子さんは4人まで追加できます", "最多只能新增 4 位孩子", "Puedes añadir hasta 4 niños", "Você pode adicionar até 4 crianças", "Bis zu 4 Kinder möglich", "Vous pouvez ajouter jusqu’à 4 enfants", "Maksimal 4 anak", "Chỉ có thể thêm tối đa 4 bé")
k("toast_min_children", "At least one child is needed", "아이는 최소 1명 이상 있어야 해요", "お子さんは1人以上必要です", "至少需要一位孩子", "Se necesita al menos un niño", "É preciso pelo menos uma criança", "Mindestens ein Kind ist nötig", "Il faut au moins un enfant", "Minimal satu anak diperlukan", "Cần ít nhất một bé")
k("toast_child_added", "Child added", "아이를 추가했어요", "お子さんを追加しました", "已新增孩子", "Niño añadido", "Criança adicionada", "Kind hinzugefügt", "Enfant ajouté", "Anak ditambahkan", "Đã thêm bé")
k("toast_child_renamed", "Name changed", "이름을 바꿨어요", "名前を変更しました", "已變更名字", "Nombre cambiado", "Nome alterado", "Name geändert", "Nom modifié", "Nama diubah", "Đã đổi tên")
k("toast_child_deleted", "Child deleted", "아이를 삭제했어요", "お子さんを削除しました", "已刪除孩子", "Niño eliminado", "Criança excluída", "Kind gelöscht", "Enfant supprimé", "Anak dihapus", "Đã xóa bé")
k("section_display", "Display hours", "시간표 표시 범위", "表示する時間帯", "顯示時間範圍", "Horario visible", "Faixa de horário", "Angezeigter Zeitraum", "Plage horaire affichée", "Rentang jam tampil", "Khung giờ hiển thị")
k("display_hours_hint", "The timetable shows only this time range (30-minute steps).", "시간표에는 이 시간 범위만 표시돼요 (30분 단위).", "時間割にはこの時間帯だけ表示されます（30分単位）。", "時間表只顯示這個時間範圍（以 30 分鐘為單位）。", "El horario solo muestra este rango (pasos de 30 minutos).", "A agenda mostra apenas este intervalo (de 30 em 30 minutos).", "Der Stundenplan zeigt nur diesen Zeitraum (30-Minuten-Schritte).", "L’emploi du temps n’affiche que cette plage (par pas de 30 minutes).", "Jadwal hanya menampilkan rentang ini (per 30 menit).", "Thời khóa biểu chỉ hiển thị khung giờ này (bước 30 phút).")
k("display_start", "Start time", "시작 시각", "開始時刻", "開始時間", "Hora de inicio", "Hora de início", "Startzeit", "Heure de début", "Jam mulai", "Giờ bắt đầu")
k("display_end", "End time", "종료 시각", "終了時刻", "結束時間", "Hora de fin", "Hora de término", "Endzeit", "Heure de fin", "Jam selesai", "Giờ kết thúc")
k("err_time_range", "End time must be at least 2 hours after the start time", "종료 시각은 시작 시각보다 2시간 이상 늦어야 해요", "終了時刻は開始時刻の2時間以上後にしてください", "結束時間必須比開始時間晚至少 2 小時", "La hora de fin debe ser al menos 2 horas después del inicio", "O término deve ser pelo menos 2 horas após o início", "Die Endzeit muss mindestens 2 Stunden nach der Startzeit liegen", "L’heure de fin doit être au moins 2 heures après le début", "Jam selesai minimal 2 jam setelah jam mulai", "Giờ kết thúc phải sau giờ bắt đầu ít nhất 2 giờ")
k("toast_display_changed", "Display hours changed", "표시 범위를 바꿨어요", "表示時間帯を変更しました", "已變更顯示範圍", "Horario visible cambiado", "Faixa de horário alterada", "Zeitraum geändert", "Plage horaire modifiée", "Rentang jam diubah", "Đã đổi khung giờ")
k("section_weekend", "Weekends", "주말 표시", "週末の表示", "顯示週末", "Fines de semana", "Fins de semana", "Wochenenden", "Week-ends", "Akhir pekan", "Cuối tuần")
k("show_weekend_label", "Show Sat·Sun", "토·일 표시", "土・日を表示", "顯示週六·日", "Mostrar sáb·dom", "Mostrar sáb·dom", "Sa·So anzeigen", "Afficher sam·dim", "Tampilkan Sab·Min", "Hiện T7·CN")
k("show_weekend_hint", "When off, the Sat·Sun tab and Saturday·Sunday columns in All are hidden.", "끄면 상단 토·일 탭과 전체 탭에서 토·일이 숨겨집니다.", "オフにすると、上部の土・日タブと全体タブから土・日が隠れます。", "關閉後，上方的週六·日分頁與全部中的週六、週日會隱藏。", "Si se desactiva, se ocultan la pestaña Sáb·Dom y las columnas de sábado y domingo en Todo.", "Se desligado, a aba Sáb·Dom e as colunas de sábado e domingo em Tudo ficam ocultas.", "Wenn aus, werden der Sa·So-Tab und die Spalten Samstag und Sonntag in Alle ausgeblendet.", "Si désactivé, l’onglet Sam·Dim et les colonnes samedi et dimanche dans Tout sont masquées.", "Jika dimatikan, tab Sab·Min serta kolom Sabtu dan Minggu di Semua disembunyikan.", "Khi tắt, tab T7·CN và cột Thứ Bảy, Chủ Nhật trong Tất cả sẽ bị ẩn.")
k("toast_weekend_hidden", "Weekends hidden", "토·일을 숨겼어요", "土・日を非表示にしました", "已隱藏週六·日", "Fines de semana ocultos", "Fins de semana ocultos", "Wochenenden ausgeblendet", "Week-ends masqués", "Akhir pekan disembunyikan", "Đã ẩn cuối tuần")
k("toast_weekend_shown", "Weekends shown", "토·일을 표시해요", "土・日を表示します", "已顯示週六·日", "Fines de semana visibles", "Fins de semana exibidos", "Wochenenden eingeblendet", "Week-ends affichés", "Akhir pekan ditampilkan", "Đã hiện cuối tuần")
k("section_categories", "Categories", "카테고리", "カテゴリ", "分類", "Categorías", "Categorias", "Kategorien", "Catégories", "Kategori", "Nhóm")
k("categories_hint", "Rename the default categories or add your own. Categories you add can be deleted.", "기본 카테고리 이름을 바꾸거나 새 카테고리를 추가할 수 있어요. 추가한 카테고리는 삭제할 수 있어요.", "基本カテゴリの名前を変えたり、新しいカテゴリを追加できます。追加したカテゴリは削除できます。", "可以更改預設分類名稱或新增分類。新增的分類可以刪除。", "Cambia el nombre de las categorías predeterminadas o añade las tuyas. Las que añadas se pueden eliminar.", "Renomeie as categorias padrão ou adicione as suas. As categorias adicionadas podem ser excluídas.", "Standardkategorien umbenennen oder eigene hinzufügen. Hinzugefügte Kategorien lassen sich löschen.", "Renommez les catégories par défaut ou ajoutez les vôtres. Celles que vous ajoutez peuvent être supprimées.", "Ubah nama kategori bawaan atau tambah kategori sendiri. Kategori yang ditambahkan bisa dihapus.", "Đổi tên nhóm mặc định hoặc thêm nhóm riêng. Nhóm tự thêm có thể xóa.")
k("toast_category_renamed", "Category name changed", "카테고리 이름을 바꿨어요", "カテゴリ名を変更しました", "已變更分類名稱", "Categoría renombrada", "Nome da categoria alterado", "Kategorie umbenannt", "Catégorie renommée", "Nama kategori diubah", "Đã đổi tên nhóm")

k("btn_add_category", "+ Add", "+ 추가", "+ 追加", "+ 新增", "+ Añadir", "+ Adicionar", "+ Hinzufügen", "+ Ajouter", "+ Tambah", "+ Thêm")
k("btn_add_category_full", "+ Add category", "+ 카테고리 추가", "+ カテゴリを追加", "+ 新增分類", "+ Añadir categoría", "+ Adicionar categoria", "+ Kategorie hinzufügen", "+ Ajouter une catégorie", "+ Tambah kategori", "+ Thêm nhóm")
k("dialog_add_category_title", "New category", "새 카테고리", "新しいカテゴリ", "新增分類", "Nueva categoría", "Nova categoria", "Neue Kategorie", "Nouvelle catégorie", "Kategori baru", "Nhóm mới")
k("cat_name_hint", "e.g. Piano", "예: 피아노", "例：ピアノ", "例：鋼琴", "Ej.: Piano", "Ex.: Piano", "z. B. Klavier", "Ex. : Piano", "Contoh: Piano", "VD: Piano")
k("err_category_required", "Please enter a category name", "카테고리 이름을 입력해 주세요", "カテゴリ名を入力してください", "請輸入分類名稱", "Introduce el nombre de la categoría", "Digite o nome da categoria", "Bitte einen Kategorienamen eingeben", "Veuillez saisir un nom de catégorie", "Masukkan nama kategori", "Vui lòng nhập tên nhóm")
k("err_category_duplicate", "A category with this name already exists", "이미 있는 카테고리 이름이에요", "同じ名前のカテゴリがすでにあります", "已經有相同的分類名稱", "Ya existe una categoría con ese nombre", "Já existe uma categoria com esse nome", "Eine Kategorie mit diesem Namen gibt es schon", "Une catégorie porte déjà ce nom", "Kategori dengan nama ini sudah ada", "Đã có nhóm trùng tên này")
k("err_category_limit", "You can add up to %1$d categories", "카테고리는 최대 %1$d개까지 추가할 수 있어요", "カテゴリは最大%1$d個まで追加できます", "最多可以新增 %1$d 個分類", "Puedes añadir hasta %1$d categorías", "Você pode adicionar até %1$d categorias", "Du kannst bis zu %1$d Kategorien hinzufügen", "Vous pouvez ajouter jusqu’à %1$d catégories", "Kamu bisa menambah hingga %1$d kategori", "Bạn có thể thêm tối đa %1$d nhóm")
k("toast_category_added", "Category added", "카테고리를 추가했어요", "カテゴリを追加しました", "已新增分類", "Categoría añadida", "Categoria adicionada", "Kategorie hinzugefügt", "Catégorie ajoutée", "Kategori ditambahkan", "Đã thêm nhóm")
k("toast_category_deleted", "Category deleted", "카테고리를 삭제했어요", "カテゴリを削除しました", "已刪除分類", "Categoría eliminada", "Categoria excluída", "Kategorie gelöscht", "Catégorie supprimée", "Kategori dihapus", "Đã xóa nhóm")
k("dialog_delete_category_title", "Delete category", "카테고리 삭제", "カテゴリを削除", "刪除分類", "Eliminar categoría", "Excluir categoria", "Kategorie löschen", "Supprimer la catégorie", "Hapus kategori", "Xóa nhóm")
k("dialog_delete_category_msg", "Delete the %1$s category? Its events will move to %2$s.", "%1$s 카테고리를 삭제할까요? 이 카테고리의 일정은 %2$s(으)로 옮겨요.", "カテゴリ「%1$s」を削除しますか？このカテゴリの予定は%2$sに移動します。", "要刪除「%1$s」分類嗎？此分類的行程會移到%2$s。", "¿Eliminar la categoría %1$s? Sus eventos pasarán a %2$s.", "Excluir a categoria %1$s? Os eventos dela serão movidos para %2$s.", "Kategorie %1$s löschen? Ihre Termine wandern zu %2$s.", "Supprimer la catégorie %1$s ? Ses événements passeront dans %2$s.", "Hapus kategori %1$s? Jadwalnya akan dipindah ke %2$s.", "Xóa nhóm %1$s? Các lịch trong nhóm này sẽ chuyển sang %2$s.")
k("section_language", "Language", "앱 언어", "言語", "語言", "Idioma", "Idioma", "Sprache", "Langue", "Bahasa", "Ngôn ngữ")
k("language_label", "App language", "앱 언어", "アプリの言語", "應用程式語言", "Idioma de la app", "Idioma do app", "App-Sprache", "Langue de l’app", "Bahasa aplikasi", "Ngôn ngữ ứng dụng")
k("language_system", "System default", "시스템 기본", "システムのデフォルト", "系統預設", "Predeterminado del sistema", "Padrão do sistema", "Systemstandard", "Par défaut du système", "Bawaan sistem", "Theo hệ thống")
k("dialog_language_title", "App language", "앱 언어", "アプリの言語", "應用程式語言", "Idioma de la app", "Idioma do app", "App-Sprache", "Langue de l’app", "Bahasa aplikasi", "Ngôn ngữ ứng dụng")
k("section_data", "Data", "데이터", "データ", "資料", "Datos", "Dados", "Daten", "Données", "Data", "Dữ liệu")
k("reseed_title", "Reload sample data", "샘플 데이터 다시 채우기", "サンプルデータを入れ直す", "重新載入範例資料", "Cargar de nuevo los datos de ejemplo", "Recarregar dados de exemplo", "Beispieldaten neu laden", "Recharger les données d’exemple", "Muat ulang data contoh", "Tải lại dữ liệu mẫu")
k("reseed_sub", "Replace the schedule with sample events for 2 children.", "두 아이의 예시 일정으로 바꿔요.", "2人の子どものサンプル予定に置き換えます。", "以兩位孩子的範例行程取代目前的時間表。", "Sustituye el horario por eventos de ejemplo para 2 niños.", "Substitui a agenda por eventos de exemplo para 2 crianças.", "Ersetzt den Plan durch Beispieltermine für 2 Kinder.", "Remplace l’emploi du temps par des événements d’exemple pour 2 enfants.", "Ganti jadwal dengan contoh untuk 2 anak.", "Thay lịch bằng các mục mẫu cho 2 bé.")
k("reset_title", "Reset all data", "데이터 초기화", "すべてのデータを初期化", "重設所有資料", "Restablecer todos los datos", "Redefinir todos os dados", "Alle Daten zurücksetzen", "Réinitialiser toutes les données", "Atur ulang semua data", "Đặt lại toàn bộ dữ liệu")
k("reset_sub", "Delete all events and settings on this device.", "이 기기의 모든 일정과 설정을 삭제해요.", "この端末の予定と設定をすべて削除します。", "刪除這部裝置上的所有行程與設定。", "Elimina todos los eventos y ajustes de este dispositivo.", "Exclui todos os eventos e configurações deste aparelho.", "Löscht alle Termine und Einstellungen auf diesem Gerät.", "Supprime tous les événements et réglages de cet appareil.", "Hapus semua jadwal dan pengaturan di perangkat ini.", "Xóa toàn bộ lịch và cài đặt trên máy này.")
k("dialog_reseed_title", "Reload sample data", "샘플 데이터 다시 채우기", "サンプルデータを入れ直す", "重新載入範例資料", "Cargar datos de ejemplo", "Recarregar dados de exemplo", "Beispieldaten laden", "Recharger les exemples", "Muat ulang data contoh", "Tải lại dữ liệu mẫu")
k("dialog_reseed_msg", "Current events will be replaced with sample data. Continue?", "지금 일정이 샘플 데이터로 바뀌어요. 계속할까요?", "今の予定はサンプルデータに置き換わります。続けますか？", "目前的行程將被範例資料取代，要繼續嗎？", "Los eventos actuales se sustituirán por datos de ejemplo. ¿Continuar?", "Os eventos atuais serão substituídos pelos dados de exemplo. Continuar?", "Aktuelle Termine werden durch Beispieldaten ersetzt. Fortfahren?", "Les événements actuels seront remplacés par les exemples. Continuer ?", "Jadwal saat ini akan diganti data contoh. Lanjutkan?", "Lịch hiện tại sẽ được thay bằng dữ liệu mẫu. Tiếp tục?")
k("dialog_reset_title", "Reset all data", "데이터 초기화", "すべてのデータを初期化", "重設所有資料", "Restablecer todos los datos", "Redefinir todos os dados", "Alle Daten zurücksetzen", "Réinitialiser toutes les données", "Atur ulang semua data", "Đặt lại toàn bộ dữ liệu")
k("dialog_reset_msg", "All events, children and settings on this device will be deleted. This can’t be undone.", "이 기기의 모든 일정·아이·설정이 삭제돼요. 되돌릴 수 없어요.", "この端末の予定・お子さん・設定がすべて削除されます。元に戻せません。", "這部裝置上的所有行程、孩子與設定都會被刪除，且無法復原。", "Se eliminarán todos los eventos, niños y ajustes de este dispositivo. No se puede deshacer.", "Todos os eventos, crianças e configurações deste aparelho serão excluídos. Não dá para desfazer.", "Alle Termine, Kinder und Einstellungen auf diesem Gerät werden gelöscht. Das kann nicht rückgängig gemacht werden.", "Tous les événements, enfants et réglages de cet appareil seront supprimés. Action irréversible.", "Semua jadwal, anak, dan pengaturan di perangkat ini akan dihapus. Tidak bisa dibatalkan.", "Toàn bộ lịch, bé và cài đặt trên máy này sẽ bị xóa. Không thể hoàn tác.")
k("toast_reset_done", "All data reset", "데이터를 초기화했어요", "すべて初期化しました", "已重設所有資料", "Datos restablecidos", "Dados redefinidos", "Daten zurückgesetzt", "Données réinitialisées", "Data diatur ulang", "Đã đặt lại dữ liệu")
k("toast_reseed_done", "Sample data loaded", "샘플 데이터를 채웠어요", "サンプルデータを入れました", "已載入範例資料", "Datos de ejemplo cargados", "Dados de exemplo carregados", "Beispieldaten geladen", "Données d’exemple chargées", "Data contoh dimuat", "Đã tải dữ liệu mẫu")
k("section_info", "Info", "정보", "情報", "資訊", "Información", "Informações", "Info", "Infos", "Informasi", "Thông tin")
k("privacy_policy", "Privacy Policy", "개인정보처리방침", "プライバシーポリシー", "隱私權政策", "Política de privacidad", "Política de privacidade", "Datenschutzerklärung", "Politique de confidentialité", "Kebijakan privasi", "Chính sách quyền riêng tư")
k("app_version", "App version", "앱 버전", "アプリのバージョン", "應用程式版本", "Versión de la app", "Versão do app", "App-Version", "Version de l’app", "Versi aplikasi", "Phiên bản ứng dụng")
k("local_only_notice", "All schedules are stored only on this device and are never sent to a server.", "모든 일정은 이 기기에만 저장되며 외부 서버로 전송되지 않아요.", "すべての予定はこの端末にのみ保存され、サーバーには送信されません。", "所有行程只儲存在這部裝置，不會傳送到伺服器。", "Todos los horarios se guardan solo en este dispositivo y nunca se envían a un servidor.", "Todas as agendas ficam salvas só neste aparelho e nunca são enviadas a um servidor.", "Alle Termine werden nur auf diesem Gerät gespeichert und nie an einen Server gesendet.", "Tous les emplois du temps sont stockés uniquement sur cet appareil et jamais envoyés à un serveur.", "Semua jadwal hanya tersimpan di perangkat ini dan tidak pernah dikirim ke server.", "Mọi lịch chỉ lưu trên máy này và không bao giờ gửi lên máy chủ.")
k("admob_notice", "Ads at the bottom are served by Google AdMob, and your advertising ID may be used for ad personalization.", "하단 광고는 Google AdMob이 게재하며, 광고 맞춤설정에 광고 ID가 사용될 수 있습니다.", "画面下部の広告はGoogle AdMobが配信し、広告のパーソナライズに広告IDが使用される場合があります。", "底部廣告由 Google AdMob 刊登，廣告個人化可能會使用廣告 ID。", "Los anuncios de la parte inferior los muestra Google AdMob y tu ID de publicidad puede usarse para personalizarlos.", "Os anúncios na parte inferior são exibidos pelo Google AdMob e seu ID de publicidade pode ser usado para personalização.", "Die Anzeigen unten werden von Google AdMob geschaltet; deine Werbe-ID kann für die Personalisierung verwendet werden.", "Les publicités en bas sont diffusées par Google AdMob et votre identifiant publicitaire peut servir à la personnalisation.", "Iklan di bagian bawah ditayangkan oleh Google AdMob dan ID iklan Anda dapat digunakan untuk personalisasi iklan.", "Quảng cáo ở cuối do Google AdMob hiển thị và ID quảng cáo của bạn có thể được dùng để cá nhân hóa quảng cáo.")
k("toast_cant_open_browser", "Couldn’t open the browser", "브라우저를 열 수 없어요", "ブラウザを開けませんでした", "無法開啟瀏覽器", "No se pudo abrir el navegador", "Não foi possível abrir o navegador", "Browser konnte nicht geöffnet werden", "Impossible d’ouvrir le navigateur", "Tidak bisa membuka browser", "Không thể mở trình duyệt")

k("share_dialog_title", "Share timetable", "시간표 공유", "時間割を共有", "分享時間表", "Compartir horario", "Compartilhar agenda", "Stundenplan teilen", "Partager l’emploi du temps", "Bagikan jadwal", "Chia sẻ thời khóa biểu")
k("share_preview_desc", "Timetable preview", "시간표 미리보기", "時間割プレビュー", "時間表預覽", "Vista previa del horario", "Prévia da agenda", "Vorschau des Stundenplans", "Aperçu de l’emploi du temps", "Pratinjau jadwal", "Xem trước thời khóa biểu")
k("share_action", "Share", "공유하기", "共有する", "分享", "Compartir", "Compartilhar", "Teilen", "Partager", "Bagikan", "Chia sẻ")
k("share_save", "Save image", "이미지로 저장", "画像として保存", "儲存圖片", "Guardar imagen", "Salvar imagem", "Bild speichern", "Enregistrer l’image", "Simpan gambar", "Lưu ảnh")
k("toast_image_saved", "Image saved to Pictures", "갤러리(Pictures)에 저장했어요", "Picturesに保存しました", "已儲存到圖片（Pictures）", "Imagen guardada en Imágenes", "Imagem salva em Imagens", "Bild in Bilder gespeichert", "Image enregistrée dans Images", "Gambar disimpan ke Gambar", "Đã lưu ảnh vào Thư viện ảnh")
k("toast_image_save_failed", "Couldn’t save the image", "이미지를 저장하지 못했어요", "画像を保存できませんでした", "無法儲存圖片", "No se pudo guardar la imagen", "Não foi possível salvar a imagem", "Bild konnte nicht gespeichert werden", "Impossible d’enregistrer l’image", "Tidak bisa menyimpan gambar", "Không thể lưu ảnh")
k("toast_share_failed", "Couldn’t share the image", "이미지를 공유하지 못했어요", "画像を共有できませんでした", "無法分享圖片", "No se pudo compartir la imagen", "Não foi possível compartilhar a imagem", "Bild konnte nicht geteilt werden", "Impossible de partager l’image", "Tidak bisa membagikan gambar", "Không thể chia sẻ ảnh")
k("share_chooser_title", "Share timetable", "시간표 공유", "時間割を共有", "分享時間表", "Compartir horario", "Compartilhar agenda", "Stundenplan teilen", "Partager l’emploi du temps", "Bagikan jadwal", "Chia sẻ thời khóa biểu")
k("share_file_subject", "Kids schedule", "아이 시간표", "子どもの時間割", "孩子時間表", "Horario de los niños", "Agenda das crianças", "Kinder-Stundenplan", "Emploi du temps des enfants", "Jadwal anak", "Thời khóa biểu của bé")

# 기본 아이 이름 (1~4번째)
CHILD_NAMES = {
    0: ["Kid 1", "Kid 2", "Kid 3", "Kid 4"],
    1: ["첫째", "둘째", "셋째", "넷째"],
    2: ["1番目", "2番目", "3番目", "4番目"],
    3: ["孩子1", "孩子2", "孩子3", "孩子4"],
    4: ["Niño 1", "Niño 2", "Niño 3", "Niño 4"],
    5: ["Criança 1", "Criança 2", "Criança 3", "Criança 4"],
    6: ["Kind 1", "Kind 2", "Kind 3", "Kind 4"],
    7: ["Enfant 1", "Enfant 2", "Enfant 3", "Enfant 4"],
    8: ["Anak 1", "Anak 2", "Anak 3", "Anak 4"],
    9: ["Bé 1", "Bé 2", "Bé 3", "Bé 4"],
}


def esc(s: str) -> str:
    return (s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
             .replace('"', '\\"'))


def write_locale(dirname: str, idx: int):
    lines = []
    is_en = idx == 0
    lines.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
    lines.append("<!-- %s -->" % ("English (default)" if is_en else dirname))
    lines.append("<resources>")
    if is_en:
        lines.append(f'    <string name="privacy_policy_url" translatable="false">{PRIVACY_URL}</string>')
        lines.append(f'    <string name="admob_banner_unit_id" translatable="false">{ADMOB_BANNER_UNIT_ID}</string>')
        lines.append(f'    <string name="app_version_label" translatable="false">{VERSION_LABEL}</string>')
    for key, tr in S.items():
        lines.append(f'    <string name="{key}">{esc(tr[idx])}</string>')
    # 기본 아이 이름 배열
    lines.append('    <string-array name="default_child_names">')
    for name in CHILD_NAMES[idx]:
        lines.append(f'        <item>{esc(name)}</item>')
    lines.append('    </string-array>')
    lines.append("</resources>")
    lines.append("")
    out_dir = os.path.join(RES, dirname)
    os.makedirs(out_dir, exist_ok=True)
    with open(os.path.join(out_dir, "strings.xml"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines))


def main():
    for dirname, idx in LANGS:
        write_locale(dirname, idx)
    print(f"wrote {len(LANGS)} locales x {len(S)} strings")


if __name__ == "__main__":
    main()
