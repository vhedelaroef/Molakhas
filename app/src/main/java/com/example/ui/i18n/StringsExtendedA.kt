package com.example.ui.i18n

internal fun buildLocalizedUiStrings(
    heroSubtitle: String,
    tabSummarize: String,
    tabVideos: String,
    tabWeb: String,
    tabLibrary: String,
    tabSettings: String,
    languageSectionTitle: String,
    languageHint: String,
    allLanguages: (Int) -> String,
    searchLanguage: String,
    close: String,
    cancel: String,
    clear: String,
    delete: String,
    copy: String,
    copiedOk: String,
    send: String,
    openSite: String,
    selected: String,
    select: String,
    uploadBookTitle: String,
    pickImagesLabel: String,
    pasteTextLabel: String,
    modeSearch: String,
    modeLinks: String,
    webHeader: String,
    webSubtitle: String,
    searchBtn: String,
    tierAcademic: String,
    tierOfficial: String,
    tierReference: String,
    tierTrusted: String,
    tierWeb: String,
    filterAll: (Int) -> String,
    groupedByTrustHint: String,
    libraryTitle: String,
    settingsTitle: String,
    settingsSubtitle: String,
    aiChatTitle: String,
    aiChatFab: String,
    aiChatPlaceholder: String,
    webSearchToggle: String,
    verifiedOnlyToggle: String,
    searchingWebStatus: String,
    clearConversation: String,
    chatThinking: String
): UiStrings = stringsEn.copy(
    common = stringsEn.common.copy(
        heroSubtitle = heroSubtitle,
        close = close,
        cancel = cancel,
        clear = clear,
        delete = delete,
        copy = copy,
        copiedOk = copiedOk,
        send = send,
        openSite = openSite,
        selected = selected,
        select = select,
        tabSummarize = tabSummarize,
        tabVideos = tabVideos,
        tabWeb = tabWeb,
        tabLibrary = tabLibrary,
        tabSettings = tabSettings,
        languageSectionTitle = languageSectionTitle,
        languageHint = languageHint,
        allLanguagesBtn = allLanguages,
        languageSearchPlaceholder = searchLanguage
    ),
    home = stringsEn.home.copy(
        uploadBookTitle = uploadBookTitle,
        pickImagesLabel = pickImagesLabel,
        pasteTextLabel = pasteTextLabel
    ),
    media = stringsEn.media.copy(
        modeSearch = modeSearch,
        modeLinks = modeLinks,
        webHeader = webHeader,
        webSubtitle = webSubtitle,
        searchButton = searchBtn
    ),
    resultLib = stringsEn.resultLib.copy(
        libraryTitle = libraryTitle
    ),
    settings = stringsEn.settings.copy(
        settingsTitle = settingsTitle,
        settingsSubtitle = settingsSubtitle,
        chatThinking = chatThinking
    ),
    research = stringsEn.research.copy(
        tierAcademic = tierAcademic,
        tierOfficial = tierOfficial,
        tierReference = tierReference,
        tierTrusted = tierTrusted,
        tierWeb = tierWeb,
        filterAllLabel = filterAll,
        groupedByTrustHint = groupedByTrustHint
    ),
    aiChat = stringsEn.aiChat.copy(
        assistantTitle = aiChatTitle,
        openAssistantFab = aiChatFab,
        inputPlaceholder = aiChatPlaceholder,
        webSearchToggleLabel = webSearchToggle,
        verifiedOnlyToggle = verifiedOnlyToggle,
        searchingWebStatus = searchingWebStatus,
        clearConversation = clearConversation
    )
)

