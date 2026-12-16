package com.serina.maidtweaks;

/**
 * Custom home-area roaming is disabled. Idle maids use TLM's normal brain
 * RandomStroll behavior, now tuned to the same 0.4 speed / 10x7 search radius
 * that villagers use (see MaidBrainStrollMixin). MaidSleepHandler still takes
 * over at REST so they return to bed at night.
 */
public final class MaidHomeHandler {
    private MaidHomeHandler() {
    }
}
