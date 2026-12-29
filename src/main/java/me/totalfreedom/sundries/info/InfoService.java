package me.totalfreedom.sundries.info;

import java.io.File;
import java.util.*;
import java.util.stream.Collectors;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;

/**
 * The pages of text in {@code info.yml}, such as the rules. {@code /sundries reload} reads the file again.
 */
public class InfoService extends FreedomService
{
    private static final String FILENAME = "info.yml";

    private final JavaPlugin sundries;
    private final MainConfig config;
    private final Map<String, Component> pages = new HashMap<>();

    public InfoService(FreedomPlugin plugin, JavaPlugin sundries, MainConfig config)
    {
        super(plugin);
        this.sundries = sundries;
        this.config = config;
    }

    @Override
    public void onStart()
    {
        final File file = new File(sundries.getDataFolder(), FILENAME);

        if (!file.exists())
            sundries.saveResource(FILENAME, false);

        // A broken file loads as empty, and Bukkit logs what's wrong with it
        final YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

        pages.putAll(yaml.getKeys(false)
                         .stream()
                         .filter(yaml::isString)
                         .collect(Collectors.toMap(name -> name.toLowerCase(Locale.ROOT),
                                 name -> parse(yaml.getString(name)),
                                 (first, second) -> second)));
        FLog.info("Loaded %d pages from %s.", pages.size(), FILENAME);
    }

    @Override
    public void onStop()
    {
        pages.clear();
    }

    public Optional<Component> getPage(String name)
    {
        return Optional.ofNullable(pages.get(name.toLowerCase(Locale.ROOT)));
    }

    public List<String> getPageNames()
    {
        return pages.keySet()
                    .stream()
                    .sorted()
                    .toList();
    }

    /**
     * Allows every MiniMessage tag, links included, since only the server's owners write the file.
     */
    private Component parse(String text)
    {
        return MiniMessage.miniMessage().deserialize(text.strip(), config.getMessageColors());
    }
}
