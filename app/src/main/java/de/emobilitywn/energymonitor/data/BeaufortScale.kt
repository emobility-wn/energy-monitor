package de.emobilitywn.energymonitor.data

data class BeaufortLevel(
    val value: Int,
    val label: String,
    val metersPerSecond: String,
    val kilometersPerHour: String,
    val knots: String
)

object BeaufortScale {
    val levels = listOf(
        BeaufortLevel(0, "Windstille", "0–0,2", "<1", "<1"),
        BeaufortLevel(1, "Leiser Zug", "0,3–1,5", "1–5", "1–3"),
        BeaufortLevel(2, "Leichte Brise", "1,6–3,3", "6–11", "4–6"),
        BeaufortLevel(3, "Schwache Brise", "3,4–5,4", "12–19", "7–10"),
        BeaufortLevel(4, "Mäßige Brise", "5,5–7,9", "20–28", "11–16"),
        BeaufortLevel(5, "Frische Brise", "8,0–10,7", "29–38", "17–21"),
        BeaufortLevel(6, "Starker Wind", "10,8–13,8", "39–49", "22–27"),
        BeaufortLevel(7, "Steifer Wind", "13,9–17,1", "50–61", "28–33"),
        BeaufortLevel(8, "Stürmischer Wind", "17,2–20,7", "62–74", "34–40"),
        BeaufortLevel(9, "Sturm", "20,8–24,4", "75–88", "41–47"),
        BeaufortLevel(10, "Schwerer Sturm", "24,5–28,4", "89–102", "48–55"),
        BeaufortLevel(11, "Orkanartiger Sturm", "28,5–32,6", "103–117", "56–63"),
        BeaufortLevel(12, "Orkan", "≥32,7", "≥118", "≥64")
    )

    private val minimumKmh = listOf(
        0.0, 1.0, 6.0, 12.0, 20.0, 29.0, 39.0,
        50.0, 62.0, 75.0, 89.0, 103.0, 118.0
    )

    fun fromKmh(valueKmh: Double): BeaufortLevel {
        val safeValue = if (valueKmh.isNaN()) 0.0 else valueKmh.coerceAtLeast(0.0)
        val index = minimumKmh.indexOfLast { safeValue >= it }.coerceAtLeast(0)
        return levels[index]
    }

    fun fractionalFromKmh(valueKmh: Double): Double {
        val safeValue = if (valueKmh.isNaN()) 0.0 else valueKmh.coerceAtLeast(0.0)
        val index = minimumKmh.indexOfLast { safeValue >= it }.coerceAtLeast(0)
        if (index >= minimumKmh.lastIndex) {
            return levels.last().value.toDouble()
        }
        val lower = minimumKmh[index]
        val upper = minimumKmh[index + 1]
        val fraction = ((safeValue - lower) / (upper - lower)).coerceIn(0.0, 1.0)
        return levels[index].value + fraction
    }

    fun dominantLevel(
        windKmhValues: List<Double>,
        minimumHours: Int = 4
    ): BeaufortLevel? {
        if (windKmhValues.isEmpty()) return null
        val values = windKmhValues.map { fromKmh(it).value }
        val counts = mutableMapOf<Int, Int>()
        val firstOccurrence = mutableMapOf<Int, Int>()
        values.forEachIndexed { index, value ->
            counts[value] = (counts[value] ?: 0) + 1
            if (!firstOccurrence.containsKey(value)) {
                firstOccurrence[value] = index
            }
        }
        return counts.entries
            .filter { it.value >= minimumHours }
            .sortedWith(
                compareByDescending<Map.Entry<Int, Int>> { it.value }
                    .thenBy { firstOccurrence.getValue(it.key) }
            )
            .firstOrNull()
            ?.key
            ?.let { selected -> levels.first { it.value == selected } }
    }
}
