package onemony

/** A key of the keyboard on the screen: the kernel's number for it, what stands on it without and with Shift, and how wide it is. The numbers from 1000 on are the keyboard's own. */
class Key(val code: Int, val low: String, val high: String = low, val width: Float = 1f) { val letter get() = low.length == 1 && low[0] in 'a'..'z' }

/**
 * Onemony's keyboard on the screen, for a computer's HarmonyOS on a device without one: which keys there are, and what HarmonyOS is told when fingers touch them (as a US keyboard by cable would tell it).
 * Shift, Ctrl and Alt can be held with one finger while another types, or tapped: then they count for the next key. Shift tapped twice stays. HarmonyOS never hears of them alone, as a lone Shift changes
 * the language of the input there; a key of its own does that.
 */
class Board(private val send: (Int, Boolean) -> Unit) {
    companion object {
        const val CTRL = 29; const val SHIFT = 42; const val ALT = 56; const val META = 125; const val FN = 1000; const val SIGNS = 1001; const val LANGUAGE = 1002
        private val HELD = setOf(CTRL, SHIFT, ALT, META)
        private fun row(first: Int, low: String, high: String = low.uppercase()) = low.indices.map { Key(first + it, low[it].toString(), high[it].toString()) }
        private val digits = row(2, "1234567890", "!@#\$%^&*()"); private val functions = (1..12).map { Key(if (it < 11) 58 + it else 76 + it, "F$it") }
        private val esc = Key(1, "Esc"); private val left = Key(105, "←"); private val down = Key(108, "↓"); private val up = Key(103, "↑"); private val right = Key(106, "→"); private val home = Key(102, "Home"); private val end = Key(107, "End")
        private fun back(w: Float) = Key(14, "⌫", width = w); private fun enter(w: Float) = Key(28, "↵", width = w); private fun shift(w: Float) = Key(SHIFT, "⇧", width = w); private fun language(w: Float) = Key(LANGUAGE, "中/A", width = w)
        private val minus = row(12, "-=", "_+"); private val brackets = row(26, "[]", "{}"); private val quotes = row(39, ";'", ":\""); private val tick = Key(41, "`", "~"); private val points = row(51, ",./", "<>?")

        /** A whole computer keyboard, 15 keys wide. */
        fun wide(fn: Boolean): List<List<Key>> = listOf(
            if (fn) listOf(esc) + functions + home + end else listOf(esc, tick) + digits + minus + back(1f),
            listOf(Key(15, "Tab", width = 1.5f)) + row(16, "qwertyuiop") + brackets + Key(43, "\\", "|", 1.5f),
            listOf(language(1.75f)) + row(30, "asdfghjkl") + quotes + enter(2.25f),
            listOf(shift(3f)) + row(44, "zxcvbnm") + points + up + Key(111, "Del"),
            listOf(Key(CTRL, "Ctrl", width = 1.5f), Key(FN, "Fn", width = 1.25f), Key(META, "Win", width = 1.25f), Key(ALT, "Alt", width = 1.25f), Key(57, "", width = 6.75f), left, down, right))

        /** For an upright screen, 10 keys wide; what does not fit is on a second page. */
        fun narrow(signs: Boolean): List<List<Key>> = listOf(
            listOf(esc, Key(15, "Tab"), Key(CTRL, "Ctrl"), Key(ALT, "Alt"), Key(META, "Win"), language(1f), left, down, up, right), digits,
            if (signs) minus + brackets + Key(43, "\\", "|") + quotes + tick + points.last() + Key(111, "Del") else row(16, "qwertyuiop"),
            if (signs) functions.take(10) else row(30, "asdfghjkl"),
            listOf(shift(1.5f)) + (if (signs) functions.drop(10) + home + end + Key(104, "PgUp") + Key(109, "PgDn") + Key(110, "Ins") else row(44, "zxcvbnm")) + back(1.5f),
            listOf(Key(SIGNS, if (signs) "abc" else "#+=", width = 1.5f), points[0], Key(57, "", width = 5f), points[1], enter(1.5f)))

        /** The key at a place (0 to 1 across and down); beside a short row it is the nearest one, so that no touch is lost. */
        fun at(rows: List<List<Key>>, x: Float, y: Float): Key { val r = rows[(y * rows.size).toInt().coerceIn(0, rows.size - 1)]; val all = rows.maxOf { q -> total(q) }; var from = (all - total(r)) / 2; for (k in r) { from += k.width; if (x * all < from) return k }; return r.last() }
        fun total(row: List<Key>): Float { var s = 0f; for (k in row) s += k.width; return s }
    }

    var fn = false; private set
    var signs = false; private set
    private val next = LinkedHashSet<Int>(); private var stays = false                       // tapped: for the next key; Shift for all that follow
    private val fingers = LinkedHashMap<Int, Int>(); private val used = HashSet<Int>()       // held by a finger, and whether a key was typed with it
    private val typed = LinkedHashMap<Int, Int>(); private val told = LinkedHashSet<Int>()   // the other keys that are down; the held ones HarmonyOS knows of
    private fun wanted() = LinkedHashSet<Int>().apply { addAll(fingers.values); addAll(next); if (stays) add(SHIFT) }

    fun on(code: Int) = code in fingers.values || code in next || code == SHIFT && stays || code == FN && fn || code == SIGNS && signs
    val upper get() = on(SHIFT); val locked get() = stays

    fun press(finger: Int, k: Key) {
        when {
            k.code == FN -> fn = !fn
            k.code == SIGNS -> signs = !signs
            k.code == LANGUAGE -> if (typed.isEmpty()) { drop(emptySet()); alone(SHIFT) }
            k.code in HELD -> if (k.code !in fingers.values) fingers[finger] = k.code
            k.code in typed.values -> { }
            else -> { val w = wanted(); drop(w); for (m in w) if (told.add(m)) send(m, true); used.addAll(fingers.keys); next.clear(); typed[finger] = k.code; send(k.code, true) }
        }
    }
    fun lift(finger: Int) {
        typed.remove(finger)?.let { send(it, false); if (typed.isEmpty()) drop(fingers.values) }
        val m = fingers.remove(finger) ?: return
        if (used.remove(finger)) { if (told.remove(m)) send(m, false); return }
        when { m == META -> alone(m); m == SHIFT -> if (stays) stays = false else if (next.remove(m)) stays = true else next.add(m); else -> if (next.remove(m)) alone(m) else next.add(m) } // Ctrl or Alt twice: the key by itself
    }
    /** Nothing is pressed any more. */
    fun reset() { for (c in typed.values) send(c, false); typed.clear(); fingers.clear(); used.clear(); drop(emptySet()); next.clear(); stays = false }
    private fun alone(m: Int) { if (m in told) return; send(m, true); send(m, false) }
    private fun drop(but: Collection<Int>) { for (m in told.toList()) if (m !in but) { told.remove(m); send(m, false) } }
}
