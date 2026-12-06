@Composable
fun Counter(count: State<Int>) { // expect
    Text("${count.value}")
}

@Composable
fun Nullable(count: State<Int>?) { // expect
}

@Composable
fun OwnUiState(state: State, onEvent: (Event) -> Unit) {
}

@Composable
fun Value(count: Int, scroll: ScrollState, list: LazyListState) {
}

@Suppress("compose:state-param-check")
@Composable
fun Suppressed(count: State<Int>) {
}
