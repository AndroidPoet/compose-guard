@Composable
fun ModifierFirst(modifier: Modifier = Modifier, imageUrl: String) { // expect
}

@Composable
fun OptionalBeforeModifier(text: String, enabled: Boolean = true, modifier: Modifier = Modifier) { // expect
}

@Composable
fun OptionalBeforeRequired(enabled: Boolean = true, text: String) { // expect
}

@Composable
fun Canonical(
    imageUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    badge: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
}

@Composable
fun TrailingEventLambda(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
}

@Composable
fun OptionalSlotLast(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
}

@Composable
fun RequiredModifier(modifier: Modifier, text: String) {
}

@Composable
fun NoParams() {
}

class Impl : Base() {
    @Composable
    override fun Content(modifier: Modifier = Modifier, text: String) {
    }
}
