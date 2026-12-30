package me.totalfreedom.sundries.cmd;

import org.bukkit.entity.Player;

/**
 * Opens other players' inventories through OpenInv, which also works on offline players and
 * decides who may edit what.
 */
abstract class InventoryCommand extends SundriesCommand
{
    private static final String OPENINV = "OpenInv";

    protected final void runOpenInv(Player sender, String command, String target)
    {
        if (!server().getPluginManager().isPluginEnabled(OPENINV))
        {
            msg(sender, "<red>OpenInv isn't installed, so you can't open other players' inventories.");
            return;
        }

        sender.performCommand(String.format("%s %s", command, target));
    }
}
