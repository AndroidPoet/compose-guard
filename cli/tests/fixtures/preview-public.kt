@Preview
@Composable
fun ProfileCardPreview() { // expect
    ProfileCard(sampleUser)
}

@PreviewLightDark
@Composable
fun ThemedPreview() { // expect
}

@ThemePreviews
@Composable
fun MultiPreview() { // expect
}

@Preview(showBackground = true)
@Composable
private fun PrivatePreview() {
}

@Preview
@Composable
internal fun InternalPreview() {
}

@Composable
fun NotAPreview() {
}
