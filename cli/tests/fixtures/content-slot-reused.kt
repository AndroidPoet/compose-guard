@Composable
fun Pane(wide: Boolean, content: @Composable () -> Unit) {
    if (wide) {
        Row { content() }
    } else {
        Column { content() } // expect
    }
}

@Composable
fun Nullable(wide: Boolean, icon: (@Composable () -> Unit)? = null) {
    if (wide) {
        icon?.invoke()
    } else {
        icon?.invoke() // expect
    }
}

@Composable
fun Movable(wide: Boolean, content: @Composable () -> Unit) {
    val content = remember { movableContentOf { content() } }
    if (wide) {
        Row { content() }
    } else {
        Column { content() }
    }
}

@Composable
fun Renamed(wide: Boolean, content: @Composable () -> Unit) {
    val movableContent = remember { movableContentOf { content() } }
    if (wide) {
        movableContent()
    } else {
        movableContent()
    }
}

@Composable
fun Once(title: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column {
        title()
        content()
    }
}

@Composable
fun NotASlot(wide: Boolean, onClick: () -> Unit) {
    if (wide) {
        Button(onClick = { onClick() }) { }
    } else {
        Button(onClick = { onClick() }) { }
    }
}
