package org.ibeet.tlmmaidbehavior.inventory;

/**
 * 1.4.0: the per-maid hidden extra-hand slot.
 *
 * <p>The field lives on {@code EntityMaid} (added by {@code EntityMaidExtraHandMixin}); this
 * interface only gives the rest of the mod a typed accessor without an entity capability.
 */
public interface ExtraHandHolder {
    ExtraHandHandler tlmMaidBehavior$extraHand();
}
