@Composable
fun profileCard(user: User) { // expect
    Text(user.name)
}

@Composable
fun explicitUnit(): Unit { // expect
}

@Composable
fun ScreenPadding(): Dp = LocalSpacing.current.screen // expect

@Composable
fun RememberThing(): Thing { // expect
    return remember { Thing() }
}

@Composable
fun ProfileCard(user: User) {
    Text(user.name)
}

@Composable
fun rememberThing(): Thing = remember { Thing() }

@Composable
fun inferred() = Color(0xFF000000)

@Composable
fun Inferred() = Column { }

class Impl : Base() {
    @Composable
    override fun content() {
    }
}

@Suppress("ComposableNaming")
@Composable
fun suppressed() {
}
