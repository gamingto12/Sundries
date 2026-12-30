package me.totalfreedom.sundries.teleport;

import java.util.Set;
import java.util.UUID;

/**
 * What an import added: how many logout locations, and who now has teleports to them disabled.
 */
public record TeleportImport(int logoutLocations, Set<UUID> disabled) {}
