@Composable
fun Tag(text: String, colors: TagColors = TagDefaults.colors()) {
}

internal object TagDefaults { // expect
    fun colors() = TagColors()
}

@Composable
internal fun Chip(text: String) {
}

private object ChipDefaults { // expect
}

@Composable
fun Badge(count: Int) {
}

object BadgeDefaults {
}

@Composable
private fun Pill(text: String) {
}

private object PillDefaults {
}

@Composable
internal fun Row2(text: String) {
}

object Row2Defaults {
}

private object OrphanDefaults {
}
