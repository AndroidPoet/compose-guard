@Composable
fun ProfileCard(user: User) { // expect
    Column { Text(user.name) }
}

@Composable
fun Title(text: String) = Text(text) // expect

@Composable
fun WithModifier(modifier: Modifier = Modifier) {
    Column(modifier) { Text("ok") }
}

@Composable
fun NullableModifier(modifier: Modifier? = null) {
    Text("ok")
}

@Composable
private fun PrivateRow() {
    Row { Text("private is exempt") }
}

@Composable
internal fun InternalRow() {
    Row { Text("internal is exempt") }
}

@Preview
@Composable
fun PreviewIsExempt() {
    Text("preview")
}

@Composable
fun ReturnsValue(): String {
    Text("returns a value, exempt")
    return ""
}

@Composable
fun NoEmission() {
    val color = Color(0xFF000000)
    LaunchedEffect(Unit) { }
}

@Composable
fun ConditionalEmission(show: Boolean) { // expect
    if (show) {
        Text("shown")
    }
}

@Suppress("ModifierMissing")
@Composable
fun Suppressed() {
    Text("suppressed")
}

class Screen : Base() {
    @Composable
    override fun Content() {
        Text("override is exempt")
    }
}

fun notComposable() {
    Text("ignored")
}

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme(dark)) { content() }
}

@Composable
fun Accent(color: Color, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAccent provides color) { content() }
}

@Composable
fun ThemedScreen() { // expect
    AppTheme(dark = true) { Text("a theme wrapping real layout still emits") }
}

@Composable
fun BrandTheme(dark: Boolean, content: @Composable () -> Unit) {
    SyncSystemBars(dark)
    MaterialTheme(content = content)
}

@Composable
fun Qualified(modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {
    Text("x", modifier = modifier)
}

@Composable
fun color() = Color(0xFF000000)

@Composable
fun CardTheme() { // expect
    Column { Text("a Theme name without a content slot is not a wrapper") }
}

interface ScreenContract {
    @Composable
    fun Content() {
        Text("interface default implementations are exempt")
    }
}

@Composable
fun Register() {
    SideEffect { registerFactory { StringBuilder() } }
}
