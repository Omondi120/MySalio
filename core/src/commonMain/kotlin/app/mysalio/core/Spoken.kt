package app.mysalio.core

/** A purchase as said out loud. Anything not heard is null, so the form keeps what it had. */
data class SpokenSpending(
    val amount: Long?,
    val catId: String?,
    /** "M-Pesa", "Cash" or "Bank", as stored. */
    val method: String?,
    /** ISO date, never after today. */
    val date: String?,
    /** What it was: the words left once the amount, the day and how it was paid are taken out. */
    val note: String?,
)

/**
 * Reads a spoken purchase in English, Kiswahili or a mix: "Chapati 150, M-Pesa", "Jana nilitumia mia tatu kwa matatu".
 * Word lists only: nothing is sent anywhere. It only fills in a form, and the person checks it before saving.
 */
object Spoken {
    private class Word(val text: String, val raw: String)

    private val MPESA = setOf("mpesa", "till", "paybill")
    private val CASH = setOf("cash", "taslimu", "keshi")
    private val BANK = setOf("bank", "benki", "card", "kadi", "visa", "mastercard", "kcb", "equity")
    private val CURRENCY = setOf("ksh", "kshs", "kes", "sh", "shs", "bob", "shilling", "shillings", "shilingi")
    /** A number before one of these is a size or a time, not money. */
    private val UNITS = setOf("ml", "l", "litre", "litres", "liter", "liters", "lita", "kg", "kgs", "kilo", "kilos", "g", "gram", "grams", "gb", "mb", "gigs", "minutes", "hours", "days", "am", "pm")
    /** "3 at 20 each": the total wasn't said, so don't guess it. */
    private val EACH = setOf("each", "apiece", "kila")

    private val DAYS_AGO = mapOf("today" to 0, "leo" to 0, "tonight" to 0, "yesterday" to 1, "jana" to 1, "juzi" to 2)
    /** 0 = Monday … 6 = Sunday. */
    private val WEEKDAYS = mapOf(
        "monday" to 0, "tuesday" to 1, "wednesday" to 2, "thursday" to 3, "friday" to 4, "saturday" to 5, "sunday" to 6,
        "jumatatu" to 0, "jumanne" to 1, "jumatano" to 2, "alhamisi" to 3, "ijumaa" to 4, "jumamosi" to 5, "jumapili" to 6,
    )

    /** Joining words: dropped at the ends of the note and next to anything taken out of it. */
    private val FILLER = setOf(
        "i", "ve", "have", "just", "a", "an", "the", "for", "on", "of", "at", "by", "with", "using", "via", "from", "in", "to", "and", "was", "is", "it", "cost", "about",
        "spent", "spend", "paid", "pay", "bought", "buy", "add", "log", "record", "used", "worth", "please", "last",
        "nilitumia", "nimetumia", "nilinunua", "nimenunua", "nililipa", "nimelipa", "nilipa", "ongeza", "rekodi", "tumia", "lipa", "kwa", "ya", "wa", "za", "la", "na", "ni", "kwenye", "pesa",
    )

    private val ONES = mapOf(
        "one" to 1L, "two" to 2L, "three" to 3L, "four" to 4L, "five" to 5L, "six" to 6L, "seven" to 7L, "eight" to 8L, "nine" to 9L,
        "ten" to 10L, "eleven" to 11L, "twelve" to 12L, "thirteen" to 13L, "fourteen" to 14L, "fifteen" to 15L, "sixteen" to 16L,
        "seventeen" to 17L, "eighteen" to 18L, "nineteen" to 19L,
    )
    private val TENS = mapOf(
        "twenty" to 20L, "thirty" to 30L, "forty" to 40L, "fifty" to 50L, "sixty" to 60L, "seventy" to 70L, "eighty" to 80L, "ninety" to 90L,
    )
    private val SW_ONES = mapOf(
        "moja" to 1L, "mbili" to 2L, "tatu" to 3L, "nne" to 4L, "tano" to 5L, "sita" to 6L, "saba" to 7L, "nane" to 8L, "tisa" to 9L,
    )
    private val SW_TENS = mapOf(
        "kumi" to 10L, "ishirini" to 20L, "thelathini" to 30L, "arobaini" to 40L, "arubaini" to 40L, "hamsini" to 50L, "sitini" to 60L,
        "sabini" to 70L, "themanini" to 80L, "tisini" to 90L,
    )
    private val SW_THOUSAND = setOf("elfu", "alfu", "ngiri")
    private val EN_THOUSAND = setOf("thousand", "thou", "k")

