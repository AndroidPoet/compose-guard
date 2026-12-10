@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) { // expect
    Button(onClick, modifier) { Text(text) }
}

@Composable
fun OptionalEvent(
    text: String,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = {}, // expect
) {
    Text(text, modifier)
}

@Composable
fun EventBeforeModifier(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(text, modifier)
}

@Composable
fun ContentLast(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) { content() }
}

@Composable
fun NoUi(key: String, onResult: (Int) -> Unit) {
    LaunchedEffect(key) { onResult(1) }
}

@Composable
fun rememberCallback(onDone: () -> Unit): Callback {
    return remember { Callback(onDone) }
}

@Composable
fun NotAnEvent(modifier: Modifier = Modifier, transform: (Int) -> Int) {
    Text("x", modifier)
}
