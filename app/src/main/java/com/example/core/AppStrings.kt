package com.example.core

import com.example.domain.AppLanguage
import com.example.domain.ApprovalStatus
import com.example.domain.ReliabilityTag

data class BilingualText(
    val dari: String,
    val pashto: String
) {
    fun get(lang: AppLanguage): String = if (lang == AppLanguage.DARI) dari else pashto
}

object AppStrings {
    val appTitle = BilingualText("افغان نیوز", "افغان نیوز")
    val appTagline = BilingualText(
        "خبرگزاری مستقل و دوزبانه افغانستان",
        "د افغانستان خپلواک او دوه‌ژبنیز خبري پلیټ‌فارم"
    )

    // Bottom / Rail Navigation
    val navFeed = BilingualText("صفحه اصلی", "کور پاڼه")
    val navCategories = BilingualText("بخش‌ها", "برخې")
    val navSaved = BilingualText("ذخیره‌شده", "خوندي شوي")
    val navAdmin = BilingualText("مدیریت", "مدیریت")

    // Feed & Header
    val breakingNews = BilingualText("خبرهای مهم", "مهم خبرونه")
    val latestNews = BilingualText("تازه‌ترین خبرها", "تازه خبرونه")
    val searchPlaceholder = BilingualText(
        "جستجوی خبر، منبع یا ولایت...",
        "خبر، سرچینه یا ولایت ولټوئ..."
    )
    val refreshNews = BilingualText("به‌روزرسانی اخبار", "خبرونه نوي کړئ")
    val syncingNow = BilingualText("در حال دریافت اخبار تازه از منابع رسمی...", "له رسمي سرچینو تازه خبرونه راټولېږي...")
    val lastUpdatedLabel = BilingualText("آخرین به‌روزرسانی موفق", "وروستی بریالی نوي‌والی")
    val neverUpdated = BilingualText("هنوز به‌روزرسانی نشده", "لا تر اوسه نوي شوی نه دی")
    val dailyTargetMet = BilingualText(
        "خبر تأییدشده تازه امروز آماده است",
        "د نن ورځې تایید شوي تازه خبرونه چمتو دي"
    )
    val dailyTargetShortfall = BilingualText(
        "کمتر از ۱۰ خبر تأییدشده تازه امروز از منابع رسمی در دسترس است.",
        "نن له رسمي سرچینو څخه له ۱۰ څخه لږ تازه تایید شوي خبرونه شتون لري."
    )
    val ofTenTarget = BilingualText("از هدف روزانه ۱۰ خبر", "د ورځني ۱۰ خبرونو له هدف څخه")
    val offlineModeNotice = BilingualText(
        "حالت آفلاین: نمایش اخبار ذخیره‌شده روی دستگاه",
        "آفلاین حالت: په وسیله کې خوندي شوي خبرونه ښودل کېږي"
    )
    val syncFailedNotice = BilingualText(
        "دریافت خودکار با خطا مواجه شد؛ آخرین زمان موفق نمایش داده می‌شود.",
        "اتومات راټولول ناکام شول؛ وروستی بریالی وخت ښودل کېږي."
    )
    val noArticlesTitle = BilingualText(
        "هیچ خبری یافت نشد",
        "هیڅ خبر ونه موندل شو"
    )
    val noArticlesSubtitle = BilingualText(
        "برای دریافت خبرهای واقعی و تأییدشده از منابع مجاز RSS روی دکمه به‌روزرسانی بزنید یا عبارت جستجو را تغییر دهید.",
        "له مجازو RSS سرچینو څخه د تایید شویو خبرونو د ترلاسه کولو لپاره نوي‌والی کېکاږئ یا لټون بدل کړئ."
    )

