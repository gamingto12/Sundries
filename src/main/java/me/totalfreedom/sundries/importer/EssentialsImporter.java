package me.totalfreedom.sundries.importer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.sundries.home.Home;
import me.totalfreedom.sundries.home.HomeService;
import me.totalfreedom.sundries.kit.Kit;
import me.totalfreedom.sundries.kit.KitService;
import me.totalfreedom.sundries.mail.Mail;
import me.totalfreedom.sundries.mail.MailService;
import me.totalfreedom.sundries.teleport.StoredLocation;
import me.totalfreedom.sundries.teleport.TeleportService;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.sundries.warp.Warp;
import me.totalfreedom.sundries.warp.WarpService;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;

/**
 * Copies Essentials's homes, warps, mail, kits, logout locations, and /tptoggle settings into
 * Sundries. Anything Sundries already has is skipped, and renamed warps and kits come out the same
 * each time, so it's safe to run again.
 */
public class EssentialsImporter extends FreedomService
{
    private static final String ESSENTIALS = "Essentials";
    private static final Pattern INVALID_NAME_CHARACTERS = Pattern.compile("[^A-Za-z0-9_-]");
    private static final int MAX_NAME_LENGTH = 32;
    // Stands in as the creator of kits and of warps with no owner on record
    private static final UUID IMPORTED_CREATOR = new UUID(0L, 0L);

    private final MainConfig config;
    private final HomeService homes;
    private final WarpService warps;
    private final MailService mail;
    private final KitService kits;
    private final TeleportService teleports;

    private boolean running;

    public EssentialsImporter(FreedomPlugin plugin, MainConfig config, HomeService homes, WarpService warps,
            MailService mail, KitService kits, TeleportService teleports)
    {
        super(plugin);
        this.config = config;
        this.homes = homes;
        this.warps = warps;
        this.mail = mail;
        this.kits = kits;
        this.teleports = teleports;
    }

    @Override
    public void onStart() {}

    @Override
    public void onStop() {}

    /**
     * Reads Essentials's files off the main thread, then stores what's new. Kits are only imported
     * while Essentials is loaded, since only its parser reads its item syntax.
     */
    public void importAll(CommandSender sender)
    {
        if (running)
        {
            tell(sender, "<red>An Essentials import is already running.");
            return;
        }

        final Path folder = server.getPluginsFolder()
                                  .toPath()
                                  .resolve(ESSENTIALS);

        if (!Files.isDirectory(folder))
        {
            tell(sender, "<red>There's no Essentials folder to import from.");
            return;
        }

        running = true;
        tell(sender, "<success>Reading Essentials' files. This takes a minute or two.");

        server.getScheduler().runTaskAsynchronously(plugin, () ->
        {
            final EssentialsFiles files = readFiles(folder);
            server.getScheduler().runTask(plugin, () -> store(sender, files));
        });
    }

