package cn.youshu

import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import org.junit.*
import org.junit.Assert.*

class LedgerTest {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val db = Ledger(context, null)
    val day = LocalDate.of(2024, 2, 29)

    fun bill(t: Int = 1, v: Long = 100, cat: Long = if (t == 1) 1 else 13) =
        Bill(0, t, v, cat, day, "中文,行\n\"注\"")

    @After
    fun clear() {
        db.close()
    }

    @Test
    fun inputs() {
        listOf(
                "",
                "0",
                "0.00",
                "-1",
                "1.001",
                "1.",
                "1e9",
                "1,2",
                " 1",
                "1000000000000",
                "92233720368547758.08",
            )
            .forEach { assertNull(cents(it)) }
        assertEquals(1L, cents("0.01"))
        assertEquals(MAX_CENTS, cents("999999999999.99"))
        assertEquals("33.3%", 1L.percent(3))
    }

    @Test
    fun boundaries() {
        val p = Period(1, LocalDate.of(2025, 1, 1))
        assertEquals("2024-12-30", p.start.toString())
        assertEquals("2025-01-05", p.end.toString())
        assertEquals(3, p.days(p.day))
        assertEquals(0, p.days(day))
        assertEquals(29, Period(2, day).days(day))
        assertEquals(366, Period(3, day).days(day.plusYears(1)))
        assertEquals("2024-03-01", Period(2, day).move(1).day.toString())
        assertEquals("0.33", Totals(100).average(3))
        assertEquals("—", Totals().average(0))
    }

    @Test
    fun ledger() {
        assertEquals(18, db.cats().size)
        assertEquals(Totals(), db.totals(Period()))
        db.save(bill())
        db.save(bill(2, 175))
        val p = Period(2, day)
        assertEquals(Totals(100, 175, 2), db.totals(p))
        assertEquals(75L, db.totals(p).balance)
        assertEquals(1, db.bills(day, day, 2).size)
        val series = buckets(p, db.bills())
        assertEquals(29, series.size)
        assertEquals(Totals(), series.first().totals)
        assertEquals(db.totals(p), series.last().totals)
        assertEquals(db.totals(p), buckets(Period(3, day), db.bills())[1].totals)
        val b = db.bills().last()
        assertThrows(Exception::class.java) { db.save(b.copy(type = 2)) }
        db.save(b.copy(type = 2, cat = 13, amount = 550))
        assertEquals(725L, db.totals(p).balance)
        db.remove(b.id)
        assertEquals(1, db.bills().size)
    }

    @Test
    fun categories() {
        db.change(Cat(0, 1, "测试", 2, 22))
        val a = db.cats().single { it.name == "测试" }
        db.swap(a, db.cats().first())
        assertEquals(a.id, db.cats().first().id)
        db.save(bill(cat = a.id))
        db.change(a.copy(enabled = false, name = "已更名"))
        assertEquals(1, db.bills().size)
        assertEquals("已更名", db.cats().find { it.id == a.id }!!.name)
        assertThrows(Exception::class.java) { db.save(bill(cat = a.id)) }
        assertThrows(Exception::class.java) { db.drop(a.id) }
        db.remove(db.bills().first().id)
        assertThrows(Exception::class.java) { db.drop(a.id) }
        db.change(Cat(0, 2, "临时", 3, 55))
        db.drop(db.cats().last().id)
        assertEquals(19, db.cats().size)
    }

    @Test
    fun csv() {
        val stream = ByteArrayOutputStream()
        writeCsv(stream, db.cats(), listOf(bill(), bill().copy(note = " =SUM(1,2)")))
        val text = stream.toString("UTF-8")
        assertTrue(text.startsWith("\uFEFF"))
        assertTrue(text.contains("\"中文,行\n\"\"注\"\"\""))
        assertTrue(text.contains("' =SUM(1,2)"))
        assertEquals("\"'@x\"", csvCell("@x"))
    }

    @Test
    fun encrypted() {
        db.save(bill())
        db.theme(2)
        db.setAutoCategory(true)
        val b = db.book()
        val pw = java.util.UUID.randomUUID().toString()
        val bytes = Archive.seal(b, pw)
        assertEquals(b, Archive.open(bytes.inputStream(), pw))
        assertThrows(Exception::class.java) { Archive.open(bytes.inputStream(), pw + "x") }
        bytes[40] = (bytes[40].toInt() xor 1).toByte()
        assertThrows(Exception::class.java) { Archive.open(bytes.inputStream(), pw) }
        bytes[3] = 51
        assertThrows(Archive.Version::class.java) { Archive.open(bytes.inputStream(), pw) }
    }

