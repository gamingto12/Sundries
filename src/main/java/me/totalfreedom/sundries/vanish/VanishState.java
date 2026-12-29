package me.totalfreedom.sundries.vanish;

import java.time.Instant;

/**
 * How and when a player vanished.
 */
public record VanishState(boolean silent, Instant since) {}
