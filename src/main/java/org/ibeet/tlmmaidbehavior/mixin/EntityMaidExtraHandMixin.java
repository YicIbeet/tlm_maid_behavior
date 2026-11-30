package org.ibeet.tlmmaidbehavior.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.item.ItemStack;
import org.ibeet.tlmmaidbehavior.ai.ExtraHandState;
import org.ibeet.tlmmaidbehavior.inventory.ExtraHandHandler;
import org.ibeet.tlmmaidbehavior.inventory.ExtraHandHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.4.0: adds the hidden extra-hand slot, its NBT persistence and the synced use state to every
 * maid.
 *
 * <p>The slot is deliberately not added to the available-inventory or tombstone wrappers: pickup
 * cannot fill it, the GUI cannot show it and the tombstone cannot duplicate it. Death is handled by
 * {@code ExtraHandState#clearAndSettle} in the global death event (1.6.1: tagged trash is deleted,
 * an unused stack goes back to the backpack).
 */
@Mixin(EntityMaid.class)
public abstract class EntityMaidExtraHandMixin implements ExtraHandHolder {
    /**
     * 1.4.3: register the extra-hand accessors while {@code EntityMaid.<clinit>} is still running,
     * before the first {@code SynchedEntityData.Builder} is built. Mixin merges this static block
     * into the target's static initializer (after TLM's own accessors), so the ids are 56/57/58 and
     * the builder sizes its array to 59. If the ids were registered later (from the
     * {@code defineSynchedData} TAIL injection), the first saved maid of a session threw
     * {@code ArrayIndexOutOfBoundsException} and disappeared from the save. Keeping the
     * {@code defineId} calls here also keeps vanilla from logging
     * {@code defineId called for: class EntityMaid from class ExtraHandState}.
     */
    static {
        ExtraHandState.ACTIVE = SynchedEntityData.defineId(EntityMaid.class,
                EntityDataSerializers.BOOLEAN);
        ExtraHandState.ITEM = SynchedEntityData.defineId(EntityMaid.class,
                EntityDataSerializers.ITEM_STACK);
        ExtraHandState.REMAINING = SynchedEntityData.defineId(EntityMaid.class,
                EntityDataSerializers.INT);
        ExtraHandState.THROWING = SynchedEntityData.defineId(EntityMaid.class,
                EntityDataSerializers.BOOLEAN);
    }

    @Unique
    private ExtraHandHandler tlmMaidBehavior$extraHand;

    @Override
    public ExtraHandHandler tlmMaidBehavior$extraHand() {
        if (this.tlmMaidBehavior$extraHand == null) {
            this.tlmMaidBehavior$extraHand = new ExtraHandHandler();
        }
        return this.tlmMaidBehavior$extraHand;
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"), require = 0, remap = false)
    private void tlmMaidBehavior$defineExtraHandData(SynchedEntityData.Builder builder,
                                                     CallbackInfo ci) {
        builder.define(ExtraHandState.ACTIVE, false);
        builder.define(ExtraHandState.ITEM, ItemStack.EMPTY);
        builder.define(ExtraHandState.REMAINING, 0);
        builder.define(ExtraHandState.THROWING, false);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"), require = 0, remap = false)
    private void tlmMaidBehavior$saveExtraHand(CompoundTag tag, CallbackInfo ci) {
        EntityMaid maid = (EntityMaid) (Object) this;
        ItemStack stack = tlmMaidBehavior$extraHand().getStackInSlot(0);
        if (!stack.isEmpty()) {
            tag.put(ExtraHandHandler.NBT_KEY, stack.save(maid.registryAccess()));
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"), require = 0, remap = false)
    private void tlmMaidBehavior$loadExtraHand(CompoundTag tag, CallbackInfo ci) {
        EntityMaid maid = (EntityMaid) (Object) this;
        if (!tag.contains(ExtraHandHandler.NBT_KEY)) {
            return;
        }
        ItemStack stack = ItemStack.parseOptional(maid.registryAccess(),
                tag.getCompound(ExtraHandHandler.NBT_KEY));
        tlmMaidBehavior$extraHand().setStackInSlot(0, stack);
        // A half-used meal is never restored; the next server tick settles the stack by its
        // used marker (tagged = delete, untagged = back to the backpack).
        ExtraHandState.markNormalize(maid);
    }

    @Inject(method = "tick", at = @At("TAIL"), require = 0, remap = false)
    private void tlmMaidBehavior$tickExtraHand(CallbackInfo ci) {
        EntityMaid maid = (EntityMaid) (Object) this;
        if (maid.level().isClientSide()) {
            ExtraHandState.clientSync(maid);
        }
    }

    @Inject(method = "onSyncedDataUpdated", at = @At("TAIL"), require = 0, remap = false)
    private void tlmMaidBehavior$onExtraHandSynced(EntityDataAccessor<?> key, CallbackInfo ci) {
        EntityMaid maid = (EntityMaid) (Object) this;
        if (!maid.level().isClientSide()) {
            return;
        }
        if (key == ExtraHandState.ACTIVE
                || key == ExtraHandState.ITEM
                || key == ExtraHandState.REMAINING
                || key == ExtraHandState.THROWING) {
            ExtraHandState.clientSync(maid);
        }
    }
}
