package cn.youshu

import android.content.Context
import android.database.Cursor
import android.database.sqlite.*
import java.time.LocalDate

class Ledger(context: Context, name: String? = "ledger.db") :
    SQLiteOpenHelper(context, name, null, 3) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        createV1(db)
        onUpgrade(db, 1, 3)
    }

    internal fun createV1(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE bill_category(
            id INTEGER PRIMARY KEY AUTOINCREMENT,type INTEGER NOT NULL CHECK(type IN(1,2)),
            name TEXT NOT NULL CHECK(length(trim(name))>0), icon INTEGER NOT NULL CHECK(icon BETWEEN 0 AND 17),
            sort_order INTEGER NOT NULL,enabled INTEGER NOT NULL CHECK(enabled IN(0,1)),
            created_at INTEGER NOT NULL,updated_at INTEGER NOT NULL,UNIQUE(type,name),UNIQUE(id,type))"""
        )
        db.execSQL(
            """CREATE TABLE bill_record(
            id INTEGER PRIMARY KEY AUTOINCREMENT,type INTEGER NOT NULL,
            amount INTEGER NOT NULL CHECK(typeof(amount)='integer' AND amount BETWEEN 1 AND $MAX_CENTS),
            category_id INTEGER NOT NULL,bill_date TEXT NOT NULL CHECK(length(bill_date)=10),
            remark TEXT NOT NULL,created_at INTEGER NOT NULL,updated_at INTEGER NOT NULL,
            FOREIGN KEY(category_id,type) REFERENCES bill_category(id,type) ON DELETE RESTRICT)"""
        )
        db.execSQL("CREATE INDEX dates ON bill_record(bill_date DESC,created_at DESC)")
        db.execSQL("CREATE INDEX kinds ON bill_record(type,bill_date)")
        db.execSQL("CREATE INDEX categories ON bill_record(category_id,bill_date)")
        db.execSQL(
            "CREATE TABLE settings(id INTEGER PRIMARY KEY CHECK(id=1),theme INTEGER NOT NULL CHECK(theme BETWEEN 0 AND 2),previous BLOB)"
        )
        db.execSQL("INSERT INTO settings VALUES(1,0,NULL)")
        val now = System.currentTimeMillis()
        defaultNames.forEachIndexed { i, s ->
            db.execSQL(
                "INSERT INTO bill_category VALUES(?,?,?,?,?,1,?,?)",
                arrayOf(i + 1, if (i < 12) 1 else 2, s, i, i, now, now),
            )
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        check(old in 1 until new && new in 2..3)
        if (old < 2) migrateToV2(db)
        if (old < 3 && new >= 3) {
            db.execSQL(
                "ALTER TABLE settings ADD COLUMN auto_category INTEGER NOT NULL DEFAULT 0 CHECK(auto_category IN (0,1))"
            )
        }
    }

    private fun migrateToV2(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE bill_category ADD COLUMN used INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "UPDATE bill_category SET used=1 WHERE id IN(SELECT category_id FROM bill_record)"
        )
        for (op in listOf("INSERT", "UPDATE OF category_id")) {
            db.execSQL(
                """CREATE TRIGGER mark${op.first()} AFTER $op ON bill_record BEGIN
                UPDATE bill_category SET used=1 WHERE id=NEW.category_id AND used=0; END"""
            )
        }
    }

    private val db
        get() = writableDatabase

    fun <T> atomic(block: () -> T): T {
        val d = db
        d.beginTransaction()
        try {
            return block().also { d.setTransactionSuccessful() }
        } finally {
            d.endTransaction()
        }
    }

    private fun <T> read(sql: String, vararg args: String, row: (Cursor) -> T) =
        db.rawQuery(sql, arrayOf(*args)).use { buildList { while (it.moveToNext()) add(row(it)) } }

    fun cats() =
        read("SELECT * FROM bill_category ORDER BY type,sort_order,id") {
            Cat(
                it.getLong(0),
                it.getInt(1),
                it.getString(2),
                it.getInt(3),
                it.getInt(4),
                it.getInt(5) == 1,
                it.getLong(6),
                it.getLong(7),
                it.getInt(8) == 1,
            )
        }

    fun bills(from: LocalDate = firstDay, to: LocalDate = lastDay, type: Int = 0) =
        read(
            "SELECT * FROM bill_record WHERE bill_date BETWEEN ? AND ? AND (?='0' OR type=?) ORDER BY bill_date DESC,created_at DESC,id DESC",
            from.toString(),
            to.toString(),
            type.toString(),
            type.toString(),
        ) {
            Bill(
                it.getLong(0),
                it.getInt(1),
                it.getLong(2),
                it.getLong(3),
                LocalDate.parse(it.getString(4)),
                it.getString(5),
                it.getLong(6),
                it.getLong(7),
            )
        }

    fun totals(p: Period) = totalsBetween(p.start, p.end)

    fun allTotals() = totalsBetween(firstDay, lastDay)

    private fun totalsBetween(start: LocalDate, end: LocalDate) =
        read(
                "SELECT type,sum(amount),count(*) FROM bill_record WHERE bill_date BETWEEN ? AND ? GROUP BY type",
                start.toString(),
                end.toString(),
            ) {
                Triple(it.getInt(0), it.getLong(1), it.getInt(2))
            }
            .fold(Totals()) { a, (t, v, n) ->
                Totals(if (t == 1) v else a.out, if (t == 2) v else a.inc, a.count + n)
            }

    fun save(b: Bill) = atomic {
        require(
            b.date in firstDay..LocalDate.now() && b.amount in 1..MAX_CENTS && b.note.length <= 4096
        )
        val category = cats().single { it.id == b.cat && it.type == b.type }
        require(
            category.enabled ||
                read("SELECT category_id FROM bill_record WHERE id=?", b.id.toString()) {
                        it.getLong(0)
                    }
                    .singleOrNull() == b.cat
        )
        if (b.id == 0L) insert(b.copy(id = 0))
        else {
            db.execSQL(
                "UPDATE bill_record SET type=?,amount=?,category_id=?,bill_date=?,remark=?,updated_at=? WHERE id=?",
                arrayOf(
                    b.type,
                    b.amount,
                    b.cat,
                    b.date.toString(),
                    b.note,
                    System.currentTimeMillis(),
                    b.id,
                ),
            )
            check(read("SELECT changes()") { it.getInt(0) }.single() == 1)
        }
        // SQLite integer SUM aborts on overflow. Bound the whole book before commit.
        checkTotal()
    }

    private fun checkTotal() {
        read("SELECT sum(amount) FROM bill_record") { it.getLong(0) }
    }

    private fun insert(b: Bill) =
        db.execSQL(
            "INSERT INTO bill_record VALUES(?,?,?,?,?,?,?,?)",
            arrayOf(
                b.id.takeIf { it > 0 },
                b.type,
                b.amount,
                b.cat,
                b.date.toString(),
                b.note,
                b.created,
                b.updated,
            ),
        )

    fun remove(id: Long) = atomic { db.execSQL("DELETE FROM bill_record WHERE id=?", arrayOf(id)) }

    private fun add(c: Cat) =
        db.execSQL(
            "INSERT INTO bill_category VALUES(?,?,?,?,?,?,?,?,?)",
            arrayOf(
                c.id.takeIf { it > 0 },
                c.type,
                c.name,
                c.icon,
                c.order,
                if (c.enabled) 1 else 0,
                c.created,
                c.updated,
                if (c.used) 1 else 0,
            ),
        )

    fun change(c: Cat) = atomic {
        require(c.name.isNotBlank() && c.name.length <= 20)
        if (c.id == 0L) add(c)
        else
            db.execSQL(
                "UPDATE bill_category SET name=?,icon=?,sort_order=?,enabled=?,updated_at=? WHERE id=? AND type=?",
                arrayOf(
                    c.name,
                    c.icon,
                    c.order,
                    if (c.enabled) 1 else 0,
                    System.currentTimeMillis(),
                    c.id,
                    c.type,
                ),
            )
    }

    fun swap(a: Cat, b: Cat) = atomic {
        change(a.copy(order = b.order))
        change(b.copy(order = a.order))
    }

    fun drop(id: Long) = atomic {
        require(id > 18 && !cats().single { it.id == id }.used)
        db.execSQL("DELETE FROM bill_category WHERE id=?", arrayOf(id))
    }

    fun theme() = read("SELECT theme FROM settings") { it.getInt(0) }.single()

    fun theme(n: Int) = atomic { db.execSQL("UPDATE settings SET theme=?", arrayOf(n)) }

    fun autoCategory() = read("SELECT auto_category FROM settings") { it.getInt(0) == 1 }.single()

    fun setAutoCategory(on: Boolean) = atomic {
        db.execSQL("UPDATE settings SET auto_category=?", arrayOf(if (on) 1 else 0))
    }

    fun book() = atomic { Book(cats(), bills(), theme(), autoCategory = autoCategory()) }

    fun hasCopy() = read("SELECT previous IS NOT NULL FROM settings") { it.getInt(0) == 1 }.single()

    fun previous(): Book {
        val size = read("SELECT length(previous) FROM settings") { it.getInt(0) }.single()
        val bytes = ByteArray(size)
        for (i in 0 until size step 524288) read(
                "SELECT substr(previous,${i+1},524288) FROM settings"
            ) {
                it.getBlob(0)
            }
            .single()
            .copyInto(bytes, i)
        return Archive.decode(bytes)
    }

    fun restore(book: Book) = atomic {
        val old = Archive.encode(book())
        db.execSQL(
            "UPDATE settings SET previous=?,theme=?,auto_category=?",
            arrayOf(old, book.theme, if (book.autoCategory) 1 else 0),
        )
        db.execSQL("DELETE FROM bill_record")
        db.execSQL("DELETE FROM bill_category")
        book.cats.forEach(::add)
        book.bills.forEach(::insert)
        checkTotal()
    }
}
