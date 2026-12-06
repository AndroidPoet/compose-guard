@Composable
fun Counter() {
    var count by remember { mutableStateOf(0) } // expect
    var total by remember { mutableStateOf(-1L) } // expect
    var progress by remember { mutableStateOf(0.5f) } // expect
    var ratio by remember { mutableStateOf(1.0) } // expect
    var name by remember { mutableStateOf("") }
    var flag by remember { mutableStateOf(false) }
    var user by remember { mutableStateOf(initialUser) }
    var primitive by remember { mutableIntStateOf(0) }
    var policy by remember { mutableStateOf(0, neverEqualPolicy()) }
}

class CounterViewModel : ViewModel() {
    var count by mutableStateOf(0) // expect
        private set
}

@Suppress("MutableStateAutoboxing")
class Legacy {
    var count by mutableStateOf(0)
}
