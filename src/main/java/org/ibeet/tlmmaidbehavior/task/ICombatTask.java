package org.ibeet.tlmmaidbehavior.task;

/**
 * Marker for the mod's own combat tasks (General Combat / Smart Combat).
 *
 * <p>Shared combat services that must run for both tasks (combat retreat, potion use) gate on this
 * interface instead of a concrete task class. It is deliberately empty: it only says "this task is
 * one of ours and wants the shared combat layer".
 */
public interface ICombatTask {
}
