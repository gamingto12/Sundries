package me.totalfreedom.sundries.cmd;

import java.util.List;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "clearinventory", description = "Clears your inventory. Your armor stays on unless you add \"all\".", usage = "/clearinventory [all | player]", aliases = {"ci", "clear", "clean", "clearinvent"})
@Permission(permission = "tfm.player.clearinventory", source = SourceType.ONLY_IN_GAME)
public class Command_clearinventory extends SundriesCommand
{
    @Completer(value = "", position = 0)
    public List<String> completePlayer(Player sender, String partial)
    {
        if (!isAdmin(sender))
            return List.of();

        return visibleNames(sender, partial);
    }

    @Callback
    public void clearSelf(Player sender)
    {
        clearExceptArmor(sender.getInventory());
        success(sender, "<success>You have cleared your inventory.");
    }

    @Callback
    @Subcommand("all")
    public void clearAll(Player sender)
    {
        sender.getInventory().clear();
        success(sender, "<success>You have cleared your inventory and armor.");
    }

    @Callback
    @Permission(permission = "tfm.admin.clearinventory.others", source = SourceType.ONLY_IN_GAME)
    public void clearOther(Player sender, Player target)
    {
        if (sender.equals(target))
        {
            clearSelf(sender);
            return;
        }

        clearExceptArmor(target.getInventory());
        success(sender, "<success>You have cleared <highlight><player></highlight>'s inventory.",
                playerName("player", target));
        success(target, plugin().vanish().canSee(target, sender)
                        ? "<success><highlight><sender></highlight> cleared your inventory."
                        : "<success>An admin cleared your inventory.",
                playerName("sender", sender));
    }

    /**
     * Clears everything but armor, so the offhand too, the same as Essentials.
     */
    private static void clearExceptArmor(PlayerInventory inventory)
    {
        inventory.setStorageContents(new ItemStack[inventory.getStorageContents().length]);
        inventory.setItemInOffHand(ItemStack.empty());
    }
}
