package me.totalfreedom.sundries.skull;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import me.totalfreedom.totalfreedommod.FreedomPlugin;
import me.totalfreedom.totalfreedommod.FreedomService;

public class SkullService extends FreedomService
{
    private static final String ACCOUNT_URL = "https://api.minecraftservices.com/minecraft/profile/lookup/name/";
    private static final String PROFILE_URL = "https://sessionserver.mojang.com/session/minecraft/profile/";

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

    private static final long CACHE_DURATION = Duration.ofMinutes(15).toNanos();
    private static final long MISS_CACHE_DURATION = Duration.ofMinutes(1).toNanos();
    private static final int MAX_CACHED_SKINS = 500;

    private final SequencedMap<String, CachedSkin> skins = new LinkedHashMap<>(16, 0.75f, true);
    private final Map<String, CompletableFuture<Optional<Skin>>> pending = new HashMap<>();

    private HttpClient client;

    public SkullService(FreedomPlugin plugin)
    {
        super(plugin);
    }

    @Override
    public synchronized void onStart()
    {
        client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    public synchronized void onStop()
    {
        final var requests = List.copyOf(pending.values());

        pending.clear();
        skins.clear();

        if (client != null)
        {
            client.shutdownNow();
            client = null;
        }

        requests.forEach(request -> request.cancel(true));
    }

    /**
     * @return Whether {@code name} matches the expected Minecraft username format
     */
    public static boolean isValidUsername(String name)
    {
        return USERNAME.matcher(name).matches();
    }

    /**
     * @return The cached skin for {@code name}, if available and still valid
     */
    public synchronized Optional<Skin> getCachedSkin(String name)
    {
        final CachedSkin cached = getCached(normalize(name));

        return cached == null ? Optional.empty() : cached.skin();
    }

    /**
     * Fetches the skin belonging to {@code name}, using the cached result when available
     * Simultaneous requests for the same account share a single lookup
     *
     * @return The skin, or empty if the account or its textures could not be found
     */
    public synchronized CompletableFuture<Optional<Skin>> fetchSkin(String name)
    {
        if (client == null)
            return CompletableFuture.failedFuture(new IllegalStateException("Skin service is stopped."));

        if (!isValidUsername(name))
            return CompletableFuture.completedFuture(Optional.empty());

        final String key = normalize(name);
        final CachedSkin cached = getCached(key);

        if (cached != null)
            return CompletableFuture.completedFuture(cached.skin());

        final CompletableFuture<Optional<Skin>> existing = pending.get(key);

        if (existing != null)
            return existing.copy();

        final CompletableFuture<Optional<Skin>> lookup = lookupSkin(client, name);

        pending.put(key, lookup);

        lookup.whenComplete((skin, throwable) ->
        {
            synchronized (this)
            {
                if (!pending.remove(key, lookup))
                    return;

                if (throwable == null)
                    cacheSkin(key, skin);
            }
        });

        return lookup.copy();
    }

    /**
     * Creates a player head with the signed textures belonging to {@code skin}
     * Must be called on the main server thread
     */
    public ItemStack createSkull(Skin skin)
    {
        final PlayerProfile profile = Bukkit.createProfileExact(skin.uuid(), skin.name());
        profile.setProperty(new ProfileProperty("textures", skin.value(), skin.signature()));

        final ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        final SkullMeta meta = (SkullMeta) skull.getItemMeta();

        meta.setPlayerProfile(profile);
        skull.setItemMeta(meta);

        return skull;
    }

    /**
     * Creates a player head with the default skin determined by the player's
     * offline mode UUID when no Minecraft account or skin is available
     */
    public ItemStack createDefaultSkull(String name)
    {
        final UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name)
                .getBytes(StandardCharsets.UTF_8));

        final ItemStack skull = new ItemStack(Material.PLAYER_HEAD);

        skull.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile()
                .name(name)
                .uuid(uuid)
                .build());

        return skull;
    }

    /**
     * Looks up the account's official UUID before requesting its signed textures,
     * since the server may have assigned the player an offline mode UUID
     */
    private CompletableFuture<Optional<Skin>> lookupSkin(HttpClient client, String name)
    {
        return request(client, ACCOUNT_URL + name)
                .thenCompose(account ->
                {
                    if (account.isEmpty())
                        return CompletableFuture.completedFuture(Optional.<JsonObject>empty());

                    final String id = account.get().get("id").getAsString();

                    return request(client, PROFILE_URL + id + "?unsigned=false");
                })
                .thenApply(profile -> profile.flatMap(this::parseSkin));
    }

    /**
     * Extracts the signed textures property from a Mojang session profile
     */
    private Optional<Skin> parseSkin(JsonObject profile)
    {
        final UUID uuid = parseUUID(profile.get("id").getAsString());
        final String name = profile.get("name").getAsString();

        for (JsonElement element : profile.getAsJsonArray("properties"))
        {
            final JsonObject property = element.getAsJsonObject();

            if (!property.get("name").getAsString().equals("textures"))
                continue;

            if (!property.has("value") || !property.has("signature"))
                continue;

            return Optional.of(new Skin(uuid, name,
                    property.get("value").getAsString(),
                    property.get("signature").getAsString()));
        }

        return Optional.empty();
    }

    /**
     * Makes an asynchronous request to Minecraft Services or the Mojang session server
     * Missing accounts return empty, HTTP errors complete the request
     */
    private CompletableFuture<Optional<JsonObject>> request(HttpClient client, String url)
    {
        final HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("User-Agent", "Sundries")
                .GET()
                .build();

        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenCompose(response -> switch (response.statusCode())
                {
                    case 200 -> CompletableFuture.completedFuture(
                            Optional.of(JsonParser.parseString(response.body()).getAsJsonObject()));
                    case 204, 404 -> CompletableFuture.completedFuture(Optional.empty());
                    case 429 -> CompletableFuture.failedFuture(new IOException("Minecraft Services is rate limiting requests."));
                    default -> CompletableFuture.failedFuture(new IOException("Unexpected response from Minecraft Services: HTTP " + response.statusCode()));
                });
    }

    private CachedSkin getCached(String key)
    {
        final CachedSkin cached = skins.get(key);

        if (cached == null)
            return null;

        if (cached.expired())
        {
            skins.remove(key);
            return null;
        }

        return cached;
    }

    private void cacheSkin(String key, Optional<Skin> skin)
    {
        skins.put(key, new CachedSkin(skin));

        if (skins.size() > MAX_CACHED_SKINS)
            skins.pollFirstEntry();
    }

    private static UUID parseUUID(String id)
    {
        if (id.length() != 32)
            throw new IllegalArgumentException("Invalid Minecraft UUID: " + id);

        return new UUID(Long.parseUnsignedLong(id, 0, 16, 16),
                Long.parseUnsignedLong(id, 16, 32, 16));
    }

    private static String normalize(String name)
    {
        return name.toLowerCase(Locale.ROOT);
    }

    /**
     * Missing skins expire sooner so newly available accounts can be looked up again
     */
    private record CachedSkin(Optional<Skin> skin, long created)
    {
        private CachedSkin(Optional<Skin> skin)
        {
            this(skin, System.nanoTime());
        }

        private boolean expired()
        {
            final long duration = skin.isPresent() ? CACHE_DURATION : MISS_CACHE_DURATION;

            return System.nanoTime() - created >= duration;
        }
    }

    public record Skin(UUID uuid, String name, String value, String signature)
    {
    }
}