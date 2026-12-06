@Composable
fun Pane(content: @Composable () -> Unit) {
    val movable = movableContentOf { content() } // expect
    movable()
}

@Composable
fun Scoped(content: @Composable RowScope.() -> Unit) {
    val movable: @Composable RowScope.() -> Unit = movableContentWithReceiverOf { content() } // expect
}

@Composable
fun Remembered(content: @Composable () -> Unit) {
    val movable = remember { movableContentOf { content() } }
    val keyed = remember(content) { movableContentOf { content() } }
    movable()
}

fun notComposable() {
    val movable = movableContentOf { }
}
