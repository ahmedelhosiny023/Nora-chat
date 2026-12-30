package com.manzouma.app.data

object SeedRepository {

    val standingRules: List<StandingRule> = listOf(
        StandingRule(
            "rule_1",
            BiText(
                "لا يُرفع أي سكريبت أو منشور قبل مراجعة النبرة واختبار الجملة الافتتاحية.",
                "No script or post ships before tone review and opening hook check."
            )
        ),
        StandingRule(
            "rule_2",
            BiText(
                "تحديث حالة المهام يتم فور الانتهاء من كل دفعة يومية مع نورا.",
                "Task statuses update immediately after each daily batch with Nora."
            )
        ),
        StandingRule(
            "rule_3",
            BiText(
                "أي مهمة تدخل في حالة انتظار لأكثر من ٤٨ ساعة تُحوّل تلقائياً للمراجعة.",
                "Any task waiting over 48 hours shifts automatically to review."
            )
        ),
        StandingRule(
            "rule_4",
            BiText(
                "الحفاظ على توازن الإنتاج بين حكاية مكان و Shorts & Ads أسبوعياً.",
                "Maintain weekly production balance between Hekayet Makan and Shorts & Ads."
            )
        )
    )

    // Exact seed: 31 active task rows (2 محتاجاك, 14 شغال, 3 مستني, 12 خلص)
    val initialTasks: List<TaskItem> = listOf(
        // 2 محتاجاك (NEEDS_YOU)
        TaskItem(
            "t_30",
            BiText("موافقة على مونتاج حلقة «حكاية مكان» النهائية", "Approve final cut of Hekayet Makan episode"),
            BiText("اليوم · ٣:٣٠ م", "Today · 3:30 PM"),
            TaskStatus.NEEDS_YOU,
            BiText("النسخة النهائية جاهزة للمراجعة قبل الرفع على القناة.", "Final cut is ready for review before it goes to the channel.")
        ),
        TaskItem(
            "t_31",
            BiText("اختيار خط عنوان السلسلة الجديدة", "Pick the title font for the new series"),
            BiText("أمس · ٩:٠٠ م", "Yesterday · 9:00 PM"),
            TaskStatus.NEEDS_YOU,
            BiText("مقارنة بين Cairo Bold وIBM Plex SemiBold على ٣ خلفيات.", "Compare Cairo Bold vs IBM Plex SemiBold across 3 backgrounds.")
        ),

        // 14 شغال (IN_PROGRESS)
        TaskItem(
            "t_01",
            BiText("مراجعة حلقة حكاية مكان — شارع المعز", "Review Hekayet Makan episode — Al-Muizz St"),
            BiText("اليوم · ٢:٠٠ م", "Today · 2:00 PM"),
            TaskStatus.IN_PROGRESS,
            BiText(
                "مراجعة الإيقاع الصوتي في أول ١٢ ثانية والتأكد من مطابقة اللقطات التاريخية.",
                "Review audio pacing in the first 12 seconds and verify historical footage sync."
            )
        ),
        TaskItem(
            "t_02",
            BiText("تجهيز ٣ هوكات إعلانية لحملة التطبيق", "Prepare 3 ad hooks for app launch campaign"),
            BiText("اليوم · ١٢:٣٠ م", "Today · 12:30 PM"),
            TaskStatus.IN_PROGRESS,
            BiText("التركيز على أسلوب الصدمة البصرية ثم الحل السريع في ٣ ثوانٍ.", "Focus on visual pattern interrupt followed by fast 3-second payoff.")
        ),
        TaskItem(
            "t_03",
            BiText("تحسين أداء شاشة المهام في تطبيق المنظومة", "Optimize tasks screen fluidity in Al-Manzuma"),
            BiText("اليوم · ١١:٠٠ ص", "Today · 11:00 AM"),
            TaskStatus.IN_PROGRESS,
            BiText(
                "تطبيق قاعدة الزجاج في الأعلى بنسبة ٤٠٪ وإبقاء الجزء السفلي داكناً تماماً.",
                "Apply top 40% glass rule while keeping lower canvas solid dark."
            )
        ),
        TaskItem(
            "t_04",
            BiText("جدولة دفعة الشورتس الأسبوعية لقناة Ads", "Schedule weekly Shorts batch for Ads channel"),
            BiText("اليوم · ٩:٤٥ ص", "Today · 9:45 AM"),
            TaskStatus.IN_PROGRESS,
            BiText("توزيع ٤ شورتس على مدار يومين في ذروة المشاهدة المسائية.", "Distribute 4 shorts across two days during evening peak hours.")
        ),
        TaskItem(
            "t_05",
            BiText("تحديث مكتبة ستايلات الفيديو لعام ٢٠٢٦", "Update 2026 video styles reference library"),
            BiText("أمس · ٨:١٥ م", "Yesterday · 8:15 PM"),
            TaskStatus.IN_PROGRESS,
            BiText("إضافة ٤ قوالب مونتاج جديدة بتأثير الزجاج والحركة السلسة.", "Add 4 new editing templates with liquid-glass depth and smooth motion.")
        ),
        TaskItem(
            "t_06",
            BiText("ربط مؤشرات الإنتاج اليومية لقسم المونتاج", "Sync daily production quotas for editing unit"),
            BiText("أمس · ٦:٠٠ م", "Yesterday · 6:00 PM"),
            TaskStatus.IN_PROGRESS,
            BiText("ضبط الحصة اليومية على ٦ مقاطع عالية الجودة قبل السابعة مساءً.", "Set daily quota to 6 polished cuts before 7:00 PM.")
        ),
        TaskItem(
            "t_07",
            BiText("كتابة تعليق صوتي لحلقة القلعة ليلاً", "Write voiceover script for Citadel at Night"),
            BiText("أمس · ٤:٢٠ م", "Yesterday · 4:20 PM"),
            TaskStatus.IN_PROGRESS,
            BiText("نبرة هادئة ودافئة مع وقفات موسيقية قصيرة بين المشاهد.", "Warm cinematic tone with brief musical pauses between scenes.")
        ),
        TaskItem(
            "t_08",
            BiText("اختبار تدفق الحفظ والتصدير في السكريبت", "Test save and export flow in Scripts module"),
            BiText("أمس · ٢:٠٠ م", "Yesterday · 2:00 PM"),
            TaskStatus.IN_PROGRESS,
            BiText("التأكد من عمل أزرار الحفظ والحذف والتصدير أسفل كل شورت.", "Verify save, delete, and export actions centered under each short.")
        ),
        TaskItem(
            "t_09",
            BiText("تدقيق الحصص اليومية للأقسام الـ ١٣", "Audit daily quotas across all 13 departments"),
            BiText("٨ ديسمبر", "Dec 8"),
            TaskStatus.IN_PROGRESS,
            BiText("التحقق من تفعيل الأدوات الـ ٦٩ وتحديث حالات الجاهزية.", "Check activation status of all 69 tools and update readiness badges.")
        ),
        TaskItem(
            "t_10",
            BiText("تصميم مصغرات السلسلة الجديدة لقناة حكاية مكان", "Design new series thumbnails for Hekayet Makan"),
            BiText("٨ ديسمبر", "Dec 8"),
            TaskStatus.IN_PROGRESS,
            BiText("استخدام خط واضح مع تباين إضاءة ذهبي وخلفيات داكنة.", "Use bold legible typography with warm gold highlights on dark frames.")
        ),
        TaskItem(
            "t_11",
            BiText("إعداد خطة إطلاق تطبيق Mobile Apps الرابع", "Draft launch roadmap for 4th mobile app"),
            BiText("٧ ديسمبر", "Dec 7"),
            TaskStatus.IN_PROGRESS,
            BiText("تحديد المميزات الأساسية للنسخة الأولى خلال ١٠ أيام.", "Define MVP core scope for the initial 10-day sprint.")
        ),
        TaskItem(
            "t_12",
            BiText("معالجة الضوضاء الصوتية في تسجيلات الاستوديو", "Clean studio voiceover noise profiles"),
            BiText("٧ ديسمبر", "Dec 7"),
            TaskStatus.IN_PROGRESS,
            BiText("تطبيق فلتر الدفء الصوتي على ٣ تسجيلات ميدانية.", "Apply vocal warmth profile across 3 field recordings.")
        ),
        TaskItem(
            "t_13",
            BiText("بناء قائمة التحقق النهائية لقواعد نورا", "Finalize Nora operational rules checklist"),
            BiText("٦ ديسمبر", "Dec 6"),
            TaskStatus.IN_PROGRESS,
            BiText("دمج الملاحظات التشغيلية الأخيرة في البند الأول من ملف التطوير.", "Merge latest operational notes into section 1 of the dev file.")
        ),
        TaskItem(
            "t_14",
            BiText("مزامنة تقويم النشر لليوم الثاني من Shorts", "Sync publishing calendar for Shorts Day 2"),
            BiText("٦ ديسمبر", "Dec 6"),
            TaskStatus.IN_PROGRESS,
            BiText("تثبيت مواعيد النشر المتباعدة بفاصل ٤ ساعات.", "Lock staggered publishing slots with 4-hour spacing.")
        ),

        // 3 مستني (WAITING)
        TaskItem(
            "t_15",
            BiText("اعتماد لقطات الدرون لمنطقة وسط البلد", "Approve downtown drone footage clearances"),
            BiText("أمس · ٥:٠٠ م", "Yesterday · 5:00 PM"),
            TaskStatus.WAITING,
            BiText("بانتظار إرسال النسخة النهائية بدقة 4K من المصور الميداني.", "Waiting for final 4K master files from the field cinematographer.")
        ),
        TaskItem(
            "t_16",
            BiText("رد الشريك التسويقي على عرض الإعلان الممول", "Marketing partner reply on sponsored ad brief"),
            BiText("٧ ديسمبر", "Dec 7"),
            TaskStatus.WAITING,
            BiText("تم إرسال مسودة السكريبت بانتظار الملاحظات النهائية.", "Script draft delivered; awaiting final sign-off notes.")
        ),
        TaskItem(
            "t_17",
            BiText("تفعيل رخصة أداة التحليل المتقدم في قسم البيانات", "Activate advanced analytics tool license"),
            BiText("٥ ديسمبر", "Dec 5"),
            TaskStatus.WAITING,
            BiText("طلب التفعيل قيد المعالجة لدى فريق الأدوات.", "Activation request pending confirmation from tooling ops.")
        ),

        // 12 خلص (DONE)
        TaskItem(
            "t_18",
            BiText("صياغة الهوية البصرية لتطبيق المنظومة", "Craft visual identity for Al-Manzuma app"),
            BiText("٥ ديسمبر", "Dec 5"),
            TaskStatus.DONE,
            BiText("اعتماد الخلفية الداكنة والزجاج السائل بدون صبغة زرقاء.", "Approved dark obsidian base and clear liquid-glass refraction.")
        ),
        TaskItem(
            "t_19",
            BiText("تسجيل صوت ٣ شورتس لحكاية مكان", "Record voiceover for 3 Hekayet Makan shorts"),
            BiText("٤ ديسمبر", "Dec 4"),
            TaskStatus.DONE,
            BiText("تم التسجيل والمراجعة الصوتية بالكامل.", "Recorded and passed audio quality review.")
        ),
        TaskItem(
            "t_20",
            BiText("تنظيف أرشيف المشاريع القديمة لشركة الإنتاج", "Archive legacy production company assets"),
            BiText("٤ ديسمبر", "Dec 4"),
            TaskStatus.DONE,
            BiText("نقل الملفات المكتملة إلى الأرشيف السنوي المنظم.", "Moved completed deliverables to structured annual archive.")
        ),
        TaskItem(
            "t_21",
            BiText("كتابة ٣ سكريبتات لليوم الأول Shorts & Ads", "Write 3 scripts for Shorts & Ads Day 1"),
            BiText("٣ ديسمبر", "Dec 3"),
            TaskStatus.DONE,
            BiText("جاهزة ومعتمدة داخل قسم السكريبت.", "Ready and approved inside the Scripts section.")
        ),
        TaskItem(
            "t_22",
            BiText("ضبط نظام الحصص اليومية لفريق التصميم", "Configure daily quota for design team"),
            BiText("٣ ديسمبر", "Dec 3"),
            TaskStatus.DONE,
            BiText("تم تفعيل ٥ تصاميم يومياً مع تتبع الحالة.", "Activated 5 daily deliverables with status tracking.")
        ),
        TaskItem(
            "t_23",
            BiText("اعتماد نصوص الثوابت التشغيلية", "Approve standing operational rules copy"),
            BiText("٢ ديسمبر", "Dec 2"),
            TaskStatus.DONE,
            BiText("ثُبّتت ٤ قواعد أساسية أعلى قائمة المهام.", "Locked 4 core standing rules above the tasks list.")
        ),
        TaskItem(
            "t_24",
            BiText("فحص توافق القنوات الصوتية في المونتاج", "Verify stereo loudness across edited cuts"),
            BiText("٢ ديسمبر", "Dec 2"),
            TaskStatus.DONE,
            BiText("ضبط المستوى القياسي على -14 LUFS لجميع المقاطع.", "Normalized all cuts to -14 LUFS target.")
        ),
        TaskItem(
            "t_25",
            BiText("إطلاق نموذج تقييم السكريبت قبل التصوير", "Launch pre-shoot script scoring rubric"),
            BiText("١ ديسمبر", "Dec 1"),
            TaskStatus.DONE,
            BiText("يتم تطبيقه على كافة حلقات حكاية مكان.", "Applied across all upcoming Hekayet Makan episodes.")
        ),
        TaskItem(
            "t_26",
            BiText("توثيق هيكل الأقسام الـ ١٣ في المنظومة", "Document 13-department structure in system"),
            BiText("١ ديسمبر", "Dec 1"),
            TaskStatus.DONE,
            BiText("إدراج ٦٩ أداة موزعة على الإدارات التشغيلية.", "Cataloged 69 tools distributed across operating units.")
        ),
        TaskItem(
            "t_27",
            BiText("اختبار سرعة استجابة الشات الداخلي مع نورا", "Benchmark local Nora chat panel responsiveness"),
            BiText("٣٠ نوفمبر", "Nov 30"),
            TaskStatus.DONE,
            BiText("تمرير المحادثات خلف صندوق الكتابة بسلاسة كاملة.", "Verified smooth scrolling behind floating bottom composer.")
        ),
        TaskItem(
            "t_28",
            BiText("إعداد قوالب الخط العربي للتايبوجرافي", "Prepare Arabic typography font pairings"),
            BiText("٢٩ نوفمبر", "Nov 29"),
            TaskStatus.DONE,
            BiText("دمج خط Cairo و IBM Plex Sans Arabic محلياً.", "Bundled Cairo and IBM Plex Sans Arabic locally.")
        ),
        TaskItem(
            "t_29",
            BiText("مراجعة حسابات الجودة النهائية للشهر الماضي", "Close last month quality assurance audit"),
            BiText("٢٨ نوفمبر", "Nov 28"),
            TaskStatus.DONE,
            BiText("تحقيق نسبة التزام ٩٦٪ في مواعيد التسليم.", "Achieved 96% on-time delivery adherence.")
        )
    )

