@Composable
fun ProfileScreen(vm: ProfileViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsStateWithLifecycle()
    ProfileHeader(vm) // expect
    ProfileBody(
        viewModel = vm, // expect
    )
    ProfileFooter(name = state.name, onEdit = vm::edit)
    Column(modifier) { Avatar(vm) } // expect
    track(vm)
    vm.load()
}

@Composable
fun NullableVm(vm: SettingsViewModel?) {
    Settings(vm) // expect
}

@Composable
fun NoViewModel(repo: Repository) {
    List(repo)
}

@Suppress("ViewModelForwarding")
@Composable
fun Suppressed(vm: HomeViewModel) {
    Home(vm)
}

@Composable
fun EffectKeys(vm: ScreenViewModel) {
    LaunchedEffect(vm) { vm.refresh() }
    DisposableEffect(vm) { onDispose { } }
}

@Composable
fun ScopeFunctions(vm: ScreenViewModel) {
    vm.let { Child(it) } // expect
    with(vm) { Child(this) } // expect
    vm.run { Child(this) } // expect
    vm.let { v -> Named(v) } // expect
    other.let { Child(it) }
}

@Composable
fun PresenterScreen(p: ScreenPresenter) {
    Child(p) // expect
}

@Suppress("compose:vm-forwarding-check")
@Composable
fun KtlintSuppressed(vm: HomeViewModel) {
    Home(vm)
}

@Composable
fun Shadowed(vm: ScreenViewModel) {
    listOf("hello").forEach { vm -> Text(vm) }
}

@Composable
fun GenericHolder(vm: ScreenViewModel<UiState>) {
    Child(vm) // expect
}

@Composable
fun TrailingLambdaCall(vm: ScreenViewModel) {
    Gate(viewModel = vm) { Inner() } // expect
}
