@Composable
fun Panel(
    content: @Composable () -> Unit, // expect
    title: String,
    modifier: Modifier = Modifier,
) {
}

@Composable
fun ScopedSlot(content: @Composable ColumnScope.() -> Unit, modifier: Modifier = Modifier) { // expect
}

@Composable
fun Last(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
}

@Composable
fun OtherSlotFirst(icon: @Composable () -> Unit, title: String) {
}

@Composable
fun NotASlot(content: String, modifier: Modifier = Modifier) {
}