internal val stringsFa: UiStrings = buildLocalizedUiStrings(
    heroSubtitle = "کتاب‌ها، ویدیوها و وب را سریع و دقیق خلاصه کنید",
    tabSummarize = "خلاصه", tabVideos = "ویدیو", tabWeb = "وب", tabLibrary = "کتابخانه", tabSettings = "تنظیمات",
    languageSectionTitle = "زبان برنامه و خلاصه‌سازی",
    languageHint = "رابط کاربری و خروجی هوش مصنوعی فوراً به زبان انتخابی تغییر می‌کند.",
    allLanguages = { n -> "همه زبان‌ها ($n)" }, searchLanguage = "جستجوی زبان...",
    close = "بستن", cancel = "لغو", clear = "پاک کردن", delete = "حذف", copy = "کپی",
    copiedOk = "در حافظه کپی شد", send = "ارسال", openSite = "باز کردن سایت", selected = "انتخاب‌شده", select = "انتخاب",
    uploadBookTitle = "انتخاب کتاب یا سند", pickImagesLabel = "تصاویر", pasteTextLabel = "چسباندن متن",
    modeSearch = "جستجو", modeLinks = "لینک‌ها", webHeader = "جستجو و تحقیق وب",
    webSubtitle = "منابع بر اساس اعتبار دسته‌بندی می‌شوند", searchBtn = "جستجو",
    tierAcademic = "علمی", tierOfficial = "رسمی", tierReference = "مرجع", tierTrusted = "رسانه معتبر", tierWeb = "وب عمومی",
    filterAll = { n -> "همه ($n)" }, groupedByTrustHint = "نتایج بر اساس میزان اعتبار منابع مرتب شده‌اند",
    libraryTitle = "کتابخانه خلاصه‌ها", settingsTitle = "تنظیمات", settingsSubtitle = "زبان، ظاهر و ارائه‌دهنده هوش مصنوعی",
    aiChatTitle = "گفتگو و جستجوی Gemini AI", aiChatFab = "چت AI", aiChatPlaceholder = "سؤال خود را بپرسید...",
    webSearchToggle = "جستجوی زنده وب", verifiedOnlyToggle = "فقط منابع معتبر",
    searchingWebStatus = "در حال جستجو در منابع معتبر...", clearConversation = "گفتگوی جدید", chatThinking = "در حال پاسخ..."
)

internal val stringsHe: UiStrings = buildLocalizedUiStrings(
    heroSubtitle = "סכם ספרים, סרטונים ודפי אינטרנט במהירות ובדיוק",
    tabSummarize = "סיכום", tabVideos = "וידאו", tabWeb = "אינטרנט", tabLibrary = "ספרייה", tabSettings = "הגדרות",
    languageSectionTitle = "שפת האפליקציה והסיכום",
    languageHint = "הממשק ותוצאות ה-AI יעברו מיד לשפה שנבחרה.",
    allLanguages = { n -> "כל השפות ($n)" }, searchLanguage = "חיפוש שפה...",
    close = "סגירה", cancel = "ביטול", clear = "ניקוי", delete = "מחיקה", copy = "העתקה",
    copiedOk = "הועתק ללוח", send = "שליחה", openSite = "פתח אתר", selected = "נבחר", select = "בחירה",
    uploadBookTitle = "העלאת ספר או מסמך", pickImagesLabel = "תמונות", pasteTextLabel = "הדבקת טקסט",
    modeSearch = "חיפוש", modeLinks = "קישורים", webHeader = "חיפוש ומחקר ברשת",
    webSubtitle = "המקורות מחולקים לפי רמת אמינות", searchBtn = "חפש",
    tierAcademic = "אקדמי", tierOfficial = "רשמי", tierReference = "ייחוס", tierTrusted = "תקשורת אמינה", tierWeb = "רשת כללית",
    filterAll = { n -> "הכל ($n)" }, groupedByTrustHint = "התוצאות מקובצות לפי אמינות המקור",
    libraryTitle = "ספריית הסיכומים", settingsTitle = "הגדרות", settingsSubtitle = "שפה, תצוגה וספק AI",
    aiChatTitle = "צ'אט וחיפוש Gemini AI", aiChatFab = "צ'אט AI", aiChatPlaceholder = "שאל כל שאלה...",
    webSearchToggle = "חיפוש חי ברשת", verifiedOnlyToggle = "מאומתים בלבד",
    searchingWebStatus = "מחפש במקורות אמינים...", clearConversation = "שיחה חדשה", chatThinking = "כותב תשובה..."
)

