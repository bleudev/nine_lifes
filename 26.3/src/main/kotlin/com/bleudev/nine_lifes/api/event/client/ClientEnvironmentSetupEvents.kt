package com.bleudev.nine_lifes.api.event.client

import net.fabricmc.api.EnvType
import net.fabricmc.api.Environment
import net.fabricmc.fabric.api.event.Event
import net.fabricmc.fabric.api.event.EventFactory
import org.joml.Vector3fc
import org.joml.Vector4f
import kotlin.reflect.KClass

@Environment(EnvType.CLIENT)
object ClientEnvironmentSetupEvents {
    @JvmField
    val FOG_COLOR: Event<FogColor> = createLayerEvent(FogColor::class)
    @JvmField
    val SKY_COLOR: Event<SkyColor> = createLayerEvent(SkyColor::class)
    @JvmField
    val FOG_START: Event<FogStart> = createLayerEvent(FogStart::class)
    @JvmField
    val FOG_END: Event<FogEnd> = createLayerEvent(FogEnd::class)

    private fun <V> createLayerEvent(type: KClass<EventLayer<V>>): Event<EventLayer<V>> =
        EventFactory.createArrayBacked(type.java) { callbacks -> { original, current ->
            var current = current
            for (callback in callbacks) {
                current = callback(original, current)
            }
            current
        } }


    private typealias EventLayer<T> = (original: T, current: T) -> T

    typealias FogColor = EventLayer<Vector4f>
    typealias SkyColor = EventLayer<Vector3fc>
    typealias FogStart = EventLayer<Float>
    typealias FogEnd = EventLayer<Float>
}