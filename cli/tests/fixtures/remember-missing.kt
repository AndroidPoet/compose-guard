@Composable
fun Counter() {
    var count by mutableStateOf(0) // expect
    val items = mutableStateListOf<String>() // expect
    val total = derivedStateOf { count * 2 } // expect
    val remembered = remember { mutableStateOf(0) }
    val keyed = remember(count) { mutableIntStateOf(count) }
    val saved = rememberSaveable { mutableStateOf("") }
    val derived by remember { derivedStateOf { count > 3 } }
}

@Composable
fun InLambda() {
    Button(onClick = { val s = mutableStateOf(1) }) { }
}

@Suppress("compose:remember-missing-check")
@Composable
fun Suppressed() {
    val s = mutableStateOf(0)
}

class Holder {
    val state = mutableStateOf(0)
}

fun notComposable() {
    val s = mutableStateOf(0)
}

@Composable
fun Deferred() {
    Box(Modifier.clickable { val s = mutableStateOf(2) })
    LaunchedEffect(Unit) { val s = mutableStateOf(3) }
}

@Composable
fun CompositionTime(items: List<String>) {
    Column { val s = mutableStateOf(4) } // expect
    items.forEach { val s = mutableStateOf(5) } // expect
    Scaffold(topBar = { val s = mutableStateOf(6) }) { } // expect
}

@Composable
fun RememberKey() {
    val x = remember(mutableStateOf(0)) { 42 } // expect
}

@Composable
fun DefaultArg(state: MutableState<Int> = mutableStateOf(0)) { // expect
}

@Composable
fun RememberedDefault(state: MutableState<Int> = remember { mutableStateOf(0) }) {
}

@Composable
fun ArgumentForms() {
    LaunchedEffect(Unit, block = { val s = mutableStateOf(7) })
    Button(onClick = fun() { val s = mutableStateOf(8) }) { }
    val a = run({ mutableStateOf(9) }) // expect
    val b = run(block = state@ { mutableStateOf(10) }) // expect
    val c = buildList { add(mutableStateOf(11)) } // expect
}