internal val stringsKo: UiStrings = buildLocalizedUiStrings(
    heroSubtitle = "책, 영상, 웹 문서를 빠르고 정확하게 요약하세요",
    tabSummarize = "요약", tabVideos = "영상", tabWeb = "웹", tabLibrary = "보관함", tabSettings = "설정",
    languageSectionTitle = "앱 및 요약 언어",
    languageHint = "인터페이스와 AI 응답이 선택한 언어로 즉시 바뀝니다.",
    allLanguages = { n -> "전체 ${n}개 언어" }, searchLanguage = "언어 검색...",
    close = "닫기", cancel = "취소", clear = "지우기", delete = "삭제", copy = "복사",
    copiedOk = "클립보드에 복사되었습니다", send = "전송", openSite = "사이트 열기", selected = "선택됨", select = "선택",
    uploadBookTitle = "책 또는 문서 열기", pickImagesLabel = "이미지", pasteTextLabel = "텍스트 붙여넣기",
    modeSearch = "검색", modeLinks = "링크", webHeader = "웹 검색 및 리서치",
    webSubtitle = "신뢰도에 따라 출처가 자동 분류됩니다", searchBtn = "검색",
    tierAcademic = "학술", tierOfficial = "공식", tierReference = "백과·참고", tierTrusted = "신뢰 언론", tierWeb = "일반 웹",
    filterAll = { n -> "전체 ($n)" }, groupedByTrustHint = "출처 신뢰도별로 결과가 그룹화됩니다",
    libraryTitle = "요약 보관함", settingsTitle = "설정", settingsSubtitle = "언어, 화면 및 AI 제공자",
    aiChatTitle = "Gemini AI 채팅 및 검색", aiChatFab = "AI 채팅", aiChatPlaceholder = "무엇이든 물어보세요...",
    webSearchToggle = "실시간 웹 검색", verifiedOnlyToggle = "검증된 출처만",
    searchingWebStatus = "검증된 출처를 검색 중...", clearConversation = "새 대화", chatThinking = "답변 생성 중..."
)

internal val stringsVi: UiStrings = buildLocalizedUiStrings(
    heroSubtitle = "Tóm tắt sách, video và trang web nhanh chóng, chính xác",
    tabSummarize = "Tóm tắt", tabVideos = "Video", tabWeb = "Web", tabLibrary = "Thư viện", tabSettings = "Cài đặt",
    languageSectionTitle = "Ngôn ngữ ứng dụng & tóm tắt",
    languageHint = "Giao diện và phản hồi AI sẽ đổi ngay sang ngôn ngữ bạn chọn.",
    allLanguages = { n -> "Tất cả $n ngôn ngữ" }, searchLanguage = "Tìm ngôn ngữ...",
    close = "Đóng", cancel = "Hủy", clear = "Xóa", delete = "Xóa", copy = "Sao chép",
    copiedOk = "Đã sao chép", send = "Gửi", openSite = "Mở trang", selected = "Đã chọn", select = "Chọn",
    uploadBookTitle = "Chọn sách hoặc tài liệu", pickImagesLabel = "Hình ảnh", pasteTextLabel = "Dán văn bản",
    modeSearch = "Tìm kiếm", modeLinks = "Liên kết", webHeader = "Tìm kiếm & nghiên cứu web",
    webSubtitle = "Nguồn được phân nhóm theo độ tin cậy", searchBtn = "Tìm",
    tierAcademic = "Học thuật", tierOfficial = "Chính thức", tierReference = "Tham khảo", tierTrusted = "Báo chí uy tín", tierWeb = "Web chung",
    filterAll = { n -> "Tất cả ($n)" }, groupedByTrustHint = "Kết quả được nhóm theo độ tin cậy của nguồn",
    libraryTitle = "Thư viện tóm tắt", settingsTitle = "Cài đặt", settingsSubtitle = "Ngôn ngữ, giao diện và AI",
    aiChatTitle = "Trò chuyện & Tìm kiếm Gemini AI", aiChatFab = "Chat AI", aiChatPlaceholder = "Hỏi bất cứ điều gì...",
    webSearchToggle = "Tìm web trực tiếp", verifiedOnlyToggle = "Chỉ nguồn xác thực",
    searchingWebStatus = "Đang tìm nguồn đáng tin cậy...", clearConversation = "Cuộc trò chuyện mới", chatThinking = "Đang trả lời..."
)

