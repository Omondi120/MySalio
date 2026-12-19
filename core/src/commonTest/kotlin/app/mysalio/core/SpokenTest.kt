package app.mysalio.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpokenTest {
    private val cats = listOf(
        "food" to "Food", "transport" to "Transport", "airtime" to "Airtime & data", "household" to "Household", "personal" to "Personal",
        "entertainment" to "Entertainment", "family" to "Family support", "health" to "Health", "other" to "Other", "c1" to "Dog food",
    )
    private val today = "2026-12-19" // a Saturday

    private fun hear(said: String) = Spoken.parse(said, cats, today)
    private fun amount(said: String) = hear(said).amount

    @Test fun englishPurchase() =
        assertEquals(SpokenSpending(150, "food", "M-Pesa", null, "Chapati"), hear("Chapati 150, M-Pesa"))

    @Test fun kiswahiliPurchase() =
        assertEquals(SpokenSpending(300, "transport", null, "2026-12-18", "Matatu"), hear("Jana nilitumia mia tatu kwa matatu"))

    @Test fun wholeSentences() {
        assertEquals(SpokenSpending(200, "transport", "Cash", "2026-12-18", "Matatu fare to town"),
            hear("I paid 200 bob for matatu fare to town yesterday with cash"))
        assertEquals(SpokenSpending(250, "food", "M-Pesa", "2026-12-19", "Mama mboga"),
            hear("leo nimelipa mama mboga mia mbili hamsini kwa mpesa"))
        assertEquals(SpokenSpending(1200, "food", "Bank", null, "Lunch with Mary"), hear("Lunch with Mary KSh 1,200 by card"))
    }

    @Test fun digits() {
        assertEquals(1500, amount("shoes 1,500"))
        assertEquals(1500, amount("shoes 1.5k"))
        assertEquals(2000, amount("shoes 2 thousand"))
        assertEquals(150, amount("lunch Ksh150.00"))
        assertEquals(150, amount("lunch 150/="))
        assertEquals(1234567, amount("1,234,567"))
    }

    @Test fun englishNumberWords() {
        assertEquals(150, amount("lunch one fifty"))
        assertEquals(225, amount("lunch two twenty five"))
        assertEquals(250, amount("two hundred and fifty for lunch"))
        assertEquals(1500, amount("fifteen hundred"))
        assertEquals(1550, amount("one thousand five hundred and fifty"))
        assertEquals(100, amount("a hundred bob"))
        assertEquals(1000, amount("a thousand shillings"))
        assertEquals(25, amount("twenty five"))
        assertEquals(15000, amount("fifteen thousand"))
    }

    @Test fun kiswahiliNumberWords() {
        assertEquals(100, amount("mia"))
        assertEquals(100, amount("mia moja"))
        assertEquals(150, amount("mia hamsini"))
        assertEquals(150, amount("mia moja na hamsini"))
        assertEquals(350, amount("mia tatu hamsini"))
        assertEquals(375, amount("mia tatu sabini na tano"))
        assertEquals(300, amount("mia 3"))
        assertEquals(25, amount("ishirini na tano"))
        assertEquals(1000, amount("elfu"))
        assertEquals(2500, amount("elfu mbili mia tano"))
        assertEquals(2500, amount("elfu mbili na mia tano"))
        assertEquals(15000, amount("elfu kumi na tano"))
    }

    @Test fun picksTheMoney() {
        assertEquals(120, amount("2 sodas 120"))
        assertEquals(60, amount("water 500 ml 60"))
        assertEquals(99, amount("5gb bundle 99 bob"))
        assertEquals(50, amount("room 204 tea 50 bob"))
        assertNull(amount("3 chapatis at 20 each")) // the total wasn't said
        assertNull(amount("matatu")) // "tatu" inside a word isn't 3
        assertNull(amount("0"))
    }

    @Test fun days() {
        assertEquals("2026-12-17", hear("juzi chai 50").date)
        assertEquals("2026-12-18", hear("beer 300 last night").date)
        assertEquals("2026-12-14", hear("lunch 200 on Monday").date)
        assertEquals("2026-12-13", hear("Jumapili chai 50").date)
        assertEquals("2026-12-19", hear("Saturday lunch 200").date)
        assertNull(hear("lunch 200").date)
    }

    @Test fun categoriesByName() {
        assertEquals("c1", hear("dog food 900").catId) // the person's own category, before the built-in word
        assertNull(hear("dog food 900").note)
        assertEquals("food", hear("mama mboga 100").catId)
        assertEquals("family", hear("mama 1000").catId)
        assertEquals("food", hear("3 chapatis 60").catId)
        assertNull(hear("something 60").catId)
        // A hidden category isn't offered, so it isn't picked
        assertNull(Spoken.parse("uber 500", listOf("food" to "Food"), today).catId)
    }

    @Test fun nothingHeard() = assertEquals(SpokenSpending(null, null, null, null, null), hear(""))
}
