@Composable
fun Tag(text: String, modifier: Modifier) { // expect
    Text(text, modifier)
}

@Composable
fun Split(
    modifier: Modifier = Modifier,
    headerModifier: Modifier, // expect
) {
}

@Composable
fun Defaulted(modifier: Modifier = Modifier, other: Modifier = Modifier.padding(4.dp)) {
}

abstract class Base {
    @Composable
    abstract fun Content(modifier: Modifier)
}

class Impl : Base() {
    @Composable
    override fun Content(modifier: Modifier) {
    }
}

interface Screen {
    @Composable
    fun Content(modifier: Modifier)
}

@Composable
actual fun Platform(modifier: Modifier) {
}
