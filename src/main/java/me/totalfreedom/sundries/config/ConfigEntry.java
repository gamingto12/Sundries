package me.totalfreedom.sundries.config;

public enum ConfigEntry
{
    MESSAGES_SUCCESS_COLOR("messages.success_color"),
    MESSAGES_HIGHLIGHT_COLOR("messages.highlight_color"),
    WELCOME_MESSAGE("welcome.message"),
    TELEPORT_INVULNERABILITY_SECONDS("teleport.invulnerability_seconds"),
    TELEPORT_BACK_ON_DEATH("teleport.back_on_death"),
    TELEPORT_REQUEST_TIMEOUT_SECONDS("teleport.request_timeout_seconds"),
    TELEPORT_MAX_PENDING_REQUESTS("teleport.max_pending_requests"),
    TELEPORT_RANDOM_MIN_RANGE("teleport.random_min_range"),
    TELEPORT_RANDOM_MAX_RANGE("teleport.random_max_range"),
    TELEPORT_RANDOM_MAX_ATTEMPTS("teleport.random_max_attempts"),
    TELEPORT_RANDOM_COOLDOWN_SECONDS("teleport.random_cooldown_seconds"),
    TELEPORT_RANDOM_EXCLUDED_BIOMES("teleport.random_excluded_biomes"),
    HOMES_MAX_PER_PLAYER("homes.max_per_player"),
    WARPS_MAX_PER_PLAYER("warps.max_per_player"),
    KITS_MAX_PER_PLAYER("kits.max_per_player"),
    RADAR_MAX_RADIUS("radar.max_radius"),
    MAIL_MAX_LENGTH("mail.max_length"),
    MAIL_PER_MINUTE("mail.per_minute"),
    MAIL_MAX_INBOX("mail.max_inbox"),
    MAIL_SENDALL_DAYS("mail.sendall_days"),
    POWERTOOLS_OP_COOLDOWN_MILLIS("powertools.op_cooldown_millis"),
    POWERTOOLS_OP_SPY_INTERVAL("powertools.op_spy_interval"),
    POWERTOOLS_SPY_TAG("powertools.spy_tag"),
    AFK_AUTO_SECONDS("afk.auto_seconds"),
    AFK_NOW_AFK("afk.now_afk"),
    AFK_NO_LONGER_AFK("afk.no_longer_afk"),
    VANISH_TAB_TAG("vanish.tab_tag"),
    VANISH_ACTION_BAR("vanish.action_bar"),
    VANISH_SILENT_ACTION_BAR("vanish.silent_action_bar"),
    VANISH_ACTION_BAR_INTERVAL_TICKS("vanish.action_bar_interval_ticks"),
    VANISH_FAKE_TAG("vanish.fake_tag"),
    VANISH_VANISHED_TAG("vanish.vanished_tag"),
    VANISH_LOST_ADMIN("vanish.lost_admin"),
    SIGNS_USES_PER_SECOND("signs.uses_per_second");

    private final String path;

    ConfigEntry(String path)
    {
        this.path = path;
    }

    public String getPath()
    {
        return path;
    }
}