    /**
     * Each import method reports whether it stored something new, so counting the trues counts the new ones.
     */
    private void store(CommandSender sender, EssentialsFiles files)
    {
        final long newWarps = files.warps()
                                   .stream()
                                   .filter(warps::importWarp)
                                   .count();
        final long newMail = files.mail()
                                  .stream()
                                  .filter(mail::importMail)
                                  .count();

        final Optional<Plugin> essentials = Optional.ofNullable(server.getPluginManager().getPlugin(ESSENTIALS));
        final Set<String> takenKitNames = new HashSet<>();
        final List<Kit> foundKits = essentials.map(found -> EssentialsKits.read(found, IMPORTED_CREATOR,
                                                      item -> !plugin.itemValidator().isCursed(item)))
                                              .orElse(List.of())
                                              .stream()
                                              .map(kit -> new Kit(uniqueName(kit.name(), takenKitNames), kit.creator(), kit.items()))
                                              .toList();
        final long newKits = foundKits.stream()
                                      .filter(kits::importKit)
                                      .count();

        final int foundHomes = files.homes()
                                    .values()
                                    .stream()
                                    .mapToInt(List::size)
                                    .sum();

        homes.importHomes(files.homes(), newHomes ->
                teleports.importTeleports(files.logoutLocations(), files.teleportDisabled(), newTeleports ->
        {
            running = false;
            tell(sender, """
                    <success>Imported from Essentials, skipping anything Sundries already had:
                    <highlight><homes></highlight> of <found_homes> homes, <highlight><warps></highlight> of <found_warps> warps, \
                    <highlight><mail></highlight> of <found_mail> mail, <highlight><kits></highlight> of <found_kits> kits, \
                    <highlight><logouts></highlight> of <found_logouts> logout locations, \
                    <highlight><disabled></highlight> of <found_disabled> players with /tptoggle off.<kit_note>""",
                    Placeholder.unparsed("homes", String.valueOf(newHomes)),
                    Placeholder.unparsed("found_homes", String.valueOf(foundHomes)),
                    Placeholder.unparsed("warps", String.valueOf(newWarps)),
                    Placeholder.unparsed("found_warps", String.valueOf(files.warps().size())),
                    Placeholder.unparsed("mail", String.valueOf(newMail)),
                    Placeholder.unparsed("found_mail", String.valueOf(files.mail().size())),
                    Placeholder.unparsed("kits", String.valueOf(newKits)),
                    Placeholder.unparsed("found_kits", String.valueOf(foundKits.size())),
                    Placeholder.unparsed("logouts", String.valueOf(newTeleports.logoutLocations())),
                    Placeholder.unparsed("found_logouts", String.valueOf(files.logoutLocations().size())),
                    Placeholder.unparsed("disabled", String.valueOf(newTeleports.disabled().size())),
                    Placeholder.unparsed("found_disabled", String.valueOf(files.teleportDisabled().size())),
                    Placeholder.unparsed("kit_note", essentials.isPresent()
                            ? " Kit lines that didn't convert are listed in the console."
                            : " Essentials isn't loaded, so kits were skipped."));
        }));
    }

    private static EssentialsFiles readFiles(Path folder)
    {
        final Map<UUID, List<Home>> foundHomes = new HashMap<>();
        final List<Mail> foundMail = new ArrayList<>();
        final Map<UUID, StoredLocation> foundLogouts = new HashMap<>();
        final Set<UUID> foundDisabled = new HashSet<>();

        yamlFiles(folder.resolve("userdata")).forEach(file -> parseUuid(baseName(file))
                .ifPresent(owner -> readYaml(file).ifPresent(user ->
                {
                    final List<Home> userHomes = readHomes(user);

                    if (!userHomes.isEmpty())
                        foundHomes.put(owner, userHomes);

                    foundMail.addAll(readMail(owner, user));
                    readLocation(user.getConfigurationSection("logoutlocation"))
                            .ifPresent(location -> foundLogouts.put(owner, location));

                    if (!user.getBoolean("teleportenabled", true))
                        foundDisabled.add(owner);
                })));

        return new EssentialsFiles(foundHomes, readWarps(folder.resolve("warps")), foundMail, foundLogouts, foundDisabled);
    }

    private static List<Home> readHomes(YamlConfiguration user)
    {
        return Optional.ofNullable(user.getConfigurationSection("homes"))
                       .map(section -> section.getKeys(false)
                                              .stream()
                                              .flatMap(name -> readLocation(section.getConfigurationSection(name))
                                                      .map(location -> new Home(name, location))
                                                      .stream())
                                              .toList())
                       .orElse(List.of());
    }

    private static List<Mail> readMail(UUID recipient, YamlConfiguration user)
    {
        return user.getMapList("mail")
                   .stream()
                   .map(entry -> toMail(recipient, entry))
                   .flatMap(Optional::stream)
                   .toList();
    }

