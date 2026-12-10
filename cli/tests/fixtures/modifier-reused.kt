@Composable
fun Card(title: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, modifier.padding(8.dp)) // expect
        Icon(icon, modifier = modifier) // expect
    }
}

@Composable
fun Siblings(modifier: Modifier = Modifier) {
    Text("a", modifier)
    Text("b", modifier) // expect
}

@Composable
fun RootOnly(title: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Text(title, Modifier.padding(8.dp))
    }
}

@Composable
fun Branches(loading: Boolean, modifier: Modifier = Modifier) {
    if (loading) {
        Spinner(modifier)
    } else {
        Content(modifier)
    }
}

@Composable
fun WhenBranches(state: UiState, modifier: Modifier = Modifier) {
    when (state) {
        UiState.Loading -> Spinner(modifier)
        UiState.Error -> ErrorView(modifier = modifier)
        else -> Content(modifier)
    }
}

@Composable
fun BranchThenNested(loading: Boolean, modifier: Modifier = Modifier) {
    if (loading) {
        Spinner(modifier)
    } else {
        Column(modifier) {
            Text("a", modifier) // expect
        }
    }
}

@Composable
fun Separate(modifier: Modifier = Modifier, iconModifier: Modifier = Modifier) {
    Row(modifier) {
        Icon(icon, modifier = iconModifier)
    }
}

@Composable
fun NonComposableUse(modifier: Modifier = Modifier) {
    val padded = modifier.padding(4.dp)
    log(modifier)
    Box(modifier)
}
