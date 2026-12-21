package com.bigbrein.bear

/** Converts between sets of 1-based playlist positions and text like "1-3,7" (yt-dlp's -I format). */
object ItemSelection {
    fun format(items: Set<Int>): String {
        val ranges = mutableListOf<IntRange>()
        for (i in items.sorted()) {
            val last = ranges.lastOrNull()
            if (last != null && i == last.last + 1) ranges[ranges.lastIndex] = last.first..i
            else ranges += i..i
        }
        return ranges.joinToString(",") { if (it.first == it.last) "${it.first}" else "${it.first}-${it.last}" }
    }

    /** Returns null if [text] isn't valid. Positions beyond [count] are dropped. "5-" means 5 to the end. */
    fun parse(text: String, count: Int): Set<Int>? {
        val result = sortedSetOf<Int>()
        val parts = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        for (part in parts) {
            val m = Regex("""(\d+)(?:\s*(-)\s*(\d+)?)?""").matchEntire(part) ?: return null
            val from = m.groupValues[1].toIntOrNull() ?: return null
            val to = when {
                m.groupValues[2].isEmpty() -> from
                m.groupValues[3].isEmpty() -> count
                else -> m.groupValues[3].toIntOrNull() ?: return null
            }
            if (from < 1 || (to < from && m.groupValues[3].isNotEmpty())) return null
            result += from..minOf(to, count)
        }
        return result
    }
}
