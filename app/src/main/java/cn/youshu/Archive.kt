package cn.youshu

import java.io.*
import java.security.SecureRandom
import java.time.LocalDate
import javax.crypto.*
import javax.crypto.spec.*

object Archive {
    private const val legacy = 0x59534831
    private const val magic = 0x59534832
    private const val limit = 32 * 1024 * 1024

    private fun DataOutputStream.flag(b: Boolean) = writeBoolean(b)

    fun encode(book: Book): ByteArray {
        require(book.bills.size <= 200000 && book.cats.size <= 10000)
        val buf = ByteArrayOutputStream()
        DataOutputStream(buf).use { d ->
            d.writeInt(magic)
            d.writeLong(book.time)
            d.writeInt(book.theme)
            d.writeBoolean(book.autoCategory)
            d.writeInt(book.cats.size)
            for (c in book.cats) with(d) {
                writeLong(c.id)
                writeInt(c.type)
                writeUTF(c.name)
                writeInt(c.icon)
                writeInt(c.order)
                flag(c.enabled)
                writeLong(c.created)
                writeLong(c.updated)
                flag(c.used)
            }
            d.writeInt(book.bills.size)
            for (b in book.bills) with(d) {
                writeLong(b.id)
                writeInt(b.type)
                writeLong(b.amount)
                writeLong(b.cat)
                writeLong(b.date.toEpochDay())
                writeUTF(b.note)
                writeLong(b.created)
                writeLong(b.updated)
                require(size() <= limit)
            }
        }
        return buf.toByteArray()
    }

    fun decode(bytes: ByteArray): Book =
        DataInputStream(bytes.inputStream()).use { d ->
            with(d) {
                val format = readInt()
                if (format != legacy && format != magic) throw Version()
                val time = readLong()
                val theme = readInt()
                val autoCategory =
                    format == magic && readUnsignedByte().also { require(it in 0..1) } == 1
                require(time > 0 && theme in 0..2)
                val cats =
                    List(readInt().also { require(it in 18..10000) }) {
                        Cat(
                            readLong(),
                            readInt(),
                            readUTF(),
                            readInt(),
                            readInt(),
                            readBoolean(),
                            readLong(),
                            readLong(),
                            readBoolean(),
                        )
                    }
                val map = cats.associateBy { it.id }
                require(
                    map.size == cats.size &&
                        cats.distinctBy { it.type to it.name }.size == cats.size
                )
                require(
                    cats.all {
                        it.id in 1 until Long.MAX_VALUE &&
                            it.name.isNotBlank() &&
                            it.name.length <= 20 &&
                            it.icon in 0..17 &&
                            it.type in 1..2
                    }
                )
                for (i in 1L..18L) require(map[i]?.type == if (i <= 12) 1 else 2)
                var sum = 0L
                val ids = HashSet<Long>()
                val bills =
                    List(readInt().also { require(it in 0..200000) }) {
                        val b =
                            Bill(
                                readLong(),
                                readInt(),
                                readLong(),
                                readLong(),
                                LocalDate.ofEpochDay(readLong()),
                                readUTF(),
                                readLong(),
                                readLong(),
                            )
                        require(
                            ids.add(b.id) &&
                                b.id in 1 until Long.MAX_VALUE &&
                                b.amount in 1..MAX_CENTS
                        )
                        require(
                            b.date in firstDay..lastDay &&
                                b.note.length <= 4096 &&
                                map[b.cat]?.type == b.type
                        )
                        sum = Math.addExact(sum, b.amount)
                        b
                    }
                require(read() == -1)
                Book(cats, bills, theme, time, autoCategory)
            }
        }

    class Version : IOException()

    private fun cipher(mode: Int, password: String, header: ByteArray): Cipher {
        val spec = PBEKeySpec(password.toCharArray(), header.copyOfRange(4, 20), 600000, 256)
        val key =
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            try {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, header, 20, 12))
            } finally {
                key.fill(0)
            }
            updateAAD(header)
        }
    }

    fun seal(book: Book, password: String): ByteArray {
        require(password.length >= 8)
        val header = ByteArray(32).also { SecureRandom().nextBytes(it) }
        "YS02".toByteArray().copyInto(header)
        return header + cipher(Cipher.ENCRYPT_MODE, password, header).doFinal(encode(book))
    }

    fun open(input: InputStream, password: String): Book {
        val d = DataInputStream(BufferedInputStream(input))
        val header = ByteArray(32).also { d.readFully(it) }
        require(header[0] == 89.toByte() && header[1] == 83.toByte())
        if (String(header, 0, 4) !in setOf("YS01", "YS02")) throw Version()
        val data = ByteArrayOutputStream()
        val block = ByteArray(8192)
        while (true) {
            val n = d.read(block)
            if (n < 0) break
            require(data.size() + n <= limit + 16)
            data.write(block, 0, n)
        }
        return decode(cipher(Cipher.DECRYPT_MODE, password, header).doFinal(data.toByteArray()))
    }
}

fun csvCell(raw: String): String {
    val dangerous =
        raw.trimStart { it.isWhitespace() || it.isISOControl() || it == '\uFEFF' }
            .firstOrNull()
            ?.let { it in "=+-@＝＋－＠" } == true || raw.firstOrNull() in listOf('\t', '\r', '\n')
    return "\"" + (if (dangerous) "'" else "") + raw.replace("\"", "\"\"") + "\""
}

fun writeCsv(out: OutputStream, cats: List<Cat>, bills: List<Bill>) {
    val names = cats.associate { it.id to it.name }
    out.bufferedWriter(Charsets.UTF_8).use { w ->
        w.write("\uFEFF收支类型,金额,分类,日期,备注\r\n")
        for (b in bills) w.write(
            listOf(
                    kinds[b.type - 1],
                    b.amount.money(),
                    names.getValue(b.cat),
                    b.date.toString(),
                    b.note,
                )
                .joinToString(",", transform = ::csvCell) + "\r\n"
        )
    }
}
