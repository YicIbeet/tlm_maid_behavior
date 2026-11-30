package org.ibeet.tlmmaidbehavior.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 1.4.0: direct access to the vanilla use-item fields.
 *
 * <p>The extra hand is a virtual off-hand use: {@code useItem} points at the hidden item while
 * {@code getOffhandItem()} keeps the real off-hand stack. {@code useItem}, {@code useItemRemaining},
 * {@code triggerItemUseEffects} and {@code setLivingEntityFlag} are all protected / private in
 * {@link LivingEntity}, so the accessor mixin is the narrowest way to drive them.
 */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("useItem")
    void tlmMaidBehavior$setUseItem(ItemStack stack);

    @Accessor("useItem")
    ItemStack tlmMaidBehavior$getUseItemField();

    @Accessor("useItemRemaining")
    void tlmMaidBehavior$setUseItemRemaining(int ticks);

    @Accessor("useItemRemaining")
    int tlmMaidBehavior$getUseItemRemainingField();

    @Invoker("triggerItemUseEffects")
    void tlmMaidBehavior$triggerItemUseEffects(ItemStack stack, int count);

    @Invoker("spawnItemParticles")
    void tlmMaidBehavior$spawnItemParticles(ItemStack stack, int count);

    @Invoker("setLivingEntityFlag")
    void tlmMaidBehavior$setLivingEntityFlag(int id, boolean value);
}