    /** Everyday words for the built-in categories; the longest phrase wins ("mama mboga" is food, "mama" is family). */
    private val CATEGORY_WORDS = mapOf(
        "food" to "food chakula chapati chapo lunch dinner breakfast supper snack snacks chai tea coffee kahawa bread mkate milk maziwa ugali unga rice wali mchele beans maharagwe " +
            "ndengu githeri pilau nyama meat beef chicken kuku fish samaki egg eggs mayai sukuma mboga vegetables fruit fruits matunda ndizi mandazi mutura smokie smokies sausage chips fries " +
            "pizza burger soda juice water maji sugar sukari groceries grocery supermarket naivas carrefour quickmart kfc java restaurant hoteli kibanda mama_mboga",
        "transport" to "transport usafiri matatu mat fare nauli boda bodaboda boda_boda uber bolt taxi teksi bus basi train treni sgr tuktuk tuk_tuk fuel petrol diesel mafuta_ya_gari parking flight",
        "airtime" to "airtime data bundle bundles vocha credo credit bando wifi internet safaricom airtel",
        "household" to "household soap sabuni tissue detergent omo gas gesi charcoal makaa bleach broom ufagio bulb mop cleaning usafi",
        "personal" to "personal haircut kinyozi barber salon saloon clothes nguo shoes viatu toiletries lotion perfume makeup nails gym",
        "entertainment" to "entertainment burudani movie movies cinema netflix showmax spotify beer bia drinks club party concert game games",
        "family" to "family familia mum mom mama dad baba brother sister kaka dada shosho guka nyanya_yangu parents wazazi school_fees fees karo",
        "health" to "health afya hospital hospitali doctor daktari clinic kliniki medicine dawa pharmacy chemist dentist lab",
    ).flatMap { (id, words) -> words.split(' ').map { it.replace('_', ' ').split(' ') to id } }

    private val LONGEST_PHRASE = CATEGORY_WORDS.maxOf { it.first.size }

    /** [categories]: the ids and names on offer, so the person's own categories can be said by name. [today] is ISO. */
    fun parse(said: String, categories: List<Pair<String, String>>, today: String): SpokenSpending {
        val words = words(said)
        val taken = BooleanArray(words.size)

        var method: String? = null
        for ((i, w) in words.withIndex()) {
            val m = when (w.text) { in MPESA -> "M-Pesa"; in CASH -> "Cash"; in BANK -> "Bank"; else -> null } ?: continue
            if (method == null) method = m
            taken[i] = true
        }

        var date: String? = null
        for (i in words.indices) {
            val back = DAYS_AGO[words[i].text] ?: WEEKDAYS[words[i].text]?.let { daysSince(it, today) }
                ?: if (words[i].text == "night" && i > 0 && words[i - 1].text == "last") 1 else continue
            if (date == null) date = Dates.addDays(today, -back)
            taken[i] = true
        }

        val amount = amount(words, taken)

        val names = categories.map { (id, name) -> words(name).map { it.text } to id }.filter { it.first.isNotEmpty() }
        val offered = categories.map { it.first }.toSet()
        val catId = category(words, names) ?: category(words, CATEGORY_WORDS.filter { it.second in offered })

        // What's left is the note, without the joining words that led into what was taken out
        for (i in words.indices) if (!taken[i] && words[i].text in FILLER && (i == 0 || taken[i - 1])) taken[i] = true
        for (i in words.indices.reversed()) if (!taken[i] && words[i].text in FILLER && (i == words.lastIndex || taken[i + 1])) taken[i] = true
        val left = words.filterIndexed { i, _ -> !taken[i] }
        val onlyTheCategory = names.any { (name, id) -> id == catId && name == left.map { it.text } }
        val note = left.joinToString(" ") { it.raw }.takeIf { it.isNotEmpty() && !onlyTheCategory }
            ?.replaceFirstChar { it.uppercase() }?.take(60)?.trim()

        return SpokenSpending(amount, catId, method, date, note)
    }

    private fun daysSince(weekday: Int, today: String): Int {
        val now = ((Dates.parse(today) + 3) % 7).toInt() // 1970-01-01 was a Thursday
        return (now - weekday + 7) % 7
    }

    /** Split into words, with the ways M-Pesa and amounts get written down made the same ("m pesa", "Ksh1,500/="). */
    private fun words(said: String): List<Word> {
        val text = said
            .replace(Regex("""\b(em|m)[\s-]*pesa\b""", RegexOption.IGNORE_CASE), "mpesa")
            .replace(Regex("""(\d),(?=\d{3}(?!\d))"""), "$1")
            .replace(Regex("""(\d)\.\d{2}(?!\d)"""), "$1")                        // cents
            .replace(Regex("""(\d)(?=(ksh|kes|bob|sh|k|ml|kg|gb|mb|l|g)\b)""", RegexOption.IGNORE_CASE), "$1 ")
            .replace(Regex("""\b(kshs?|kes|shs?)\.?(?=\d)""", RegexOption.IGNORE_CASE), "$1 ")
        return Regex("""\d+\.\d+|[\p{L}\d]+""").findAll(text).map { Word(it.value.lowercase(), it.value) }.toList()
    }

    private class Number(val start: Int, val end: Int, val value: Long)

