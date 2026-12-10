fun Modifier.pressScale(): Modifier = composed { // expect
    val scale by animateFloatAsState(1f)
    graphicsLayer { scaleX = scale }
}

fun Modifier.shimmer(enabled: Boolean): Modifier {
    if (!enabled) return this
    return composed { this } // expect
}

fun Modifier.padded(): Modifier = padding(8.dp)

fun Modifier.node(): Modifier = this then PressScaleElement

fun notAModifier() = composed { }

@Suppress("ModifierComposed")
fun Modifier.legacy(): Modifier = composed { this }
