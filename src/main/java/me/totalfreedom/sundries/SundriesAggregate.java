package me.totalfreedom.sundries;

import java.io.InputStream;
import java.util.Properties;

import org.bukkit.inventory.MenuType;
import org.bukkit.plugin.ServicePriority;

import me.totalfreedom.api.BuildInfo;
import me.totalfreedom.api.afk.IAfkService;
import me.totalfreedom.api.vanish.IVanishService;
import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.sundries.cmd.CommandLoader;
import me.totalfreedom.sundries.afk.AfkService;
import me.totalfreedom.sundries.config.MainConfig;
import me.totalfreedom.sundries.home.HomeService;
import me.totalfreedom.sundries.ignore.IgnoreService;
import me.totalfreedom.sundries.info.InfoService;
import me.totalfreedom.sundries.importer.EssentialsImporter;
import me.totalfreedom.sundries.kit.KitService;
import me.totalfreedom.sundries.mail.MailService;
import me.totalfreedom.sundries.message.MessageService;
import me.totalfreedom.sundries.powertool.PowertoolService;
import me.totalfreedom.sundries.teleport.RandomTeleportService;
import me.totalfreedom.sundries.sign.EnchantSign;
import me.totalfreedom.sundries.sign.GameModeSign;
import me.totalfreedom.sundries.sign.HealSign;
import me.totalfreedom.sundries.sign.KitSign;
import me.totalfreedom.sundries.sign.MailSign;
import me.totalfreedom.sundries.sign.RandomTeleportSign;
import me.totalfreedom.sundries.sign.RepairSign;
import me.totalfreedom.sundries.skull.SkullService;
import me.totalfreedom.sundries.sign.SignService;
import me.totalfreedom.sundries.sign.StationSign;
import me.totalfreedom.sundries.sign.TimeSign;
import me.totalfreedom.sundries.sign.WarpSign;
import me.totalfreedom.sundries.sign.WeatherSign;
import me.totalfreedom.sundries.sql.SundriesDatabase;
import me.totalfreedom.sundries.teleport.TeleportService;
import me.totalfreedom.sundries.teleport.TeleportRequestService;
import me.totalfreedom.sundries.util.Disposal;
import me.totalfreedom.sundries.util.FLog;
import me.totalfreedom.sundries.vanish.VanishService;
import me.totalfreedom.sundries.vanish.VanishProtections;
import me.totalfreedom.sundries.vanish.VanishCompletions;
import me.totalfreedom.sundries.vanish.VanishNametags;
import me.totalfreedom.sundries.warp.WarpService;
import me.totalfreedom.sundries.welcome.WelcomeService;
import me.totalfreedom.totalfreedommod.framework.ServiceManager;

public class SundriesAggregate
{
    private final Sundries plugin;
    private final ServiceManager services;

    private BuildInfo buildInfo;
    private MainConfig config;

    public SundriesAggregate(Sundries plugin, FreedomPlugin api)
    {
        this.plugin = plugin;
        this.services = new ServiceManager(api);
    }