internal val stringsTh: UiStrings = buildLocalizedUiStrings(
    heroSubtitle = "สรุปหนังสือ วิดีโอ และเว็บไซต์ได้อย่างรวดเร็วและแม่นยำ",
    tabSummarize = "สรุป", tabVideos = "วิดีโอ", tabWeb = "เว็บ", tabLibrary = "คลัง", tabSettings = "ตั้งค่า",
    languageSectionTitle = "ภาษาของแอปและการสรุป",
    languageHint = "หน้าจอและคำตอบจาก AI จะเปลี่ยนเป็นภาษาที่เลือกทันที",
    allLanguages = { n -> "ทั้งหมด $n ภาษา" }, searchLanguage = "ค้นหาภาษา...",
    close = "ปิด", cancel = "ยกเลิก", clear = "ล้าง", delete = "ลบ", copy = "คัดลอก",
    copiedOk = "คัดลอกแล้ว", send = "ส่ง", openSite = "เปิดเว็บ", selected = "เลือกแล้ว", select = "เลือก",
    uploadBookTitle = "เลือกหนังสือหรือเอกสาร", pickImagesLabel = "รูปภาพ", pasteTextLabel = "วางข้อความ",
    modeSearch = "ค้นหา", modeLinks = "ลิงก์", webHeader = "ค้นหาและวิจัยเว็บ",
    webSubtitle = "จัดกลุ่มแหล่งข้อมูลตามความน่าเชื่อถือ", searchBtn = "ค้นหา",
    tierAcademic = "วิชาการ", tierOfficial = "ทางการ", tierReference = "อ้างอิง", tierTrusted = "สื่อน่าเชื่อถือ", tierWeb = "เว็บทั่วไป",
    filterAll = { n -> "ทั้งหมด ($n)" }, groupedByTrustHint = "ผลลัพธ์จัดกลุ่มตามความน่าเชื่อถือของแหล่งข้อมูล",
    libraryTitle = "คลังสรุป", settingsTitle = "ตั้งค่า", settingsSubtitle = "ภาษา รูปลักษณ์ และผู้ให้บริการ AI",
    aiChatTitle = "แชทและค้นหา Gemini AI", aiChatFab = "แชท AI", aiChatPlaceholder = "ถามได้ทุกเรื่อง...",
    webSearchToggle = "ค้นหาเว็บสด", verifiedOnlyToggle = "เฉพาะแหล่งที่ยืนยัน",
    searchingWebStatus = "กำลังค้นหาแหล่งที่น่าเชื่อถือ...", clearConversation = "แชทใหม่", chatThinking = "กำลังตอบ..."
)

internal val stringsPl: UiStrings = buildLocalizedUiStrings(
    heroSubtitle = "Szybko i dokładnie streszczaj książki, filmy oraz strony WWW",
    tabSummarize = "Streszczaj", tabVideos = "Wideo", tabWeb = "Sieć", tabLibrary = "Biblioteka", tabSettings = "Ustawienia",
    languageSectionTitle = "Język aplikacji i streszczeń",
    languageHint = "Interfejs oraz odpowiedzi AI natychmiast zmienią język.",
    allLanguages = { n -> "Wszystkie języki ($n)" }, searchLanguage = "Szukaj języka...",
    close = "Zamknij", cancel = "Anuluj", clear = "Wyczyść", delete = "Usuń", copy = "Kopiuj",
    copiedOk = "Skopiowano", send = "Wyślij", openSite = "Otwórz stronę", selected = "Wybrano", select = "Wybierz",
    uploadBookTitle = "Wybierz książkę lub dokument", pickImagesLabel = "Obrazy", pasteTextLabel = "Wklej tekst",
    modeSearch = "Szukaj", modeLinks = "Linki", webHeader = "Wyszukiwanie i research",
    webSubtitle = "Źródła pogrupowane według wiarygodności", searchBtn = "Szukaj",
    tierAcademic = "Akademickie", tierOfficial = "Oficjalne", tierReference = "Referencyjne", tierTrusted = "Rzetelne media", tierWeb = "Sieć ogólna",
    filterAll = { n -> "Wszystkie ($n)" }, groupedByTrustHint = "Wyniki pogrupowane według wiarygodności źródeł",
    libraryTitle = "Biblioteka streszczeń", settingsTitle = "Ustawienia", settingsSubtitle = "Język, wygląd i dostawca AI",
    aiChatTitle = "Czat i wyszukiwanie Gemini AI", aiChatFab = "Czat AI", aiChatPlaceholder = "Zapytaj o cokolwiek...",
    webSearchToggle = "Wyszukiwanie na żywo", verifiedOnlyToggle = "Tylko zweryfikowane",
    searchingWebStatus = "Szukanie wiarygodnych źródeł...", clearConversation = "Nowy czat", chatThinking = "Generowanie odpowiedzi..."
)

