package com.example.domain

data class KeySpec(
    val id: String,
    val primaryLabel: String,
    val shiftLabel: String? = null,
    val finger: FingerZone,
    val weight: Float = 1f,
)

data class KeyTargetHint(
    val primaryKeyId: String,
    val needsShift: Boolean,
    val shiftKeyId: String?,
    val finger: FingerZone,
    val displayLabel: String,
)

object KeyboardLayout {
    val row0 = listOf(
        KeySpec("`", "`", "~", FingerZone.LEFT_PINKY, 1f),
        KeySpec("1", "1", "!", FingerZone.LEFT_PINKY, 1f),
        KeySpec("2", "2", "@", FingerZone.LEFT_RING, 1f),
        KeySpec("3", "3", "#", FingerZone.LEFT_MIDDLE, 1f),
        KeySpec("4", "4", "$", FingerZone.LEFT_INDEX, 1f),
        KeySpec("5", "5", "%", FingerZone.LEFT_INDEX, 1f),
        KeySpec("6", "6", "^", FingerZone.RIGHT_INDEX, 1f),
        KeySpec("7", "7", "&", FingerZone.RIGHT_INDEX, 1f),
        KeySpec("8", "8", "*", FingerZone.RIGHT_MIDDLE, 1f),
        KeySpec("9", "9", "(", FingerZone.RIGHT_RING, 1f),
        KeySpec("0", "0", ")", FingerZone.RIGHT_PINKY, 1f),
        KeySpec("-", "-", "_", FingerZone.RIGHT_PINKY, 1f),
        KeySpec("=", "=", "+", FingerZone.RIGHT_PINKY, 1f),
        KeySpec("BACKSPACE", "Bksp", null, FingerZone.RIGHT_PINKY, 1.8f),
    )

    val row1 = listOf(
        KeySpec("TAB", "Tab", null, FingerZone.LEFT_PINKY, 1.4f),
        KeySpec("q", "Q", null, FingerZone.LEFT_PINKY, 1f),
        KeySpec("w", "W", null, FingerZone.LEFT_RING, 1f),
        KeySpec("e", "E", null, FingerZone.LEFT_MIDDLE, 1f),
        KeySpec("r", "R", null, FingerZone.LEFT_INDEX, 1f),
        KeySpec("t", "T", null, FingerZone.LEFT_INDEX, 1f),
        KeySpec("y", "Y", null, FingerZone.RIGHT_INDEX, 1f),
        KeySpec("u", "U", null, FingerZone.RIGHT_INDEX, 1f),
        KeySpec("i", "I", null, FingerZone.RIGHT_MIDDLE, 1f),
        KeySpec("o", "O", null, FingerZone.RIGHT_RING, 1f),
        KeySpec("p", "P", null, FingerZone.RIGHT_PINKY, 1f),
        KeySpec("[", "[", "{", FingerZone.RIGHT_PINKY, 1f),
        KeySpec("]", "]", "}", FingerZone.RIGHT_PINKY, 1f),
        KeySpec("\\", "\\", "|", FingerZone.RIGHT_PINKY, 1.4f),
    )

    val row2 = listOf(
        KeySpec("CAPS", "Caps", null, FingerZone.LEFT_PINKY, 1.7f),
        KeySpec("a", "A", null, FingerZone.LEFT_PINKY, 1f),
        KeySpec("s", "S", null, FingerZone.LEFT_RING, 1f),
        KeySpec("d", "D", null, FingerZone.LEFT_MIDDLE, 1f),
        KeySpec("f", "F", null, FingerZone.LEFT_INDEX, 1f),
        KeySpec("g", "G", null, FingerZone.LEFT_INDEX, 1f),
        KeySpec("h", "H", null, FingerZone.RIGHT_INDEX, 1f),
        KeySpec("j", "J", null, FingerZone.RIGHT_INDEX, 1f),
        KeySpec("k", "K", null, FingerZone.RIGHT_MIDDLE, 1f),
        KeySpec("l", "L", null, FingerZone.RIGHT_RING, 1f),
        KeySpec(";", ";", ":", FingerZone.RIGHT_PINKY, 1f),
        KeySpec("'", "'", "\"", FingerZone.RIGHT_PINKY, 1f),
        KeySpec("ENTER", "Enter", null, FingerZone.RIGHT_PINKY, 2.1f),
    )

    val row3 = listOf(
        KeySpec("LSHIFT", "Shift", null, FingerZone.LEFT_PINKY, 2.2f),
        KeySpec("z", "Z", null, FingerZone.LEFT_PINKY, 1f),
        KeySpec("x", "X", null, FingerZone.LEFT_RING, 1f),
        KeySpec("c", "C", null, FingerZone.LEFT_MIDDLE, 1f),
        KeySpec("v", "V", null, FingerZone.LEFT_INDEX, 1f),
        KeySpec("b", "B", null, FingerZone.LEFT_INDEX, 1f),
        KeySpec("n", "N", null, FingerZone.RIGHT_INDEX, 1f),
        KeySpec("m", "M", null, FingerZone.RIGHT_INDEX, 1f),
        KeySpec(",", ",", "<", FingerZone.RIGHT_MIDDLE, 1f),
        KeySpec(".", ".", ">", FingerZone.RIGHT_RING, 1f),
        KeySpec("/", "/", "?", FingerZone.RIGHT_PINKY, 1f),
        KeySpec("RSHIFT", "Shift", null, FingerZone.RIGHT_PINKY, 2.2f),
    )

    val row4 = listOf(
        KeySpec("SPACE", "Space", null, FingerZone.THUMB, 6.5f),
    )

    val allRows: List<List<KeySpec>> = listOf(row0, row1, row2, row3, row4)

    private val charToSpec: Map<String, KeySpec> = buildMap {
        allRows.flatten().forEach { spec ->
            put(spec.id, spec)
            spec.shiftLabel?.let { put(it, spec) }
        }
    }

    private val rightHandFingers = setOf(
        FingerZone.RIGHT_INDEX,
        FingerZone.RIGHT_MIDDLE,
        FingerZone.RIGHT_RING,
        FingerZone.RIGHT_PINKY,
    )

    fun hintForChar(ch: Char?): KeyTargetHint? {
        if (ch == null) return null
        return when (ch) {
            ' ' -> KeyTargetHint("SPACE", false, null, FingerZone.THUMB, "Space")
            '\n' -> KeyTargetHint("ENTER", false, null, FingerZone.RIGHT_PINKY, "Enter")
            '\t' -> KeyTargetHint("TAB", false, null, FingerZone.LEFT_PINKY, "Tab")
            else -> {
                val lower = ch.lowercaseChar().toString()
                val raw = ch.toString()
                val spec = charToSpec[lower] ?: charToSpec[raw] ?: return null
                val needsShift = ch.isUpperCase() || (spec.shiftLabel == raw)
                val shiftId = if (needsShift) {
                    if (spec.finger in rightHandFingers) "LSHIFT" else "RSHIFT"
                } else null
                val display = if (needsShift) "Shift + ${spec.primaryLabel}" else spec.primaryLabel
                KeyTargetHint(spec.id, needsShift, shiftId, spec.finger, display)
            }
        }
    }
}