    @Test
    fun atomicRecovery() {
        db.save(bill())
        val b = db.book()
        assertThrows(Exception::class.java) { db.restore(b.copy(bills = b.bills + b.bills)) }
        assertEquals(b.bills, db.bills())
        assertFalse(db.hasCopy())
        db.restore(b.copy(bills = emptyList(), theme = 2))
        assertTrue(db.hasCopy())
        assertTrue(db.bills().isEmpty())
        db.restore(db.previous())
        assertEquals(b.bills, db.bills())
        assertEquals(0, db.theme())
        assertThrows(Exception::class.java) {
            db.atomic {
                db.save(bill())
                error("interrupt")
            }
        }
        assertEquals(b.bills, db.bills())
    }

    @Test
    fun migration() {
        val file = "migration-${System.nanoTime()}.db"
        context.openOrCreateDatabase(file, 0, null).use {
            db.createV1(it)
            it.execSQL("INSERT INTO bill_record VALUES(1,1,999,1,'2024-02-29','旧',1,2)")
            it.version = 1
        }
        repeat(2) {
            Ledger(context, file).use {
                assertEquals(999L, it.bills().single().amount)
                assertEquals(18, it.cats().size)
                assertTrue(it.cats().first().used)
            }
        }
        context.deleteDatabase(file)
    }

    @Test
    fun large() {
        val sample =
            db.book().copy(bills = List(10000) { bill().copy(id = it + 1L, note = "测".repeat(80)) })
        db.restore(sample)
        val start = System.nanoTime()
        assertEquals(10000, db.bills(day, day).size)
        assertEquals(1000000L, db.totals(Period(3, day)).out)
        android.util.Log.i(
            "YSbench",
            "10k read and totals ms=" + (System.nanoTime() - start) / 1000000,
        )
        db.restore(sample.copy(bills = emptyList()))
        assertEquals(10000, db.previous().bills.size)
    }

    @Test
    fun upgradeFromV2() {
        val file = "upgrade-${System.nanoTime()}.db"
        context.openOrCreateDatabase(file, 0, null).use {
            db.createV1(it)
            db.onUpgrade(it, 1, 2)
            it.execSQL("UPDATE settings SET theme=2")
            it.execSQL("UPDATE bill_category SET enabled=0 WHERE id=2")
            it.execSQL("INSERT INTO bill_record VALUES(1,1,321,1,'2024-02-29','原账单',1,2)")
            it.version = 2
        }
        Ledger(context, file).use {
            assertEquals(3, it.readableDatabase.version)
            assertFalse(it.autoCategory())
            assertEquals(2, it.theme())
            assertFalse(it.cats().single { c -> c.id == 2L }.enabled)
            assertEquals("原账单", it.bills().single().note)
            assertEquals(-321L, it.allTotals().balance)
            it.setAutoCategory(true)
        }
        Ledger(context, file).use { assertTrue(it.autoCategory()) }
        context.deleteDatabase(file)
    }

    @Test
    fun lifetimeAndPreference() {
        assertEquals(Totals(), db.allTotals())
        db.save(bill(2, 700).copy(date = day.minusYears(1)))
        db.save(bill(1, 245))
        assertEquals(Totals(245, 700, 2), db.allTotals())
        assertEquals(455L, db.allTotals().balance)
        db.setAutoCategory(true)
        val book = db.book()
        assertTrue(book.autoCategory)
        db.save(db.bills().first().copy(amount = 935))
        assertEquals(-235L, db.allTotals().balance)
        db.remove(db.bills().first().id)
        assertEquals(700L, db.allTotals().balance)
        db.setAutoCategory(false)
        db.restore(Archive.decode(Archive.encode(book)))
        assertTrue(db.autoCategory())
        assertEquals(455L, db.allTotals().balance)
        db.restore(db.previous())
        assertFalse(db.autoCategory())
        assertEquals(700L, db.allTotals().balance)
    }
}