    // The six standing tasks the live page lists in «قائمة المهام الدائمة»: their titles and
    // their one-line rules, as the page has them.
    val initialPermanentTasks: List<TaskItem> = listOf(
        TaskItem(
            "perm_1",
            BiText("أداة SEO متوصلة / شغل SEO محدد", "A connected SEO tool / defined SEO work"),
            BiText("", ""),
            TaskStatus.IN_PROGRESS,
            BiText(
                "الأداة متوصلة بالمنظومة، والشغل بيمشي بخطوات محددة، مش اجتهاد كل مرة.",
                "The tool is connected to the system, and the work runs in defined steps, not improvised each time."
            ),
            isPermanent = true
        ),
        TaskItem(
            "perm_2",
            BiText("خطة SEO لقناة حكاية مكان — الأحسن ليها وأتنفذ", "SEO plan for the Hekaya Makan channel — the best one for it, carried out"),
            BiText("", ""),
            TaskStatus.IN_PROGRESS,
            BiText(
                "الخطة الأفضل للقناة، واتنفذت، وهي المرجع لأي شغل SEO على القناة.",
                "The best plan for the channel, carried out, and the reference for any SEO work on it."
            ),
            isPermanent = true
        ),
        TaskItem(
            "perm_3",
            BiText("إثبات تعديلات النشر على درايف — قاعدة ثابتة لكل فيديو", "Proof of publishing edits on Drive — a standing rule for every video"),
            BiText("", ""),
            TaskStatus.IN_PROGRESS,
            BiText("كل تعديل نشر بيتوثق على درايف، لكل فيديو، مش مرة واحدة.", "Every publishing edit is documented on Drive, for every video, not once."),
            isPermanent = true
        ),
        TaskItem(
            "perm_4",
            BiText("مكتبة ستايلات الفيديو بأسماء وجمل طلب", "A library of video styles with names and request lines"),
            BiText("", ""),
            TaskStatus.IN_PROGRESS,
            BiText(
                "كل ستايل برقمه واسمه وجملة طلبه، والجديد بيتضاف برقمه ومبيتشالش.",
                "Every style has its number, its name and its request line; a new one is added with its number and never removed."
            ),
            isPermanent = true
        ),
        TaskItem(
            "perm_5",
            BiText("تحديث المنظومة — كل ٥ دقايق", "System update — every 5 minutes"),
            BiText("", ""),
            TaskStatus.IN_PROGRESS,
            BiText("المنظومة بتتحدث على آخر وضع كل ٥ دقايق، مش لما أحمد يطلب.", "The system updates to the latest state every 5 minutes, not when Ahmed asks."),
            isPermanent = true
        ),
        TaskItem(
            "perm_6",
            BiText("قراءة ملف التطوير والثوابت وتطبيقها — مرتين في اليوم", "Reading the development file and the constants, and applying them — twice a day"),
            BiText("", ""),
            TaskStatus.IN_PROGRESS,
            BiText(
                "الملف والثوابت بيتقروا ويتطبقوا مرتين كل يوم، عشان القواعد تفضل شغالة.",
                "The file and the constants are read and applied twice a day, so the rules stay in force."
            ),
            isPermanent = true
        )
    )


