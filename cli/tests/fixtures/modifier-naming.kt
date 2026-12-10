@Composable
fun Tag(text: String, mod: Modifier = Modifier) { // expect
}

@Composable
fun Single(headerModifier: Modifier = Modifier) { // expect
}

@Composable
fun Several(
    modifier: Modifier = Modifier,
    headerModifier: Modifier = Modifier,
    footer: Modifier = Modifier, // expect
) {
}

@Composable
fun Fine(modifier: Modifier = Modifier, iconModifier: Modifier = Modifier) {
}

@Composable
fun NoModifier(text: String) {
}
