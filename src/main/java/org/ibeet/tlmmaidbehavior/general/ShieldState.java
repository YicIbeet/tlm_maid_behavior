package org.ibeet.tlmmaidbehavior.general;

/**
 * Per-maid shield bookkeeping shared by the general-combat dispatch, the shield behaviour and
 * the ranged-attack dispatcher.
 *
 * <p>0.9.1 replaces the old 8-tick cooldown with a "weapon patience" window: while the shield is
 * up, a ranged weapon may only start after {@code base + perHit * hits} ticks without being hit.
 * Each hit while the shield is raised restarts the timer and adds {@code perHit} ticks to the
 * requirement. When the window opens the shield is lowered; it stays down until the weapon fires
 * (or the window times out), then the shield may be raised again.
 *
 * <p>The hit counter is kept across a window timeout so a maid that keeps getting shot does not
 * reset her patience. It is cleared when the weapon fires or the shield is returned.
 */
public final class ShieldState {
    private boolean raised;
    private boolean owned;
    private int raiseTick;
    private int minHoldUntil;
    private int hitsWhileRaised;
    private int lastHurtTick;
    private boolean windowOpen;
    private int windowUntil;
    private boolean forcedWindow;

    public boolean owned() {
        return this.owned;
    }

    public void setOwned(boolean owned) {
        this.owned = owned;
    }

    public void onRaised(int now, int minHoldTicks) {
        this.raised = true;
        this.raiseTick = now;
        this.minHoldUntil = now + Math.max(0, minHoldTicks);
    }

    /** True during the minimum shield-hold time; no distance/target/window drop is allowed. */
    public boolean withinMinHold(int now) {
        return this.raised && now < this.minHoldUntil;
    }

    /**
     * Shield lowered. If this is a normal stop (no weapon window), the patience counter is reset;
     * a window stop keeps it so the next raise still remembers the hits.
     */
    public void onLowered() {
        this.raised = false;
        if (!this.windowOpen) {
            this.hitsWhileRaised = 0;
            this.lastHurtTick = 0;
        }
    }

    /** Called for every incoming hostile hit, including hits the shield fully blocked. */
    public void onHurt(int now) {
        if (!this.raised) {
            return;
        }
        this.hitsWhileRaised++;
        this.lastHurtTick = now;
    }

    public boolean windowOpen(int now) {
        return this.forcedWindow || (this.windowOpen && now < this.windowUntil);
    }

    /**
     * 1.3.8: keep the weapon window open for as long as the caller says so (special target inside
     * 8 blocks that is not attacking the maid). Cleared by the behaviour when the condition ends.
     */
    public void setForcedWindow(boolean forced) {
        this.forcedWindow = forced;
    }

    /**
     * True when the shield has been up long enough without a hit that the maid may lower it and
     * use her ranged weapon.
     */
    public boolean shouldYieldToWeapon(int now, int baseTicks, int perHitTicks) {
        if (!this.raised || windowOpen(now)) {
            return false;
        }
        int required = Math.max(0, baseTicks) + Math.max(0, perHitTicks) * this.hitsWhileRaised;
        int since = Math.max(this.raiseTick, this.lastHurtTick);
        return now - since >= required;
    }

    public void openWindow(int now, int ticks) {
        this.windowOpen = true;
        this.windowUntil = now + Math.max(1, ticks);
    }

    /** Weapon fired: close the window and reset patience for the next raise. */
    public void onFired(int now) {
        this.windowOpen = false;
        this.hitsWhileRaised = 0;
        this.lastHurtTick = 0;
    }

    /** Expire a window that never fired; the next raise keeps the accumulated hit count. */
    public void tick(int now) {
        if (this.windowOpen && now >= this.windowUntil) {
            this.windowOpen = false;
        }
    }

    /** Combat ended / shield returned: forget everything. */
    public void reset() {
        this.raised = false;
        this.owned = false;
        this.raiseTick = 0;
        this.minHoldUntil = 0;
        this.hitsWhileRaised = 0;
        this.lastHurtTick = 0;
        this.windowOpen = false;
        this.windowUntil = 0;
        this.forcedWindow = false;
    }
}
