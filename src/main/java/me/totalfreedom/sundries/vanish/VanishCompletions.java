package me.totalfreedom.sundries.vanish;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;

import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendSuggestionsEvent;
import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;

import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;

/**
 * Removes the names of players the receiver can't see from every tab completion,
 * so vanished admins don't leak through other plugins' completers.
 * Both events fire off the main thread. Bukkit's canSee is safe to call there,
 * since Paper does the same for its own name suggestions.
 */
public class VanishCompletions extends FreedomService
{
    public VanishCompletions(FreedomPlugin plugin)
    {
        super(plugin);
    }

    @Override
    public void onStart() {}

    @Override
    public void onStop() {}

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSendSuggestions(AsyncPlayerSendSuggestionsEvent event)
    {
        final Set<String> hidden = hiddenNamesFor(event.getPlayer());
        if (hidden.isEmpty())
            return;

        final Suggestions suggestions = event.getSuggestions();
        final List<Suggestion> visible = suggestions.getList()
                                                    .stream()
                                                    .filter(suggestion -> !hidden.contains(nameKey(suggestion.getText())))
                                                    .toList();
        event.setSuggestions(new Suggestions(suggestions.getRange(), visible));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAsyncTabComplete(AsyncTabCompleteEvent event)
    {
        if (!event.isHandled() || !(event.getSender() instanceof Player player))
            return;

        final Set<String> hidden = hiddenNamesFor(player);
        if (hidden.isEmpty())
            return;

        event.completions(event.completions()
                               .stream()
                               .filter(completion -> !hidden.contains(nameKey(completion.suggestion())))
                               .toList());
    }

    private Set<String> hiddenNamesFor(Player viewer)
    {
        return server.getOnlinePlayers()
                     .stream()
                     .filter(target -> !viewer.canSee(target))
                     .map(target -> nameKey(target.getName()))
                     .collect(Collectors.toSet());
    }

    private static String nameKey(String name)
    {
        return name.toLowerCase(Locale.ROOT);
    }
}
