@Composable
fun Timeout(onTimeout: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(5.seconds)
        onTimeout() // expect
    }
}

@Composable
fun Listener(owner: LifecycleOwner, onStart: () -> Unit, onStop: () -> Unit) {
    DisposableEffect(owner, onStop) {
        val observer = Observer(start = onStart) // expect
        onDispose { onStop() }
    }
}

@Composable
fun Keyed(onTimeout: () -> Unit) {
    LaunchedEffect(onTimeout) {
        onTimeout()
    }
}

@Composable
fun Updated(onTimeout: () -> Unit) {
    val currentOnTimeout by rememberUpdatedState(onTimeout)
    LaunchedEffect(Unit) {
        currentOnTimeout()
    }
}

@Composable
fun Shadowed(onTimeout: () -> Unit) {
    val onTimeout by rememberUpdatedState(onTimeout)
    LaunchedEffect(Unit) {
        onTimeout()
    }
}

@Composable
fun OutsideEffect(onClick: () -> Unit) {
    Button(onClick = onClick) { }
    LaunchedEffect(Unit) { track(event.onClick, onClick = 1) }
}

@Composable
fun NotALambda(userId: String) {
    LaunchedEffect(Unit) { load(userId) }
}