internal val stringsUk: UiStrings = buildLocalizedUiStrings(
    heroSubtitle = "Швидко й точно підсумовуйте книги, відео та вебсторінки",
    tabSummarize = "Підсумок", tabVideos = "Відео", tabWeb = "Веб", tabLibrary = "Бібліотека", tabSettings = "Налаштування",
    languageSectionTitle = "Мова додатку та підсумків",
    languageHint = "Інтерфейс і відповіді ШІ миттєво перейдуть на вибрану мову.",
    allLanguages = { n -> "Усі $n мов" }, searchLanguage = "Пошук мови...",
    close = "Закрити", cancel = "Скасувати", clear = "Очистити", delete = "Видалити", copy = "Копіювати",
    copiedOk = "Скопійовано", send = "Надіслати", openSite = "Відкрити сайт", selected = "Вибрано", select = "Вибрати",
    uploadBookTitle = "Виберіть книгу або документ", pickImagesLabel = "Зображення", pasteTextLabel = "Вставити текст",
    modeSearch = "Пошук", modeLinks = "Посилання", webHeader = "Вебпошук і дослідження",
    webSubtitle = "Джерела згруповано за надійністю", searchBtn = "Пошук",
    tierAcademic = "Академічні", tierOfficial = "Офіційні", tierReference = "Довідкові", tierTrusted = "Надійні ЗМІ", tierWeb = "Загальний веб",
    filterAll = { n -> "Усі ($n)" }, groupedByTrustHint = "Результати згруповано за достовірністю джерел",
    libraryTitle = "Бібліотека підсумків", settingsTitle = "Налаштування", settingsSubtitle = "Мова, вигляд і провайдер ШІ",
    aiChatTitle = "Чат і пошук Gemini AI", aiChatFab = "Чат AI", aiChatPlaceholder = "Запитайте будь-що...",
    webSearchToggle = "Живий вебпошук", verifiedOnlyToggle = "Лише перевірені",
    searchingWebStatus = "Пошук перевірених джерел...", clearConversation = "Новий чат", chatThinking = "Формую відповідь..."
)

internal val stringsEl: UiStrings = buildLocalizedUiStrings(
    heroSubtitle = "Συνοψίστε βιβλία, βίντεο και ιστοσελίδες γρήγορα και με ακρίβεια",
    tabSummarize = "Σύνοψη", tabVideos = "Βίντεο", tabWeb = "Ιστός", tabLibrary = "Βιβλιοθήκη", tabSettings = "Ρυθμίσεις",
    languageSectionTitle = "Γλώσσα εφαρμογής & σύνοψης",
    languageHint = "Το περιβάλλον και οι απαντήσεις AI αλλάζουν αμέσως.",
    allLanguages = { n -> "Όλες οι $n γλώσσες" }, searchLanguage = "Αναζήτηση γλώσσας...",
    close = "Κλείσιμο", cancel = "Ακύρωση", clear = "Εκκαθάριση", delete = "Διαγραφή", copy = "Αντιγραφή",
    copiedOk = "Αντιγράφηκε", send = "Αποστολή", openSite = "Άνοιγμα", selected = "Επιλέχθηκε", select = "Επιλογή",
    uploadBookTitle = "Επιλογή βιβλίου ή εγγράφου", pickImagesLabel = "Εικόνες", pasteTextLabel = "Επικόλληση",
    modeSearch = "Αναζήτηση", modeLinks = "Σύνδεσμοι", webHeader = "Αναζήτηση & έρευνα",
    webSubtitle = "Οι πηγές ομαδοποιούνται κατά αξιοπιστία", searchBtn = "Αναζήτηση",
    tierAcademic = "Ακαδημαϊκές", tierOfficial = "Επίσημες", tierReference = "Αναφοράς", tierTrusted = "Αξιόπιστα ΜΜΕ", tierWeb = "Γενικός ιστός",
    filterAll = { n -> "Όλες ($n)" }, groupedByTrustHint = "Τα αποτελέσματα ομαδοποιούνται ανά αξιοπιστία",
    libraryTitle = "Βιβλιοθήκη συνόψεων", settingsTitle = "Ρυθμίσεις", settingsSubtitle = "Γλώσσα, εμφάνιση & AI",
    aiChatTitle = "Συνομιλία Gemini AI", aiChatFab = "AI Chat", aiChatPlaceholder = "Ρωτήστε οτιδήποτε...",
    webSearchToggle = "Ζωντανή αναζήτηση", verifiedOnlyToggle = "Μόνο επαληθευμένες",
    searchingWebStatus = "Αναζήτηση αξιόπιστων πηγών...", clearConversation = "Νέα συνομιλία", chatThinking = "Απαντά..."
)
