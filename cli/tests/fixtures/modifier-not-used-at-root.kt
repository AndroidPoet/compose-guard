@Composable
fun Card(title: String, modifier: Modifier = Modifier) {
    Surface {
        Text(title, modifier) // expect
    }
}

@Composable
fun Deep(items: List<String>, modifier: Modifier = Modifier) {
    LazyColumn {
        items(items) { item ->
            Row(modifier = modifier.padding(4.dp)) { Text(item) } // expect
        }
    }
}

@Composable
fun AtRoot(title: String, modifier: Modifier = Modifier) {
    Surface(modifier) {
        Text(title, Modifier.padding(8.dp))
    }
}

@Composable
fun ThroughWrappers(dark: Boolean, modifier: Modifier = Modifier) {
    AppTheme(dark) {
        CompositionLocalProvider(LocalAccent provides Red) {
            key(dark) {
                Column(modifier) { Text("root of the layout") }
            }
        }
    }
}

@Composable
fun InDialog(modifier: Modifier = Modifier) {
    Dialog(onDismissRequest = { }) {
        Surface(modifier) { Text("the dialog has no modifier of its own") }
    }
}

@Composable
fun SubcomponentModifier(modifier: Modifier = Modifier, iconModifier: Modifier = Modifier) {
    Row(modifier) {
        Icon(icon, modifier = iconModifier)
    }
}

@Composable
fun Branch(loading: Boolean, modifier: Modifier = Modifier) {
    if (loading) Spinner(modifier) else Content(modifier)
}
