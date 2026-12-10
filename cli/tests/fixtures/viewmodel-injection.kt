@Composable
fun ProfileScreen() {
    val viewModel = hiltViewModel<ProfileViewModel>() // expect
    ProfileContent(viewModel.state)
}

@Composable
fun TypedScreen(modifier: Modifier = Modifier) {
    val vm: SettingsViewModel = viewModel() // expect
    Text(vm.title, modifier)
}

@Composable
fun KoinScreen() {
    val vm = koinViewModel<HomeViewModel>() // expect
}

@Composable
fun Injected(viewModel: ProfileViewModel = hiltViewModel()) {
    ProfileContent(viewModel.state)
}

@Composable
fun InCallback() {
    Button(onClick = { val vm = viewModel<LateViewModel>() }) { }
}

@Composable
fun OtherFactory() {
    val state = rememberScrollState()
    val repo = remember { viewModelStore() }
}

class Host : Base() {
    @Composable
    override fun Content() {
        val vm = viewModel<HostViewModel>()
    }
}
