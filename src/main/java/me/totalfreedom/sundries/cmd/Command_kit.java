package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;
import me.totalfreedom.sundries.kit.Kit;

@Command(name = "kit", description = "Get a kit.", usage = "/kit [name] [player]")
@Permission(permission = "tfm.player.kit", source = SourceType.ONLY_IN_GAME)
public class Command_kit extends KitCommand
{
    private static final String OTHERS_PERMISSION = "tfm.admin.kit.others";

    @Completer(value = "", position = 0)
    public List<String> completeKit(Player sender, String partial)
    {
        return matchingKits(partial);
    }

    @Completer(value = "", position = 1)
    public List<String> completePlayer(Player sender, String partial)
    {
        if (!plugin().ranks().hasPermission(sender, OTHERS_PERMISSION))
            return List.of();

        return visibleNames(sender, partial);
    }

    @Callback
    public void list(Player sender)
    {
        listKits(sender, 1);
    }

    @Callback
    public void giveSelf(Player sender, String name)
    {
        findKit(sender, name).ifPresent(kit ->
        {
            final int skipped = kits().giveKit(sender, kit);
            success(sender, "<success>Received kit <highlight><kit></highlight>.",
                    Placeholder.unparsed("kit", kit.name()));
            warnSkipped(sender, skipped);
        });
    }

    @Callback
    @Permission(permission = OTHERS_PERMISSION, source = SourceType.ONLY_IN_GAME)
    public void giveOther(Player sender, String name, Player target)
    {
        findKit(sender, name).ifPresent(kit ->
        {
            final int skipped = kits().giveKit(target, kit);
            success(sender, "<success>Gave kit <highlight><kit></highlight> to <highlight><target></highlight>.",
                    Placeholder.unparsed("kit", kit.name()),
                    playerName("target", target));
            success(target, plugin().vanish().canSee(target, sender)
                    ? "<success><highlight><giver></highlight> gave you kit <highlight><kit></highlight>."
                    : "<success>An admin gave you kit <highlight><kit></highlight>.",
                    playerName("giver", sender),
                    Placeholder.unparsed("kit", kit.name()));
            warnSkipped(sender, skipped);
        });
    }

    private Optional<Kit> findKit(Player sender, String name)
    {
        final Optional<Kit> found = kits().getKit(name);

        if (found.isEmpty())
            msg(sender, "<red>No kit found with that name.");

        return found;
    }

    private void warnSkipped(Player sender, int skipped)
    {
        if (skipped > 0)
            msg(sender, "<red><count> item(s) in that kit failed the item scan and were left out.",
                    Placeholder.unparsed("count", String.valueOf(skipped)));
    }
}
