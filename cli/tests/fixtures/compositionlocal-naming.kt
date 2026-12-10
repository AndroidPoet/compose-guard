val Spacing = staticCompositionLocalOf { Spacing() } // expect

internal val accentColor = compositionLocalOf { Color.Red } // expect

val currentUser: ProvidableCompositionLocal<User?> = makeLocal() // expect

val LocalSpacing = staticCompositionLocalOf { Spacing() }

val LocalUser: ProvidableCompositionLocal<User?> = compositionLocalOf { null }

val spacing = Spacing()

@Suppress("CompositionLocalNaming")
val legacyTheme = compositionLocalOf { Theme() }
