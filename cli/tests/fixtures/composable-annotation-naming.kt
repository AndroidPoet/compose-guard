@ComposableTargetMarker
annotation class Mosaic // expect

@Retention(AnnotationRetention.BINARY)
@ComposableTargetMarker(description = "Map")
public annotation class GoogleMap // expect

@ComposableTargetMarker
annotation class MosaicComposable

annotation class Plain