    // Article Detail & Actions
    val readOriginal = BilingualText("مطالعه در منبع اصلی", "په اصلي سرچینه کې ولولئ")
    val share = BilingualText("اشتراک‌گذاری", "شریکول")
    val bookmark = BilingualText("ذخیره", "خوندي کول")
    val bookmarked = BilingualText("ذخیره شد", "خوندي شوی")
    val sourceLabel = BilingualText("منبع اصلی", "اصلي سرچینه")
    val publishedLabel = BilingualText("تاریخ انتشار", "د خپرېدو نېټه")
    val imageAttributionLabel = BilingualText("منبع و اعتبار عکس", "د انځور سرچینه")
    val noImageAvailable = BilingualText(
        "عکس مجاز از ناشر ضمیمه نشده است (تصویر گرافیکی پیش‌فرض)",
        "له خپروونکي څخه مجاز انځور نه دی نښلول شوی (ګرافیکي نښه)"
    )
    val lowDataImageHidden = BilingualText(
        "حالت صرفه‌جویی داده: بارگذاری عکس متوقف است",
        "د ډیټا سپما حالت: د انځور پورته کول درول شوي"
    )
    val summaryLabel = BilingualText("خلاصه خبری", "د خبر لنډیز")
    val originalExcerptLabel = BilingualText("متن کوتاه فید اصلی", "د اصلي فیډ لنډ متن")
    val generateAiSummary = BilingualText(
        "تهیه خلاصه دقیق دری و پشتو",
        "د دري او پښتو کره لنډیز جوړ کړئ"
    )
    val generatingAiSummary = BilingualText(
        "در حال ترجمه و خلاصه‌سازی بی‌طرفانه...",
        "د بې‌طرفه ژباړې او لنډیز په حال کې..."
    )
    val copyrightNotice = BilingualText(
        "توجه: متن کامل مقالات دارای حق نشر بازنشر نمی‌شود. این خلاصه تنها برای اطلاع‌رسانی با استناد به ناشر اصلی ارائه شده است.",
        "پاملرنه: د مقالو بشپړ کاپي‌رایټ متن نه بیا خپرېږي. دا لنډیز د اصلي خپروونکي په حواله وړاندې شوی دی."
    )
    val aiLabel = BilingualText("خلاصه دوزبانه تأییدشده با هوش مصنوعی", "د هوش مصنوعي دوه‌ژبنیز لنډیز")
    val humanReviewed = BilingualText("بازبینی ویراستار", "د ایډیټور له خوا کتل شوی")
    val back = BilingualText("بازگشت", "بېرته")

    // Saved & Settings
    val savedTitle = BilingualText("اخبار ذخیره‌شده و تنظیمات", "خوندي شوي خبرونه او ترتیبات")
    val savedOfflineEmpty = BilingualText(
        "هنوز هیچ خبری ذخیره نکرده‌اید. روی نشانک هر خبر بزنید تا بدون انترنت در دسترس باشد.",
        "لا تر اوسه مو هیڅ خبر نه دی خوندي کړی. د آفلاین لوستلو لپاره د خبر د نښانۍ تڼۍ کېکاږئ."
    )
    val lowDataModeTitle = BilingualText("حالت صرفه‌جویی انترنت", "د کم ډیټا حالت")
    val lowDataModeDesc = BilingualText(
        "مخفی کردن عکس‌های حجیم برای بارگذاری سریع‌تر روی گوشی‌های اقتصادی",
        "د ټیټو موبایلونو او کم انترنت لپاره درانه انځورونه پټول"
    )
    val languageTitle = BilingualText("زبان رابط کاربری", "د اپلیکیشن ژبه")
    val cloudSyncTitle = BilingualText("همگام‌سازی ابری نشانک‌ها", "د نښان شویو خبرونو کلاوډ همغږي")
    val signInWithGoogle = BilingualText("ورود با حساب گوگل", "د ګوګل حساب سره ننوتل")
    val signOut = BilingualText("خروج از حساب", "له حساب څخه وتل")
    val signedInAs = BilingualText("وارد شده با", "ننوتلی حساب")
    val apiIntegrationsTitle = BilingualText("وضعیت منابع و یکپارچه‌سازی‌ها", "د سرچینو او ادغام حالت")
    val apiIntegrationsDesc = BilingualText(
        "فیدهای RSS عمومی (BBC دری/پشتو، پژواک، طلوع‌نیوز، آریانا، ReliefWeb و VOA) بدون کلید API دریافت می‌شوند. ترجمه و خلاصه‌سازی از طریق Firebase AI Logic انجام می‌شود. دسترسی تجاری به آرشیو یا عکس‌های لایسنسی نیازمند توافق مستقیم با ناشران است.",
        "عام RSS فیډونه (BBC دري/پښتو، پژواک، طلوع‌نیوز، آریانا، ReliefWeb او VOA) پرته له API کیلي راټولېږي. ژباړه او لنډیز د Firebase AI Logic له لارې ترسره کېږي. د خپروونکو آرشیف او لایسنسي انځورونه مستقیمې اجازې ته اړتیا لري."
    )

