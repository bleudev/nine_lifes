package com.bleudev.nine_lifes.util

import com.bleudev.nine_lifes.MAX_LIFES
import com.bleudev.nine_lifes.custom.NLDamageTypes
import com.bleudev.nine_lifes.custom.NLEnchantments
import com.bleudev.nine_lifes.custom.NLMobEffects
import com.mojang.brigadier.builder.ArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.commands.CommandPermissionLevels
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion
import net.minecraft.commands.suggestions.SuggestionProviders
import net.minecraft.core.HolderGetter
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.Registries
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.stats.Stats
import net.minecraft.world.InteractionHand
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.level.ExplosionDamageCalculator
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.phys.Vec3
import org.joml.Vector3fc
import org.joml.Vector4f

// Lang
fun <T> T?.requireNotNullOr(action: () -> Unit): T? {
    if (this == null) action()
    return this
}

fun Float.lerp(start: Float = 0f, end: Float = 1f): Float = start + coerceIn(0f, 1f) * (end - start)
fun Float.reverseDelta(max: Float = 1f): Float = max - this
fun Float.onlyIf(condition: Boolean, fallback: Float = 0f): Float = takeIf { condition } ?: fallback

fun CharSequence.mapString(transform: (Char) -> String): String = this.map(transform).joinToString("")

// Player
fun ServerPlayer.resetLifes() {this.lifes = MAX_LIFES}
fun ServerPlayer.revive() {
    resetLifes()
    if (isSpectator) setGameMode(GameType.SURVIVAL)
    addEffect(MobEffectInstance(NLMobEffects.AMETHYSM, 100, 0))
}
val ServerPlayer.isSurvival: Boolean get() = gameMode().isSurvival

// Networking
fun ServerPlayer.sendPacket(payload: CustomPacketPayload) = ServerPlayNetworking.send(this, payload)
fun ServerPlayer.sendPackets(vararg payloads: CustomPacketPayload) { for (i in payloads) this.sendPacket(i) }

// Utils
fun Player.consumeOneItemInHand(hand: InteractionHand) {
    if (this.gameMode()?.isSurvival == false) return
    val stack = this.getItemInHand(hand)
    if (stack.count == 1) setItemInHand(hand, ItemStack.EMPTY)
    else {
        stack.count -= 1
        setItemInHand(hand, stack)
    }
}
val ServerPlayer.playTime: Int get() = this.stats.getValue(Stats.CUSTOM, Stats.PLAY_TIME)
val ServerPlayer.currentLifesPlayTime: Int get() = this.lifesPlayTime(this.lifes)
fun Level.explode(pos: Vec3, strength: Float, damageSourceSupplier: (Level) -> DamageSource, explosionInteraction: Level.ExplosionInteraction, source: Entity? = null) = explode(
    source, damageSourceSupplier(this), ExplosionDamageCalculator(),
    pos.x, pos.y, pos.z, strength, true, explosionInteraction
)

fun LivingEntity.hurtServer(damageSourceSupplier: (Level) -> DamageSource, amount: Float): Boolean =
    (level() as? ServerLevel)?.let {
        if (amount <= 0) return@let false
        hurtServer(it, damageSourceSupplier(it), amount)
    } == true
fun LivingEntity.hurtCharged(amount: Float) = hurtServer(NLDamageTypes::chargedAmethyst, amount)
fun LivingEntity.hurtUnknown(amount: Float) = hurtServer(NLDamageTypes::unknown, amount)
fun LivingEntity.hurtUnknown(amount: Int) = hurtUnknown(amount.toFloat())
fun LivingEntity.kill(damageSourceSupplier: (Level) -> DamageSource) = hurtServer(damageSourceSupplier, Float.MAX_VALUE)
fun LivingEntity.killCharged() = kill(NLDamageTypes::chargedAmethyst)

/**
 * Returns if there is at least one [ItemStack] in inventory (including items in containers, bundles, etc.) matching given `predicate`
 */
fun Inventory.anyWithContainers(predicate: (ItemStack) -> Boolean): Boolean = this.any { it.anyWithContainers(predicate) }
private fun ItemStack.anyWithContainers(predicate: (ItemStack) -> Boolean): Boolean {
    if (predicate(this)) return true
    // Containers
    val container = this.get(DataComponents.CONTAINER)
    if (container != null) {
        for (item in container.nonEmptyItemCopyStream()) {
            if (item.anyWithContainers(predicate)) return true
        }
    }
    // Bundles
    val bundle = this.get(DataComponents.BUNDLE_CONTENTS)
    if (bundle != null) {
        for (itemTemplate in bundle.items()) {
            val item = itemTemplate.create()
            if (item.anyWithContainers(predicate)) return true
        }
    }
    // Sulfur cubes
    val sulfur = this.get(DataComponents.SULFUR_CUBE_CONTENT)
    if (sulfur != null) {
        val item = sulfur.absorbedBlockItemStack().create()
        if (item.anyWithContainers(predicate)) return true
    }
    return false
}
/**
 * Returns if this [ItemStack] is charged.
 *
 * An [ItemStack] is charged when it's enchanted with `nine_lifes:charge` enchantment with level bigger that zero.
 */
fun <T : HolderGetter<Enchantment>> ItemStack.isCharged(getter: T): Boolean = this.enchantments.getLevel(NLEnchantments.Holders.charge(getter)) > 0
/**
 * Returns if this [ItemStack] is charged.
 *
 * An [ItemStack] is charged when it's enchanted with `nine_lifes:charge` enchantment with level bigger that zero.
 */
fun <T : HolderGetter.Provider> ItemStack.isCharged(provider: T): Boolean = this.isCharged(provider.lookupOrThrow(Registries.ENCHANTMENT))
/**
 * Returns if this [ItemStack] is charged.
 *
 * An [ItemStack] is charged when it's enchanted with `nine_lifes:charge` enchantment with level bigger that zero.
 */
fun ItemStack.isCharged(server: MinecraftServer): Boolean = this.isCharged(server.registryAccess())
/**
 * Returns if this [ItemStack] is charged.
 *
 * An [ItemStack] is charged when it's enchanted with `nine_lifes:charge` enchantment with level bigger that zero.
 */
@Suppress("unused") // Public API
fun ItemStack.isCharged(level: LevelReader): Boolean = this.isCharged(level.registryAccess())

// Commands
fun <T : ArgumentBuilder<CommandSourceStack, T>> ArgumentBuilder<CommandSourceStack, T>.requiresAdmin(): T =
    requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
fun <T : Any> RequiredArgumentBuilder<CommandSourceStack, T>.suggestsServerOnly(suggestion: ServerOnlyCustomSuggestion): RequiredArgumentBuilder<CommandSourceStack, T> {
    return suggests(SuggestionProviders.serverOnly(suggestion))
}

fun SuggestionsBuilder.suggestMany(vararg integers: Int) = this.apply { for (i in integers) this.suggest(i) }

// Convert
fun Vector3fc.to4f(w: Float): Vector4f = Vector4f(x(), y(), z(), w)
