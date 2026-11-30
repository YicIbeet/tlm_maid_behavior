package org.ibeet.tlmmaidbehavior.general;

import org.ibeet.tlmmaidbehavior.MaidBehaviorMod;
import org.ibeet.tlmmaidbehavior.config.MaidBehaviorConfig;

/**
 * 1.3.18: keep TLM's original danmaku speed curve (distance + Speedy) and simply add 0.6 to the
 * whole curve (slower than 1.3.17's +1.0).
 *
 * <p>TLM's formula is {@code 0.3 * (distanceFactor + 1) * (Speedy + 1) + distanceBonus}; the
 * normal path always has {@code distanceFactor = 1.0}. This class does not re-implement that
 * curve: it receives the value TLM already computed and adds {@link #SPEED_OFFSET}.
 */
public final class DanmakuSpeed {
    /** Added to TLM's computed speed; close-range / no-Speedy becomes 0.6 + 0.6 = 1.2. */
    public static final float SPEED_OFFSET = 0.6F;

    private DanmakuSpeed() {
    }

    public static float apply(float original) {
        float adjusted = original + SPEED_OFFSET;
        if (MaidBehaviorConfig.FIXED_SPEED_LOG.get()) {
            MaidBehaviorMod.LOGGER.info(
                    "[tlm_maid_behavior] fixed-speed danmaku old={} new={}", original, adjusted);
        }
        return adjusted;
    }
}
