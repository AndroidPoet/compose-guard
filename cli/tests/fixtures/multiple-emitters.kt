@Composable
fun Profile(user: User) { // expect
    Text(user.name)
    Text(user.bio)
}

@Composable
fun EmitterPlusConditional(show: Boolean) { // expect
    Text("always")
    if (show) {
        Text("sometimes")
    }
}

@Composable
fun ThroughProvider() { // expect
    CompositionLocalProvider(LocalAccent provides Red) {
        Text("a")
        Text("b")
    }
}

@Composable
fun TwoInOneBranch(state: State) { // expect
    when (state) {
        State.Loading -> Spinner()
        else -> {
            Text("a")
            Text("b")
        }
    }
}

@Composable
fun Single(user: User, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(user.name)
        Text(user.bio)
    }
}

@Composable
fun OnePerBranch(loading: Boolean) {
    if (loading) {
        Spinner()
    } else {
        Content()
    }
}

@Composable
fun ColumnScope.Items() {
    Text("a")
    Text("b")
}

@Composable
fun WithEffects(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { }
    Scaffold { Text("body") }
}

@Composable
fun WithDialog(showDialog: Boolean) {
    Scaffold { Text("body") }
    if (showDialog) {
        AlertDialog(onDismissRequest = { })
    }
}

@Composable
fun ValuesAreNotEmissions() {
    val shape = RoundedCornerShape(8.dp)
    val color = Color(0xFF000000)
    Box(Modifier.background(color, shape))
}

@Composable
fun Expression() = Column { Text("a"); Text("b") }
