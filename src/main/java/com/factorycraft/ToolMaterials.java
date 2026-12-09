package com.factorycraft;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Forge materials from datapacks, so any mod or modpack can tune how its
 * metals and gems behave in the tool forge without code. Files go in
 * {@code data/<namespace>/factorycraft_tool_materials/<anything>.json}, one
 * object or an array:
 *
 * <pre>
 * {"item": "orespawn:ruby", "durability": 1800, "speed": 9.0, "attack": 3.5, "enchantability": 18,
 *  "tier": 3, "color": "#E0115F", "fireproof": false, "trait": ""}
 * {"tag": "#c:gems/amethyst", "durability": 600}
 * {"item": "minecraft:gold_ingot", "remove": true}
 * </pre>
 *
 * Every field but "item"/"tag" is optional: missing ones keep what the forge
 * would have worked out (built-in stats, the material's own pickaxe, or the
 * iron-like default). "tier" is the mining level: 0 wood/gold, 1 stone, 2
 * iron, 3 diamond, 4 netherite. "trait" can be "smelt" (smelts what it mines).
 * "remove" makes the item unusable in the forge. A "color" left out is taken
 * from the material's texture on the client. Reloaded with /reload.
 */
@EventBusSubscriber(modid = FactoryCraft.MOD_ID)
public final class ToolMaterials {
    private static final Logger LOGGER = LogUtils.getLogger();
    static final String FOLDER = "factorycraft_tool_materials";

    /** One datapack entry; null fields were not given. */
    record Entry(@Nullable Integer durability, @Nullable Float speed, @Nullable Float attack, @Nullable Integer enchantability,
                 @Nullable Integer tier, @Nullable Integer color, @Nullable Boolean fireproof, @Nullable String trait, boolean remove) {}

    private static volatile Map<Item, Entry> byItem = Map.of();
    private static volatile List<Map.Entry<TagKey<Item>, Entry>> byTag = List.of();
    /** Entries loaded on the last (re)load, for the self-test. */
    static int loaded;

    private ToolMaterials() {}

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        load(event.getServer().getResourceManager());
    }

    @SubscribeEvent
    public static void onReload(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) load(event.getPlayerList().getServer().getResourceManager());
    }

    static void load(ResourceManager manager) {
        List<JsonObject> entries = new ArrayList<>();
        Map<Identifier, Resource> files = new TreeMap<>(manager.listResources(FOLDER, id -> id.getPath().endsWith(".json")));
        for (Map.Entry<Identifier, Resource> file : files.entrySet()) {
            try (Reader reader = file.getValue().openAsReader()) {
                JsonElement json = JsonParser.parseReader(reader);
                if (json.isJsonArray()) {
                    for (JsonElement e : json.getAsJsonArray()) entries.add(e.getAsJsonObject());
                } else {
                    entries.add(json.getAsJsonObject());
                }
            } catch (Exception e) {
                LOGGER.warn("FactoryCraft: bad tool material file {}: {}", file.getKey(), e.toString());
            }
        }
        apply(entries);
    }

    static synchronized void apply(List<JsonObject> entries) {
        Map<Item, Entry> items = new HashMap<>();
        List<Map.Entry<TagKey<Item>, Entry>> tags = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int count = 0;
        for (JsonObject json : entries) {
            try {
                Entry entry = new Entry(intOr(json, "durability"), floatOr(json, "speed"), floatOr(json, "attack"),
                        intOr(json, "enchantability"), tierOr(json), colorOr(json),
                        json.has("fireproof") ? json.get("fireproof").getAsBoolean() : null,
                        json.has("trait") ? json.get("trait").getAsString() : null,
                        json.has("remove") && json.get("remove").getAsBoolean());
                if (json.has("tag")) {
                    String tag = json.get("tag").getAsString().replaceFirst("^#", "");
                    tags.add(Map.entry(TagKey.create(Registries.ITEM, Identifier.parse(tag)), entry));
                } else {
                    Identifier id = Identifier.parse(json.get("item").getAsString());
                    Item item = BuiltInRegistries.ITEM.getValue(id);
                    if (item == Items.AIR) {
                        // Another mod's material that isn't installed: fine, just skip it quietly.
                        if (seen.add(id.getNamespace())) LOGGER.debug("FactoryCraft: tool materials for absent mod {}", id.getNamespace());
                        continue;
                    }
                    items.put(item, entry);
                }
                count++;
            } catch (RuntimeException e) {
                LOGGER.warn("FactoryCraft: skipped tool material {}: {}", json, e.toString());
            }
        }
        byItem = Map.copyOf(items);
        byTag = List.copyOf(tags);
        loaded = count;
        ToolForge.clearCache();
        if (count > 0) LOGGER.info("FactoryCraft: {} datapack tool materials loaded", count);
    }

    /** The datapack entry for this material: by item first, then the first matching tag. */
    static @Nullable Entry find(Item item) {
        Entry entry = byItem.get(item);
        if (entry != null) return entry;
        if (byTag.isEmpty()) return null;
        ItemStack stack = new ItemStack(item);
        for (Map.Entry<TagKey<Item>, Entry> tag : byTag) {
            if (stack.is(tag.getKey())) return tag.getValue();
        }
        return null;
    }

    /** Applies an entry over the stats the forge worked out (or iron-like stats when there were none). */
    static ToolForge.Stats merge(ToolForge.@Nullable Stats base, Entry entry) {
        ToolForge.Stats b = base != null ? base : ToolForge.DEFAULT;
        return new ToolForge.Stats(
                entry.durability() != null ? Math.max(1, entry.durability()) : b.durability(),
                entry.speed() != null ? entry.speed() : b.speed(),
                entry.attack() != null ? entry.attack() : b.attack(),
                entry.enchantability() != null ? entry.enchantability() : b.enchantability(),
                entry.tier() != null ? entry.tier() : b.tier(),
                entry.color() != null ? entry.color() : b.color(),
                entry.fireproof() != null ? entry.fireproof() : b.fireproof(),
                entry.trait() != null ? entry.trait() : b.trait());
    }

    private static @Nullable Integer intOr(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsInt() : null;
    }

    private static @Nullable Float floatOr(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsFloat() : null;
    }

    private static @Nullable Integer tierOr(JsonObject json) {
        if (!json.has("tier")) return null;
        int tier = json.get("tier").getAsInt();
        if (tier < 0 || tier > 4) throw new IllegalArgumentException("tier must be 0-4");
        return tier;
    }

    /** "#RRGGBB", "RRGGBB" or a number. */
    private static @Nullable Integer colorOr(JsonObject json) {
        if (!json.has("color")) return null;
        JsonElement e = json.get("color");
        if (e.getAsJsonPrimitive().isNumber()) return e.getAsInt() & 0xFFFFFF;
        return Integer.parseInt(e.getAsString().replace("#", ""), 16) & 0xFFFFFF;
    }
}