    // Structure only: the five section titles of the dev file. Everything inside a section
    // (topics, styles) comes from the data source and is empty until one is connected.
    val devSections: List<DevSection> = listOf(
        devSection("dev_1", "١", "1", "قواعد نورا", "Nora Rules"),
        devSection("dev_3", "٢", "2", "صناعة المحتوى", "Content Creation"),
        devSection("dev_4", "٣", "3", "بناء Mobile Apps", "Building Mobile Apps"),
        devSection("dev_5", "٤", "4", "قائمة المهام الدائمة", "Permanent Tasks List"),
        devSection("dev_6", "٥", "5", "مكتبة ستايلات الفيديو", "Video Styles Library")
    )

    private fun devSection(id: String, numAr: String, numEn: String, ar: String, en: String) = DevSection(
        id = id,
        number = BiText(numAr, numEn),
        title = BiText(ar, en),
        summary = BiText("", ""),
        body = BiText("", "")
    )

    // Departments come from the data source. Empty until one is connected.
    // The 14 rows are the page's structure; everything inside a row (manager, status, quota,
    // staff, tools) comes from the data source and is empty until one is connected.
    val departments: List<Department> = listOf(
        Department("dept_0", BiText("قسم البحث", "قسم البحث"), DepartmentIconKind.RESEARCH, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department("dept_1", BiText("قسم الكتابة", "قسم الكتابة"), DepartmentIconKind.SCRIPTING, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department("dept_2", BiText("قسم الصوت", "قسم الصوت"), DepartmentIconKind.AUDIO, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department("dept_3", BiText("قسم الصورة", "قسم الصورة"), DepartmentIconKind.DESIGN, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department("dept_4", BiText("قسم المونتاج", "قسم المونتاج"), DepartmentIconKind.EDITING, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department("dept_5", BiText("قسم النشر", "قسم النشر"), DepartmentIconKind.PUBLISHING, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department("dept_6", BiText("قسم التتبع", "قسم التتبع"), DepartmentIconKind.ANALYTICS, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department("dept_7", BiText("قسم المواعيد", "قسم المواعيد"), DepartmentIconKind.EXECUTIVE, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department(
            "dept_8",
            BiText("قسم البيانات والمستندات", "قسم البيانات والمستندات"),
            DepartmentIconKind.QA,
            DepartmentStatus.UNSET,
            BiText("", ""),
            emptyList()
        ),
        Department("dept_9", BiText("قسم المراسلات", "قسم المراسلات"), DepartmentIconKind.SALES, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department(
            "dept_10",
            BiText("قسم المال والمشتريات", "قسم المال والمشتريات"),
            DepartmentIconKind.AI_AUTOMATION,
            DepartmentStatus.UNSET,
            BiText("", ""),
            emptyList()
        ),
        Department("dept_11", BiText("قسم الحجوزات", "قسم الحجوزات"), DepartmentIconKind.CREATIVE, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department("dept_12", BiText("قسم التشغيل", "قسم التشغيل"), DepartmentIconKind.EXECUTIVE, DepartmentStatus.UNSET, BiText("", ""), emptyList()),
        Department("dept_13", BiText("قسم بناء الـapps", "قسم بناء الـapps"), DepartmentIconKind.APPS, DepartmentStatus.UNSET, BiText("", ""), emptyList())
    )

    val initialChatMessages: List<ChatMessage> = listOf(
        ChatMessage(
            "m_1",
            BiText(
                "أهلاً بك في المنظومة. تم فرز ٢٩ مهمة اليوم: ١٤ قيد التنفيذ و٣ بانتظار الرد ولا توجد مهام عاجلة متوقفة عليك حالياً.",
                "Welcome to Al-Manzuma. Today's 29 tasks are sorted: 14 active, 3 waiting, and 0 currently blocked on you."
            ),
            isFromNora = true,
            BiText("٩:٠٢ ص", "9:02 AM")
        ),
        ChatMessage(
            "m_4",
            BiText(
                "وماذا عن الأقسام الـ ١٣ في الشركة؟ هل كل الأدوات مفعلة؟",
                "And how about the 13 company departments? Are all tools active?"
            ),
            isFromNora = false,
            BiText("١١:٣٠ ص", "11:30 AM")
        ),
        ChatMessage(
            "m_5",
            BiText(
                "من أصل ٦٩ أداة: ٨ أقسام جاهزة بالكامل، ٣ أقسام في حالة تشغيل جزئي، وقسمان يحتاجان تفعيل تراخيص التحليل والبحث.",
                "Out of 69 tools: 8 departments are fully ready, 3 are partial, and 2 need analytics and research license activation."
            ),
            isFromNora = true,
            BiText("١١:٣١ ص", "11:31 AM")
        ),
    )

}
