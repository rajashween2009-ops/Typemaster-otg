package com.example.domain

/**
 * 42 structured progressive lessons across 7 stages, plus Placement Test.
 */
object Curriculum {
    val placementTestText =
        "The quick brown fox jumps over 12 lazy dogs! Calm hands keep steady rhythm: " +
            "focus on clean accuracy first, then let smooth speed follow naturally. " +
            "Check brackets (like these), quotes \"here\", and fresh numbers: 48, 75%, & 2026."

    val stageTitles = listOf(
        1 to "Home Row Foundations",
        2 to "Top Row Reach",
        3 to "Bottom Row Flow",
        4 to "Shift & Capitals",
        5 to "Numbers & Digits",
        6 to "Punctuation & Rhythm",
        7 to "Symbols & Mastery",
    )

    val lessons: List<LessonDefinition> = listOf(
        // Stage 1: Home Row (1-6)
        LessonDefinition(1, 1, "Home Row Foundations", "Index Anchors: F & J", "f j",
            "fff jjj fff jjj fjf jfj ffjj jjff fj fj jf jf fff jjj fjf jfj ff jj fj jf", 94, 10),
        LessonDefinition(2, 1, "Home Row Foundations", "Middle Fingers: D & K", "d k",
            "ddd kkk dkf jdk fjdk dfjk ddkk kkdd fd jk kf dj dfk jkd fjdk dfjk", 94, 12),
        LessonDefinition(3, 1, "Home Row Foundations", "Ring Fingers: S & L", "s l",
            "sss lll asdf jkl; sldk fsl jls dsl ask lad sad fall lass dad flask", 94, 14),
        LessonDefinition(4, 1, "Home Row Foundations", "Pinkies: A & ;", "a ;",
            "aaa ;;; asdf jkl; a; a; sad; lad; fall; all; dad; ask; flasks; salad;", 95, 14),
        LessonDefinition(5, 1, "Home Row Foundations", "Inner Reach: G & H", "g h",
            "ggg hhh fgf jhj gash dash hash flash glad half shall hall shag flag", 95, 15),
        LessonDefinition(6, 1, "Home Row Foundations", "Home Row Checkpoint", "a-l ;",
            "glad dads ask; all half flasks fall; a sad lad had a glass; ash flag;", 95, 18),

        // Stage 2: Top Row (7-12)
        LessonDefinition(7, 2, "Top Row Reach", "Reaching E & I", "e i",
            "ded kik de ki feed life like desk side hide idea slide file kite lead", 95, 16),
        LessonDefinition(8, 2, "Top Row Reach", "Reaching R & U", "r u",
            "frf juj red rug run fun fur sure rule fire sure true fruit rush dusk", 95, 17),
        LessonDefinition(9, 2, "Top Row Reach", "Reaching T & Y", "t y",
            "ftf jyj try yet key tie sit day dry stay play lady tidy style light", 95, 18),
        LessonDefinition(10, 2, "Top Row Reach", "Reaching W & O", "w o",
            "sws lol low row owl wow two word work flow slow grow show town wood", 95, 18),
        LessonDefinition(11, 2, "Top Row Reach", "Reaching Q & P", "q p",
            "aqa ;p; pal tap cup pop quit quip plan path pure quiet equip spark", 95, 19),
        LessonDefinition(12, 2, "Top Row Reach", "Top + Home Checkpoint", "q-p a-;",
            "quiet people write stories quickly; playful owls glide past dark pines;", 95, 22),

        // Stage 3: Bottom Row (13-18)
        LessonDefinition(13, 3, "Bottom Row Flow", "Index Drop: V & M", "v m",
            "fvf jmj vim map jam move vast wave fame love hive trim calm form", 95, 20),
        LessonDefinition(14, 3, "Bottom Row Flow", "Middle Drop: C & ,", "c ,",
            "dcd k,k call, care, cool, pace, nice, rice, dock, rock, lace, fact", 95, 20),
        LessonDefinition(15, 3, "Bottom Row Flow", "Ring Drop: X & .", "x .",
            "sxs l.l six. mix. fox. next. text. flex. axis. exit. wax. box.", 95, 21),
        LessonDefinition(16, 3, "Bottom Row Flow", "Pinky Drop: Z & /", "z /",
            "aza ;/; zip zap zoo zone jazz fizz size haze quiz maze a/b c/d", 95, 21),
        LessonDefinition(17, 3, "Bottom Row Flow", "Inner Drop: B & N", "b n",
            "fbf jnj bin sun ban new nib burn bend note moon brown cabin stone", 95, 22),
        LessonDefinition(18, 3, "Bottom Row Flow", "Full Alphabet Checkpoint", "a-z",
            "the quick brown fox jumps over the lazy dog while calm winds blow by.", 96, 24),

        // Stage 4: Shift & Capitals (19-24)
        LessonDefinition(19, 4, "Shift & Capitals", "Left Hand Caps (Right Shift)", "A-G",
            "All Bees Can Dance Early For Gold. Calm Clouds Drift Across Farms.", 95, 22),
        LessonDefinition(20, 4, "Shift & Capitals", "Right Hand Caps (Left Shift)", "H-P",
            "Happy Hills Invite Jolly Kids Looking North Over Quiet Parks.", 95, 22),
        LessonDefinition(21, 4, "Shift & Capitals", "Names & Cities", "A-Z",
            "Maya visited Paris, Tokyo, Oslo, Lima, and Cairo during October.", 95, 24),
        LessonDefinition(22, 4, "Shift & Capitals", "Sentence Starters", "A-Z .",
            "Pack light. Walk slow. Notice small details. Rest your wrists often.", 96, 25),
        LessonDefinition(23, 4, "Shift & Capitals", "Title Case Practice", "A-Z",
            "TypeMaster OTG Builds Smooth Accuracy And Steady Daily Confidence.", 96, 26),
        LessonDefinition(24, 4, "Shift & Capitals", "Hard Mode: No Backspace", "A-Z",
            "Stay Calm, Breathe Deeply, And Type Each Clean Sentence Without Rushing.", 96, 26, allowBackspaceOverride = false),

        // Stage 5: Numbers & Digits (25-30)
        LessonDefinition(25, 5, "Numbers & Digits", "Left Digits: 1 2 3 4 5", "1-5",
            "11 22 33 44 55 123 234 345 451 524 15 24 31 42 53 12345 54321", 95, 20),
        LessonDefinition(26, 5, "Numbers & Digits", "Right Digits: 6 7 8 9 0", "6-0",
            "66 77 88 99 00 678 789 890 906 607 68 79 80 96 70 67890 09876", 95, 20),
        LessonDefinition(27, 5, "Numbers & Digits", "Dates & Times", "0-9 : /",
            "07:30 12:45 18:15 2026/04/19 1998/11/02 09:05 21:50 2025/08/31", 95, 22),
        LessonDefinition(28, 5, "Numbers & Digits", "Phone & Postal Patterns", "0-9 -",
            "555-0148 555-0192 94107 10012 404-200 73-84-91 800-555-0100", 95, 22),
        LessonDefinition(29, 5, "Numbers & Digits", "Mixed Words & Quantities", "a-z 0-9",
            "Pack 12 apples, 24 oranges, 6 loaves, 350 grams of oats, and 2 liters.", 96, 25),
        LessonDefinition(30, 5, "Numbers & Digits", "Numbers Checkpoint", "0-9",
            "Flight 408 leaves Gate 17 at 06:45 with 192 passengers on row 1 to 32.", 96, 26),

        // Stage 6: Punctuation & Rhythm (31-36)
        LessonDefinition(31, 6, "Punctuation & Rhythm", "Commas & Periods", ", .",
            "Slow down, stay calm, and breathe. Clean habits, practiced daily, last.", 96, 26),
        LessonDefinition(32, 6, "Punctuation & Rhythm", "Apostrophes & Contractions", "'",
            "It's easy when you don't rush. You'll find we're stronger every week.", 96, 26),
        LessonDefinition(33, 6, "Punctuation & Rhythm", "Colons & Semicolons", ": ;",
            "Rule one: stay steady; rule two: look ahead; rule three: trust the keys.", 95, 25),
        LessonDefinition(34, 6, "Punctuation & Rhythm", "Questions & Exclamations", "? !",
            "Ready to try? Great! Keep your pace smooth! Can you beat 30 WPM?", 95, 25),
        LessonDefinition(35, 6, "Punctuation & Rhythm", "Quotes & Hyphens", "\" -",
            "\"Slow is smooth,\" she said, \"and smooth becomes fast\" -- well-earned!", 95, 24),
        LessonDefinition(36, 6, "Punctuation & Rhythm", "Punctuation Hard Mode", ",.;:'\"?!",
            "\"Wait,\" asked Maya, \"are you packed?\" Yes; snacks, maps, and water!", 96, 27, allowBackspaceOverride = false),

        // Stage 7: Symbols & Mastery (37-42)
        LessonDefinition(37, 7, "Symbols & Mastery", "Parens & Brackets", "( ) [ ]",
            "(calm) [note] (step 1) [ok] fn(a, b) list[0] (read, type, repeat)", 94, 22),
        LessonDefinition(38, 7, "Symbols & Mastery", "Math & Operators", "+ - = *",
            "12 + 8 = 20; 9 * 6 = 54; 100 - 37 = 63; ratio = (a + b) / 2;", 94, 22),
        LessonDefinition(39, 7, "Symbols & Mastery", "Email & Web Symbols", "@ # . /",
            "hello@typemaster.app #otg-typing https://example.com/guide/start", 95, 24),
        LessonDefinition(40, 7, "Symbols & Mastery", "Currency & Percent", "$ % &",
            "Save $24.50 (15% off) on cables & adapters; total due: $138.90.", 95, 24),
        LessonDefinition(41, 7, "Symbols & Mastery", "Code Flow Drill", "{ } _ < >",
            "if (wpm >= 40 && acc > 96.0) { unlock_badge(\"speed_pro\"); }", 94, 24),
        LessonDefinition(42, 7, "Symbols & Mastery", "Grand Mastery Trial", "All Keys",
            "Mastery [2026]: type \"cleanly\", hold 97%+ accuracy & 40 WPM -- no rush!", 97, 35, allowBackspaceOverride = false),
    )

    fun lessonById(id: Int): LessonDefinition? = lessons.firstOrNull { it.id == id }
}