    public void enable()
    {
        buildInfo = loadBuildInfo();
        config = new MainConfig(plugin);
        config.load();

        final SundriesDatabase database = services.register(SundriesDatabase.class,
                api -> new SundriesDatabase(api, plugin.getDataFolder()));
        final TeleportService teleports = services.register(TeleportService.class,
                api -> new TeleportService(api, config, database));
        final RandomTeleportService randomTeleports = services.register(RandomTeleportService.class, api -> new RandomTeleportService(api, config, teleports));
        services.register(TeleportRequestService.class, api -> new TeleportRequestService(api, config));
        final HomeService homes = services.register(HomeService.class, api -> new HomeService(api, config, database));
        final WarpService warps = services.register(WarpService.class, api -> new WarpService(api, config, database, teleports));
        final KitService kits = services.register(KitService.class, api -> new KitService(api, config, database));
        final IgnoreService ignores = services.register(IgnoreService.class, api -> new IgnoreService(api, database));
        final MailService mail = services.register(MailService.class, api -> new MailService(api, config, database, ignores));
        services.register(MessageService.class, api -> new MessageService(api, database));
        services.register(PowertoolService.class, api -> new PowertoolService(api, config, database));
        services.register(InfoService.class, api -> new InfoService(api, plugin, config));
        services.register(SkullService.class, SkullService::new);
        services.register(WelcomeService.class, api -> new WelcomeService(api, config));
        final AfkService afk = services.register(AfkService.class, api -> new AfkService(api, config));
        final VanishService vanish = services.register(VanishService.class, api -> new VanishService(api, config, database));
        // PacketEvents is optional; without it vanished admins simply get no nametag tag
        if (plugin.getServer().getPluginManager().getPlugin("packetevents") != null)
            services.register(VanishNametags.class, api -> new VanishNametags(api, vanish));
        services.register(VanishProtections.class, api -> new VanishProtections(api, vanish));
        services.register(VanishCompletions.class, api -> new VanishCompletions(api));
        services.register(EssentialsImporter.class, api -> new EssentialsImporter(api, config, homes, warps, mail, kits, teleports));
        final SignService signs = services.register(SignService.class, api -> new SignService(api, config));
        signs.register(new WarpSign(warps));
        signs.register(new RandomTeleportSign(randomTeleports));
        signs.register(new KitSign(kits));
        signs.register(new MailSign(mail));
        signs.register(new HealSign());
        signs.register(new GameModeSign());
        signs.register(new StationSign("Loom", "tfm.player.loom", player -> MenuType.LOOM.create(player).open()));
        signs.register(new StationSign("Anvil", "tfm.player.anvil", player -> MenuType.ANVIL.create(player).open()));
        signs.register(new StationSign("Workbench", "tfm.player.workbench", player -> MenuType.CRAFTING.create(player).open()));
        signs.register(new StationSign("Grindstone", "tfm.player.grindstone", player -> MenuType.GRINDSTONE.create(player).open()));
        signs.register(new StationSign("Smithing", "tfm.player.smithing", player -> MenuType.SMITHING.create(player).open()));
        signs.register(new StationSign("Cartography", "tfm.player.cartography", player -> MenuType.CARTOGRAPHY_TABLE.create(player).open()));
        signs.register(new StationSign("Disposal", "tfm.player.disposal", Disposal::open));
        signs.register(new RepairSign());
        signs.register(new TimeSign());
        signs.register(new WeatherSign());
        signs.register(new EnchantSign());
        services.register(CommandLoader.class, CommandLoader::new);

        services.start();
        plugin.getServer().getServicesManager().register(IVanishService.class, vanish, plugin, ServicePriority.Normal);
        plugin.getServer().getServicesManager().register(IAfkService.class, afk, plugin, ServicePriority.Normal);
    }

    public void disable()
    {
        services.stop();
    }

    public ServiceManager services()
    {
        return services;
    }

    public MainConfig config()
    {
        return config;
    }

    public BuildInfo buildInfo()
    {
        return buildInfo;
    }

    private BuildInfo loadBuildInfo()
    {
        final Properties props = readResource("build.properties");
        final Properties gitprops = readResource("git.properties");

        final String author = props.getProperty("buildAuthor", "unknown");
        final String codename = props.getProperty("buildCodeName", "unknown");
        final String version = props.getProperty("buildVersion", plugin.getPluginMeta().getVersion());
        final String date = gitprops.getProperty("git.build.time", "unknown");
        final String head = gitprops.getProperty("git.commit.id.abbrev", "unknown");

        return new BuildInfo(author, codename, version, date, head);
    }

    private Properties readResource(String name)
    {
        final Properties properties = new Properties();

        try (InputStream in = plugin.getResource(name))
        {
            if (in != null)
                properties.load(in);
            else
                FLog.warn("Build resource '%s' not found in the plugin jar; using defaults.", name);
        }
        catch (Exception ex)
        {
            FLog.warn("Could not read build resource '%s'; using defaults.", name);
        }

        return properties;
    }
}