    /**
     * Essentials mail has no id, so one is made from its contents; importing it again makes the
     * same id, which is then skipped. A console sender is saved as the text {@code null}.
     */
    private static Optional<Mail> toMail(UUID recipient, Map<?, ?> entry)
    {
        if (!(entry.get("message") instanceof String message) || !(entry.get("timestamp") instanceof Number timestamp))
            return Optional.empty();

        final UUID sender = parseUuid(String.valueOf(entry.get("sender-uuid"))).orElse(MailService.CONSOLE_SENDER);
        final String identity = String.format("%s|%s|%d|%s", recipient, sender, timestamp.longValue(), message);
        final UUID id = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));

        return Optional.of(new Mail(id, recipient, sender, message, Instant.ofEpochMilli(timestamp.longValue()),
                Boolean.TRUE.equals(entry.get("read"))));
    }

    /**
     * Essentials's warps, in file order, so renamed ones are numbered the same way each time.
     */
    private static List<Warp> readWarps(Path directory)
    {
        final Set<String> taken = new HashSet<>();

        return yamlFiles(directory).stream()
                                   .map(file -> readYaml(file).flatMap(yaml -> toWarp(file, yaml)))
                                   .flatMap(Optional::stream)
                                   .map(warp -> new Warp(uniqueName(warp.name(), taken), warp.creator(), warp.location()))
                                   .toList();
    }

    private static Optional<Warp> toWarp(Path file, YamlConfiguration yaml)
    {
        final String name = Optional.ofNullable(yaml.getString("name"))
                                    .orElseGet(() -> baseName(file));
        final UUID creator = parseUuid(yaml.getString("lastowner")).orElse(IMPORTED_CREATOR);

        return readLocation(yaml).map(location -> new Warp(name, creator, location));
    }

    /**
     * Essentials saves a world by both UUID and name; Sundries keys worlds by name.
     */
    private static Optional<StoredLocation> readLocation(ConfigurationSection section)
    {
        return Optional.ofNullable(section)
                       .filter(found -> found.isString("world-name"))
                       .map(found -> new StoredLocation(found.getString("world-name"),
                               found.getDouble("x"), found.getDouble("y"), found.getDouble("z"),
                               (float) found.getDouble("yaw"), (float) found.getDouble("pitch")));
    }

    /**
     * {@code raw} with anything Sundries rejects in a name swapped for {@code _}, cut to the length
     * limit, and numbered if an earlier name in this import already took it.
     */
    private static String uniqueName(String raw, Set<String> taken)
    {
        final String cleaned = INVALID_NAME_CHARACTERS.matcher(raw).replaceAll("_");
        final String name = IntStream.iterate(1, number -> number + 1)
                                     .mapToObj(number -> numbered(cleaned, number))
                                     .filter(candidate -> !taken.contains(candidate.toLowerCase(Locale.ROOT)))
                                     .findFirst()
                                     .orElseThrow();

        taken.add(name.toLowerCase(Locale.ROOT));
        return name;
    }

    /**
     * The first try is {@code name} itself; later ones end in their number, cut short to make room.
     */
    private static String numbered(String name, int number)
    {
        final String suffix = number == 1 ? "" : String.valueOf(number);
        final int room = MAX_NAME_LENGTH - suffix.length();

        return String.format("%s%s", name.substring(0, Math.min(name.length(), room)), suffix);
    }

    private static List<Path> yamlFiles(Path directory)
    {
        if (!Files.isDirectory(directory))
            return List.of();

        try (Stream<Path> files = Files.list(directory))
        {
            return files.filter(file -> file.getFileName().toString().endsWith(".yml"))
                        .sorted()
                        .toList();
        }
        catch (IOException ex)
        {
            FLog.warn("Could not list %s: %s", directory, ex.getMessage());
            return List.of();
        }
    }

    /**
     * @return The parsed file, or empty if it can't be read.
     */
    private static Optional<YamlConfiguration> readYaml(Path file)
    {
        try
        {
            final YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
            return Optional.of(yaml);
        }
        catch (IOException | InvalidConfigurationException ex)
        {
            FLog.warn("Skipped unreadable Essentials file %s: %s", file.getFileName(), ex.getMessage());
            return Optional.empty();
        }
    }

    private static Optional<UUID> parseUuid(String value)
    {
        if (value == null)
            return Optional.empty();

        try
        {
            return Optional.of(UUID.fromString(value));
        }
        catch (IllegalArgumentException ex)
        {
            return Optional.empty();
        }
    }

    private static String baseName(Path file)
    {
        final String name = file.getFileName().toString();
        return name.substring(0, name.length() - ".yml".length());
    }

    private void tell(CommandSender sender, String message, TagResolver... resolvers)
    {
        sender.sendMessage(MiniMessage.miniMessage().deserialize(message, config.getMessageColors(), TagResolver.resolver(resolvers)));
    }

    /**
     * What was read from Essentials's files, before anything is stored.
     */
    private record EssentialsFiles(Map<UUID, List<Home>> homes, List<Warp> warps, List<Mail> mail,
            Map<UUID, StoredLocation> logoutLocations, Set<UUID> teleportDisabled) {}
}