    /** The number said with a currency, or else the largest one ("2 sodas 120"). Marks every number used as taken. */
    private fun amount(words: List<Word>, taken: BooleanArray): Long? {
        val found = mutableListOf<Number>()
        var i = 0
        while (i < words.size) {
            val n = if (taken[i]) null else number(words, i)
            if (n == null) { i++; continue }
            if (words.getOrNull(n.end)?.text !in UNITS) found += n
            i = n.end
        }
        val priced = found.filter { words.getOrNull(it.end)?.text in CURRENCY || words.getOrNull(it.start - 1)?.text in CURRENCY }
        val best = (priced.ifEmpty { found }).maxByOrNull { it.value }?.takeIf { it.value in 1..999_999_999 }
        for (k in words.indices) if (words[k].text in CURRENCY) taken[k] = true
        if (best == null) return null
        for (k in best.start until best.end) taken[k] = true
        return if (words.any { it.text in EACH }) null else best.value
    }

    private fun number(words: List<Word>, at: Int): Number? =
        digits(words, at) ?: english(words, at) ?: swahili(words, at)

    private fun digits(words: List<Word>, at: Int): Number? {
        val n = words[at].text.toDoubleOrNull()?.takeIf { words[at].text[0].isDigit() } ?: return null
        return when (words.getOrNull(at + 1)?.text) {
            in EN_THOUSAND -> Number(at, at + 2, (n * 1000 + 0.5).toLong())
            "hundred" -> Number(at, at + 2, (n * 100 + 0.5).toLong())
            else -> Number(at, at + 1, n.toLong())
        }
    }

    /** "two hundred and fifty", "fifteen hundred", "a thousand", and the everyday "one fifty" (150), "two twenty five" (225). */
    private fun english(words: List<Word>, at: Int): Number? {
        fun w(i: Int) = words.getOrNull(i)?.text
        fun small(i: Int): Pair<Long, Int>? = TENS[w(i)]?.let { t ->
            ONES[w(i + 1)]?.takeIf { it < 10 }?.let { t + it to i + 2 } ?: (t to i + 1)
        } ?: ONES[w(i)]?.let { it to i + 1 }

        val article = w(at) == "a" && (w(at + 1) == "hundred" || w(at + 1) in EN_THOUSAND)
        var (n, i) = if (article) 1L to at + 1 else small(at) ?: return null
        if (!article && n < 10 && (w(i) in TENS || (ONES[w(i)] ?: 0) >= 10)) {
            val (rest, end) = small(i)!!
            return Number(at, end, n * 100 + rest)
        }
        var total = 0L
        while (true) {
            when {
                w(i) == "hundred" -> { n = n.coerceAtLeast(1) * 100; i++ }
                w(i) in EN_THOUSAND -> { total += n.coerceAtLeast(1) * 1000; n = 0; i++ }
                total == 0L && n < 100 -> break
                else -> {
                    // After a hundred or thousand: "and fifty", "five hundred"
                    val (more, end) = small(if (w(i) == "and") i + 1 else i) ?: break
                    if (n % 100 != 0L) break
                    n += more
                    i = end
                }
            }
        }
        return Number(at, i, total + n)
    }

    /** "mia tatu hamsini" (350), "elfu mbili mia tano" (2,500), "ishirini na tano" (25), "elfu kumi na tano" (15,000). */
    private fun swahili(words: List<Word>, at: Int): Number? {
        fun w(i: Int) = words.getOrNull(i)?.text
        fun small(i: Int): Pair<Long, Int>? = SW_TENS[w(i)]?.let { t ->
            SW_ONES[w(i + 2)]?.takeIf { w(i + 1) == "na" }?.let { t + it to i + 3 } ?: (t to i + 1)
        } ?: SW_ONES[w(i)]?.let { it to i + 1 }
        // How many thousands or hundreds; speech-to-text may write it as a digit ("mia 3")
        fun count(i: Int): Pair<Long, Int> = small(i) ?: w(i)?.toLongOrNull()?.takeIf { it in 1..99 }?.let { it to i + 1 } ?: (1L to i)

        var total = 0L
        var i = at
        fun skipNa() = if (i > at && w(i) == "na") i + 1 else i
        if (w(i) in SW_THOUSAND) { val (c, end) = count(i + 1); total += c * 1000; i = end }
        val h = skipNa()
        if (w(h) == "mia") {
            // One digit only, so "mia hamsini" is 150 and not fifty hundreds
            val c = SW_ONES[w(h + 1)] ?: w(h + 1)?.toLongOrNull()?.takeIf { it in 1..9 }
            total += (c ?: 1) * 100
            i = if (c != null) h + 2 else h + 1
        }
        small(skipNa())?.let { (n, end) -> total += n; i = end }
        return if (i > at) Number(at, i, total) else null
    }

    /** The first category named; at each word the longest phrase wins. */
    private fun category(words: List<Word>, phrases: List<Pair<List<String>, String>>): String? {
        val longest = maxOf(LONGEST_PHRASE, phrases.maxOfOrNull { it.first.size } ?: 0)
        for (i in words.indices) for (len in minOf(longest, words.size - i) downTo 1) {
            val here = words.subList(i, i + len).map { it.text }
            val hit = phrases.firstOrNull { it.first == here }
                ?: phrases.firstOrNull { len == 1 && it.first.size == 1 && here[0] == it.first[0] + "s" }
            if (hit != null) return hit.second
        }
        return null
    }
}
