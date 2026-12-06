@Composable
fun Card(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clickable(onClick = onClick)
            .clip(RoundedCornerShape(8.dp)) // expect
            .background(Color.Red, RoundedCornerShape(8.dp))
    ) { }
}

@Composable
fun Inline(modifier: Modifier = Modifier) {
    Box(Modifier.padding(4.dp).combinedClickable { }.size(40.dp).clip(CircleShape)) // expect
}

@Composable
fun Correct(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Red)
            .clickable(onClick = onClick)
    ) { }
}

@Composable
fun SeparateChains(modifier: Modifier = Modifier) {
    Box(Modifier.clickable { }) {
        Image(painter, null, Modifier.clip(CircleShape))
    }
}
