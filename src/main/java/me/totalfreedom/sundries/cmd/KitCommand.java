package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.regex.Pattern;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.sundries.kit.Kit;
import me.totalfreedom.sundries.kit.KitService;
import me.totalfreedom.totalfreedommod.cmd.internal.FuzzyMatch;

public abstract class KitCommand extends SundriesCommand
{
    private static final int KITS_PER_PAGE = 40;

    protected static final Pattern VALID_NAME = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    protected final KitService kits()
    {
        return services().require(KitService.class);
    }

    protected List<String> matchingKits(String partial)
    {
        return FuzzyMatch.filter(kits().getKitNames(), partial);
    }

    /**
     * Completes only the kits {@code sender} is allowed to replace or delete.
     */
    protected List<String> changeableKits(Player sender, String partial, String othersPermission)
    {
        return FuzzyMatch.filter(kits().getKits()
                                       .stream()
                                       .filter(kit -> canChange(sender, kit, othersPermission))
                                       .map(Kit::name)
                                       .sorted(String.CASE_INSENSITIVE_ORDER)
                                       .toList(),
                partial);
    }

    /**
     * @return Whether {@code sender} created {@code kit} or has {@code othersPermission}.
     */
    protected boolean canChange(Player sender, Kit kit, String othersPermission)
    {
        return kit.creator().equals(sender.getUniqueId()) || plugin().ranks().hasPermission(sender, othersPermission);
    }

    /**
     * Shows one page of kit names, with clickable arrows to the pages either side.
     */
    protected void listKits(Player sender, int page)
    {
        final List<String> names = kits().getKitNames();

        if (names.isEmpty())
        {
            msg(sender, "<red>There aren't any kits. Create one with /createkit.");
            return;
        }

        final int pages = (names.size() + KITS_PER_PAGE - 1) / KITS_PER_PAGE;

        if (page < 1 || page > pages)
        {
            msg(sender, "<red>Pick a page from 1 to <pages>.",
                    Placeholder.unparsed("pages", String.valueOf(pages)));
            return;
        }

        final List<String> shown = names.stream()
                                        .skip((long) (page - 1) * KITS_PER_PAGE)
                                        .limit(KITS_PER_PAGE)
                                        .toList();

        success(sender, "<success>Kits (page <page>/<pages>): <highlight><kits></highlight>",
                Placeholder.unparsed("page", String.valueOf(page)),
                Placeholder.unparsed("pages", String.valueOf(pages)),
                nameList("kits", shown));

        if (pages > 1)
            success(sender, "<highlight><previous></highlight> <gray>|</gray> <highlight><next></highlight>",
                    Placeholder.component("previous", pageButton(sender, "[« Previous]", page - 1, page > 1)),
                    Placeholder.component("next", pageButton(sender, "[Next »]", page + 1, page < pages)));
    }

    /**
     * A callback rather than a /kits click, because 1.21.6+ clients ask for confirmation before
     * running a permission-gated plugin command from the chat. Grayed out at either end, so that
     * buttons stay in the same place on every page.
     */
    private Component pageButton(Player sender, String label, int page, boolean enabled)
    {
        final Component text = Component.text(label);

        if (!enabled)
            return text.color(NamedTextColor.GRAY);

        return text.clickEvent(ClickEvent.callback(audience -> listKits(sender, page),
                ClickCallback.Options.builder()
                                     .uses(ClickCallback.UNLIMITED_USES)
                                     .build()));
    }
}
