@Composable
fun Counter(
    count: MutableState<Int>, // expect
    modifier: Modifier = Modifier,
) {
    Text("${count.value}", modifier)
}

@Composable
fun Qualified(text: androidx.compose.runtime.MutableState<String>?) { // expect
}

@Composable
fun Hoisted(count: Int, onCountChange: (Int) -> Unit) {
}

@Composable
fun StateHolder(state: CounterState, flow: MutableStateFlow<Int>) {
}

class Impl : Base() {
    @Composable
    override fun Content(count: MutableState<Int>) {
    }
}

@Suppress("MutableStateParam")
@Composable
fun Suppressed(count: MutableState<Int>) {
}

fun notComposable(count: MutableState<Int>) {
}
