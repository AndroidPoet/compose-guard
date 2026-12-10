@Composable
fun Avatar(
    onShown: () -> Unit, // expect
    onValueChanged: (String) -> Unit, // expect
    onDismissed: (() -> Unit)? = null, // expect
) {
}

@Composable
fun Present(onShow: () -> Unit, onValueChange: (String) -> Unit, onClick: () -> Unit) {
}

@Composable
fun NotPastTense(onProceed: () -> Unit, onEmbed: () -> Unit, onFeed: () -> Unit) {
}

@Composable
fun NotALambda(onboarded: Boolean, onSelected: Boolean, once: () -> Unit) {
}
