@Composable
fun Tags(tags: MutableList<String>) { // expect
}

@Composable
fun Lookup(
    cache: HashMap<String, Int>, // expect
    seen: java.util.ArrayList<String>?, // expect
) {
}

@Composable
fun ReadOnly(tags: List<String>, byId: Map<String, Tag>, set: ImmutableSet<Int>) {
}

@Composable
fun Factory(create: () -> MutableList<String>, wrapped: Holder<MutableList<String>>) {
}

@Composable
fun Observable(items: SnapshotStateList<String>, flow: MutableStateFlow<Int>) {
}
