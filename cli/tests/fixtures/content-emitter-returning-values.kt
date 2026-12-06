@Composable
fun Header(title: String): Dp { // expect
    Text(title)
    return 56.dp
}

@Composable
fun Nested(): Boolean { // expect
    Column {
        Text("a")
    }
    return true
}

@Composable
fun OnlyReturns(): Dp {
    val padding = LocalSpacing.current
    return padding.screen
}

@Composable
fun OnlyEmits(title: String) {
    Text(title)
}

@Composable
fun rememberThing(): Thing {
    LaunchedEffect(Unit) { }
    return remember { Thing() }
}

@Composable
fun textStyle(): TextStyle {
    val style = TextStyle(fontSize = 12.sp)
    return style
}

@Composable
fun rememberDrawer(expanded: Boolean): DrawerState {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    return if (!expanded) {
        drawerState
    } else {
        DrawerState(DrawerValue.Closed)
    }
}

@Composable
fun rememberTabs(viewModel: TabsViewModel): List<TabContent> {
    val topics = TabContent(Sections.Topics) {
        TabWithSections(viewModel.topics)
    }
    return listOf(topics)
}

@Composable
fun EmitsInBranch(show: Boolean): Boolean { // expect
    if (show) {
        Text("shown")
    }
    return show
}
