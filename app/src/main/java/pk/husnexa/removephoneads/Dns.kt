package pk.husnexa.removephoneads

/** A name lookup taken out of an IPv4/UDP packet, and the packets that answer it. */
class Lookup private constructor(private val packet: ByteArray, private val head: Int, val name: String, private val questionEnd: Int) {
    val question: ByteArray get() = packet.copyOfRange(head + 8, packet.size)
    val wantsAddress get() = type == 1 || type == 28
    private val type get() = get(packet, questionEnd - 4)

    /** The same question about another name. */
    fun questionFor(other: String): ByteArray {
        val name = other.split('.').fold(ByteArray(0)) { all, part -> all + part.length.toByte() + part.toByteArray() }
        val dns = packet.copyOfRange(head + 8, head + 20) + name + 0 + packet.copyOfRange(questionEnd - 4, questionEnd)
        for (i in 6 until 12) dns[i] = 0
        return dns
    }

    /** Answers with the addresses found in [other], the DNS server's reply to [questionFor]. Null if it is unreadable. */
    fun answerWith(other: ByteArray): ByteArray? = try {
        var out = refuse(0).copyOfRange(28, 28 + questionEnd - head - 8)
        var i = afterName(other, 12) + 4
        var found = 0
        repeat(get(other, 6)) {
            val start = afterName(other, i)
            val end = start + 10 + get(other, start + 8)
            if (get(other, start) == type) {
                out = out + byteArrayOf(0xC0.toByte(), 12) + other.copyOfRange(start, end)
                found++
            }
            i = end
        }
        put(out, 6, found)
        reply(out)
    } catch (e: IndexOutOfBoundsException) {
        null
    }

    /** Wraps a DNS message as the reply to this lookup. */
    fun reply(dns: ByteArray): ByteArray {
        val out = ByteArray(28 + dns.size)
        out[0] = 0x45
        put(out, 2, out.size)
        out[8] = 64
        out[9] = 17
        packet.copyInto(out, 12, 16, 20) // from the server they asked
        packet.copyInto(out, 16, 12, 16) // to the one who asked
        var sum = 0
        for (i in 0 until 20 step 2) sum += get(out, i)
        while (sum > 0xFFFF) sum = (sum and 0xFFFF) + (sum shr 16)
        put(out, 10, sum.inv() and 0xFFFF)
        packet.copyInto(out, 20, head + 2, head + 4)
        packet.copyInto(out, 22, head, head + 2)
        put(out, 24, 8 + dns.size) // UDP checksum stays 0, which IPv4 allows
        dns.copyInto(out, 28)
        return out
    }

    /** "There is no such server" ([code] 3), "could not find out" (2) or "nothing of this kind" (0). */
    fun refuse(code: Int): ByteArray {
        val dns = packet.copyOfRange(head + 8, questionEnd)
        dns[2] = (0x80 or (dns[2].toInt() and 0x79)).toByte()
        dns[3] = (0x80 or code).toByte()
        put(dns, 4, 1)
        for (i in 6 until 12) dns[i] = 0
        return reply(dns)
    }

    companion object {
        /** Null when the packet is not a plain DNS question. */
        fun read(buffer: ByteArray, size: Int): Lookup? {
            if (size < 20 || buffer[0].toInt() shr 4 != 4 || buffer[9].toInt() != 17) return null
            val head = (buffer[0].toInt() and 15) * 4
            if (head < 20 || size < head + 20 || get(buffer, head + 2) != 53) return null
            if (get(buffer, 6) and 0x3FFF != 0) return null // a piece of a larger packet
            val end = head + get(buffer, head + 4)
            if (end > size || end < head + 20) return null
            val dns = head + 8
            if (buffer[dns + 2].toInt() and 0x80 != 0 || get(buffer, dns + 4) != 1) return null
            val name = StringBuilder()
            var i = dns + 12
            while (true) {
                if (i >= end) return null
                val length = buffer[i++].toInt() and 0xFF
                if (length == 0) break
                if (length > 63 || i + length > end) return null
                if (name.isNotEmpty()) name.append('.')
                repeat(length) { name.append((buffer[i++].toInt() and 0xFF).toChar()) }
            }
            if (i + 4 > end) return null
            return Lookup(buffer.copyOf(end), head, name.toString(), i + 4)
        }

        /**
         * The same answer, to be remembered for [life] seconds at most. Android keeps one memory for the filter whatever network is
         * under it, so after a change from Wi-Fi to mobile the old network's answers would otherwise stay in use.
         */
        fun brief(dns: ByteArray, life: Int): ByteArray = try {
            val out = dns.copyOf()
            var i = 12
            repeat(get(out, 4)) { i = afterName(out, i) + 4 }
            repeat(get(out, 6) + get(out, 8) + get(out, 10)) {
                val at = afterName(out, i)
                // Type 41 is no record: it uses this place for something else.
                if (get(out, at) != 41 && (get(out, at + 4) != 0 || get(out, at + 6) > life)) { put(out, at + 4, 0); put(out, at + 6, life) }
                i = at + 10 + get(out, at + 8)
            }
            out
        } catch (e: IndexOutOfBoundsException) {
            dns
        }

        private fun afterName(b: ByteArray, from: Int): Int {
            var i = from
            while (true) {
                val n = b[i].toInt() and 0xFF
                if (n >= 0xC0) return i + 2
                if (n == 0) return i + 1
                i += n + 1
            }
        }

        private fun get(b: ByteArray, i: Int) = (b[i].toInt() and 0xFF shl 8) or (b[i + 1].toInt() and 0xFF)
        private fun put(b: ByteArray, i: Int, v: Int) { b[i] = (v shr 8).toByte(); b[i + 1] = v.toByte() }
    }
}
