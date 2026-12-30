package me.totalfreedom.sundries.cmd;

import java.util.List;
import java.util.function.LongBinaryOperator;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import me.totalfreedom.api.cmd.SourceType;
import me.totalfreedom.api.cmd.annotation.*;

@Command(name = "exp", description = "Shows or changes your experience. Add L to an amount for levels, such as 30L.", usage = "/exp [set <amount> | give <amount> | take <amount> | reset]", aliases = {"xp"})
@Permission(permission = "tfm.player.exp", source = SourceType.ONLY_IN_GAME)
public class Command_exp extends SundriesCommand
{
    private static final String OTHERS = "tfm.admin.exp.others";

    // Level 21,000 takes just under 2 billion points, which is close to the most an int can hold
    private static final int MAX_LEVEL = 21_000;
    private static final int MAX_POINTS = 2_000_000_000;

    // Up to 9 digits, so that it always fits in an int
    private static final String AMOUNT_PATTERN = "\\d{1,9}[lL]?";

    @Completer(value = "", position = 0)
    public List<String> completeShow(Player sender, String partial)
    {
        return completeTarget(sender, partial);
    }

    @Completer(value = "set", position = 1)
    public List<String> completeSet(Player sender, String partial)
    {
        return completeTarget(sender, partial);
    }

    @Completer(value = "give", position = 1)
    public List<String> completeGive(Player sender, String partial)
    {
        return completeTarget(sender, partial);
    }

    @Completer(value = "take", position = 1)
    public List<String> completeTake(Player sender, String partial)
    {
        return completeTarget(sender, partial);
    }

    @Completer(value = "reset", position = 0)
    public List<String> completeReset(Player sender, String partial)
    {
        return completeTarget(sender, partial);
    }

    @Callback
    public void showOwn(Player sender)
    {
        show(sender, sender);
    }

    @Callback
    @Permission(permission = OTHERS, source = SourceType.ONLY_IN_GAME)
    public void show(Player sender, Player target)
    {
        final int needed = target.getExperiencePointsNeededForNextLevel();

        success(sender, "<success><highlight><player></highlight> has <highlight><points></highlight> exp (level <highlight><level></highlight>) and needs <highlight><needed></highlight> more to level up.",
                playerName("player", target),
                Placeholder.unparsed("points", String.valueOf(target.calculateTotalExperiencePoints())),
                Placeholder.unparsed("level", String.valueOf(target.getLevel())),
                Placeholder.unparsed("needed", String.valueOf(needed - Math.round(target.getExp() * needed))));
    }

    @Callback
    @Subcommand("set")
    public void setOwn(Player sender, String amount)
    {
        change(sender, sender, amount, (current, value) -> value);
    }

    @Callback
    @Subcommand("set")
    @Permission(permission = OTHERS, source = SourceType.ONLY_IN_GAME)
    public void set(Player sender, String amount, Player target)
    {
        change(sender, target, amount, (current, value) -> value);
    }

    @Callback
    @Subcommand("give")
    public void giveOwn(Player sender, String amount)
    {
        change(sender, sender, amount, Long::sum);
    }

    @Callback
    @Subcommand("give")
    @Permission(permission = OTHERS, source = SourceType.ONLY_IN_GAME)
    public void give(Player sender, String amount, Player target)
    {
        change(sender, target, amount, Long::sum);
    }

    @Callback
    @Subcommand("take")
    public void takeOwn(Player sender, String amount)
    {
        change(sender, sender, amount, (current, value) -> current - value);
    }

    @Callback
    @Subcommand("take")
    @Permission(permission = OTHERS, source = SourceType.ONLY_IN_GAME)
    public void take(Player sender, String amount, Player target)
    {
        change(sender, target, amount, (current, value) -> current - value);
    }

    @Callback
    @Subcommand("reset")
    public void resetOwn(Player sender)
    {
        change(sender, sender, "0", (current, value) -> value);
    }

    @Callback
    @Subcommand("reset")
    @Permission(permission = OTHERS, source = SourceType.ONLY_IN_GAME)
    public void reset(Player sender, Player target)
    {
        change(sender, target, "0", (current, value) -> value);
    }

    /**
     * Sets {@code target}'s points, or levels if {@code amount} ends in L, to what
     * {@code operation} makes of their current number and the amount.
     */
    private void change(Player sender, Player target, String amount, LongBinaryOperator operation)
    {
        if (!amount.matches(AMOUNT_PATTERN))
        {
            msg(sender, "<red>That's not a valid amount. Use a number like 100, or 30L for levels.");
            return;
        }

        final boolean levels = amount.toUpperCase().endsWith("L");
        final int value = Integer.parseInt(levels ? amount.substring(0, amount.length() - 1) : amount);

        if (levels)
        {
            target.setLevel(Math.clamp(operation.applyAsLong(target.getLevel(), value), 0, MAX_LEVEL));
            target.setExp(0);
        }
        else
            target.setExperienceLevelAndProgress(Math.clamp(operation.applyAsLong(target.calculateTotalExperiencePoints(), value), 0, MAX_POINTS));

        success(sender, "<success><highlight><player></highlight> now has <highlight><points></highlight> exp (level <highlight><level></highlight>).",
                playerName("player", target),
                Placeholder.unparsed("points", String.valueOf(target.calculateTotalExperiencePoints())),
                Placeholder.unparsed("level", String.valueOf(target.getLevel())));
    }

    private List<String> completeTarget(Player sender, String partial)
    {
        if (!plugin().ranks().hasPermission(sender, OTHERS))
            return List.of();

        return visibleNames(sender, partial);
    }
}