    // Admin Dashboard
    val adminTitle = BilingualText("داشبورد مدیریت افغان نیوز", "د افغان نیوز د مدیریت ډشبورډ")
    val adminAuthRequiredTitle = BilingualText(
        "احراز هویت مدیر الزامی است",
        "د مدیر تصدیق اړین دی"
    )
    val adminAuthRequiredDesc = BilingualText(
        "برای مدیریت منابع خبری، دسته‌بندی‌ها، بازبینی ترجمه‌ها، بررسی اعتبار تصاویر و ثبت لاگ‌های خودکار، با حساب گوگل وارد شوید.",
        "د خبري سرچینو، کټګوریو، ژباړو بیاکتنې، د انځورونو اعتبار او اتومات لاګونو لپاره د ګوګل حساب سره ننوځئ."
    )
    val totalArticles = BilingualText("کل اخبار", "ټول خبرونه")
    val dailyPublished = BilingualText("منتشرشده امروز", "نن خپاره شوي")
    val duplicatesSkipped = BilingualText("تکراری حذف‌شده", "لرې شوي تکراري")
    val pendingReview = BilingualText("نیازمند بررسی", "د بیاکتنې وړ")
    val imageVerified = BilingualText("عکس با منبع", "تایید شوي انځورونه")
    val tabOverview = BilingualText("خلاصه", "لنډیز")
    val tabSources = BilingualText("منابع", "سرچینې")
    val tabCategories = BilingualText("بخش‌ها", "برخې")
    val tabReview = BilingualText("بازبینی", "بیاکتنه")
    val tabLogs = BilingualText("لاگ‌ها", "لاګونه")
    val addSource = BilingualText("افزودن منبع RSS", "د RSS سرچینه زیاتول")
    val sourceName = BilingualText("نام ناشر", "د خپروونکي نوم")
    val feedUrl = BilingualText("آدرس فید RSS", "د RSS فیډ پته")
    val attributionPolicy = BilingualText("سیاست استناد و حق نشر", "د حوالې او کاپي‌رایټ تګلاره")
    val save = BilingualText("ذخیره", "خوندي کول")
    val cancel = BilingualText("لغو", "لغوه")
    val delete = BilingualText("حذف", "ړنګول")
    val approve = BilingualText("تأیید خبر", "تاییدول")
    val needsCorrection = BilingualText("نیازمند اصلاح", "اصلاح ته اړتیا")
    val markDuplicate = BilingualText("تکراری", "تکراري")
    val translationReviewedLabel = BilingualText("ترجمه بازبینی شد", "ژباړه کتل شوې")
    val imageAttributionChecked = BilingualText("اعتبار عکس تأیید شد", "د انځور سرچینه تایید شوې")
    val runSyncNow = BilingualText("اجرای فوری جمع‌آوری", "اوس راټولول پیل کړئ")

    fun reliabilityLabel(tag: ReliabilityTag, lang: AppLanguage): String = when (tag) {
        ReliabilityTag.VERIFIED -> if (lang == AppLanguage.DARI) "تأییدشده" else "تایید شوی"
        ReliabilityTag.DEVELOPING -> if (lang == AppLanguage.DARI) "در حال تحول" else "په حال پرمختګ"
        ReliabilityTag.ALLEGATION -> if (lang == AppLanguage.DARI) "ادعا / نقل‌قول" else "ادعا / راپور"
        ReliabilityTag.OPINION -> if (lang == AppLanguage.DARI) "دیدگاه / تحلیل" else "نظر / شننه"
    }

    fun approvalLabel(status: ApprovalStatus, lang: AppLanguage): String = when (status) {
        ApprovalStatus.PENDING -> if (lang == AppLanguage.DARI) "در انتظار بررسی" else "د بیاکتنې په تمه"
        ApprovalStatus.APPROVED -> if (lang == AppLanguage.DARI) "تأییدشده" else "تایید شوی"
        ApprovalStatus.NEEDS_CORRECTION -> if (lang == AppLanguage.DARI) "نیازمند اصلاح" else "اصلاح ته اړتیا لري"
        ApprovalStatus.DUPLICATE_HIDDEN -> if (lang == AppLanguage.DARI) "تکراری (مخفی)" else "تکراري (پټ)"
    }
}
