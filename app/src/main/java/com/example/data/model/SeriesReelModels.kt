package com.example.data.model

data class SeriesEpisode(
    val partNumber: Int,
    val titleFr: String,
    val hookHeadlineAr: String,
    val scriptAr: String,
    val summaryFr: String,
    val cliffhangerAr: String
)

object SeriesTopicCatalog {
    val quickTopics: List<String> = listOf(
        "Comment lancer un e-commerce en Algérie avec petit budget",
        "Les 3 erreurs fatales qui bloquent les comptes TikTok DZ",
        "Une histoire vraie incroyable à Alger",
        "Comment économiser et investir intelligemment en DZ"
    )

    val starterEpisodes: List<SeriesEpisode> = listOf(
        SeriesEpisode(
            partNumber = 1,
            titleFr = "Le piège qui bloque 90% des débutants",
            hookHeadlineAr = "الغلطة لي تحبس 90% من الناس!",
            scriptAr = "حبّس كلش! إذا راك حاب تبدأ مشروعك فـ الدزاير، كاين غلطة وحدة تخليك تخسر قبل ما تبدأ… أغلب الناس تصرف دراهمها على الديكور والإشهار قبل ما تجرب المنتج عند 10 زبائن برك! تابعني باش تشوف السر لي يوفّرلك الملايين في الجزء الثاني!",
            summaryFr = "Expose l’erreur n°1 qui fait échouer la majorité des projets DZ.",
            cliffhangerAr = "تابعني للجزء 2 باش تعرف الحل!"
        ),
        SeriesEpisode(
            partNumber = 2,
            titleFr = "La méthode testée avec presque rien",
            hookHeadlineAr = "كيفاش تبدأ بـ 0 مخاطرة؟",
            scriptAr = "كيما وعدتكم فالجزء الأول… السر هو تختبر الطلب بفيديو واحد بسيط قبل ما تشري السلعة! إذا جاك اهتمام وتعليقات حقيقية، هنا تدخل بقوة. بصح كاين حاجة ثالثة أهم منهم كامل في الجزء الأخير… تابعني باش ما تراطيهاش!",
            summaryFr = "Explique comment valider son idée avant d’investir.",
            cliffhangerAr = "الحلقة الجاية هي الأهم — تابعني!"
        ),
        SeriesEpisode(
            partNumber = 3,
            titleFr = "Le secret final pour encaisser & fidéliser",
            hookHeadlineAr = "السر الأخير لي يكبّرلك البيزنس!",
            scriptAr = "أخيراً وصلنا للجزء الثالث! بعد ما تجرب الفكرة وتبيع الأول، ركّز على سر واحد: المتابعة السريعة وخدمة ما بعد البيع عبر الواتساب! الزبون الراضي يرجعلك ويجيبلك غيرو. احفظ السلسلة كاملة وتابعنا للمزيد من الأسرار!",
            summaryFr = "Conclut avec la règle d’or de fidélisation et un appel à s’abonner.",
            cliffhangerAr = "احفظ السلسلة وتابعنا للمزيد!"
        )
    )
}
