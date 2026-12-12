package com.factorycraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DamageResistant;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantable;
import net.minecraft.world.item.enchantment.Repairable;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.jspecify.annotations.Nullable;

/**
 * Forged tools: one tool of each kind (drill, hammer, chainsaw, excavating shovel,
 * multitool) made from any metal or gem, ours or another mod's. Its durability,
 * speed, mining level, damage and colour come from the material:
 * - known materials (vanilla, FactoryCraft) have hand-tuned stats;
 * - another mod's material borrows the stats of that mod's own pickaxe for it;
 * - another mod's material copies its own pickaxe or sword, or else gets the stats of the level its ore needs
 *   (iron-like for an ingot or gem with no ore found);
 * - datapacks can tune or add any material (see {@link ToolMaterials}).
 * A material without a colour of its own is tinted from its texture.
 * Some materials add a trait: igneous crystal smelts what it mines; voidnite
 * hardly ever wears out; netherite, cobalt, igneous and voidnite survive fire.
 */
@EventBusSubscriber(modid = FactoryCraft.MOD_ID)
public final class ToolForge {
    private ToolForge() {}

    public record Stats(int durability, float speed, float attack, int enchantability, int tier, int color,
                        boolean fireproof, String trait) {}

    public enum Kind {
        DRILL(3, true, 1.0F, -2.4F), HAMMER(5, false, 2.0F, -3.2F), CHAINSAW(3, false, 5.0F, -2.8F),
        SHOVEL(3, false, 2.0F, -3.2F), MULTITOOL(4, true, 3.0F, -2.6F);

        public final int materials;
        public final boolean electric;
        final float damage;
        final float attackSpeed;

        Kind(int materials, boolean electric, float damage, float attackSpeed) {
            this.materials = materials;
            this.electric = electric;
            this.damage = damage;
            this.attackSpeed = attackSpeed;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Colour value meaning "take it from the material's texture" (worked out on the client). */
    public static final int AUTO_COLOR = -1;
    /** Stats of a plain ingot or gem the forge knows nothing about: iron-like. */
    static final Stats DEFAULT = new Stats(250, 6.0F, 2.0F, 14, 2, AUTO_COLOR, false, "");

    private static final Map<String, Stats> KNOWN = new HashMap<>();

    private static void known(String id, int durability, float speed, float attack, int enchant, int tier, int color, boolean fireproof, String trait) {
        KNOWN.put(id, new Stats(durability, speed, attack, enchant, tier, color, fireproof, trait));
    }

    static {
        known("minecraft:copper_ingot", 190, 5.0F, 1.0F, 13, 1, 0xE88454, false, "");
        known("minecraft:iron_ingot", 250, 6.0F, 2.0F, 14, 2, 0xE2E2E2, false, "");
        known("minecraft:gold_ingot", 32, 12.0F, 0.0F, 22, 0, 0xFFD84A, false, "");
        known("minecraft:diamond", 1561, 8.0F, 3.0F, 10, 3, 0x6EF0E8, false, "");
        known("minecraft:emerald", 1100, 8.5F, 2.5F, 18, 3, 0x46DA78, false, "");
        known("minecraft:amethyst_shard", 300, 9.0F, 1.0F, 22, 2, 0xB98AF0, false, "");
        known("minecraft:netherite_ingot", 2031, 9.0F, 4.0F, 15, 4, 0x5A5258, true, "");
        known("factorycraft:tin_ingot", 150, 5.0F, 1.0F, 14, 1, 0xD8DEE6, false, "");
        known("factorycraft:nickel_ingot", 300, 6.0F, 2.0F, 14, 2, 0xD2C890, false, "");
        known("factorycraft:lithium_ingot", 120, 7.0F, 1.0F, 18, 1, 0xE6DCF2, false, "");
        known("factorycraft:bronze_ingot", 420, 6.5F, 2.0F, 15, 2, 0xCF8C3C, false, "");
        known("factorycraft:steel_ingot", 900, 6.5F, 2.5F, 12, 2, 0x9AA2AC, false, "");
        known("factorycraft:stainless_steel_ingot", 1250, 7.0F, 3.0F, 12, 3, 0xE2E8EE, false, "");
        known("factorycraft:tungsten_ingot", 1800, 7.0F, 3.5F, 8, 3, 0x6A727C, false, "");
        known("factorycraft:lead_ingot", 180, 4.0F, 2.5F, 9, 1, 0x8E98C4, false, "");
        known("factorycraft:cobalt_ingot", 1700, 11.0F, 3.0F, 16, 3, 0x3F6FE0, true, "");
        known("factorycraft:purpurite_ingot", 900, 10.0F, 2.0F, 20, 3, 0xC890D8, false, "");
        known("factorycraft:igneous_crystal", 1300, 8.0F, 3.0F, 12, 3, 0xFF7A2A, true, "smelt");
        known("factorycraft:voidnite_ingot", 60000, 10.0F, 5.0F, 20, 4, 0x8A60D8, true, "");
    }

    private static final Map<Item, Optional<Stats>> CACHE = new HashMap<>();

    /** Stats a tool made of {@code material} would have, or null if it isn't a usable material. */
    public static @Nullable Stats statsFor(ItemStack material) {
        if (material.isEmpty()) return null;
        synchronized (CACHE) {
            return CACHE.computeIfAbsent(material.getItem(), ToolForge::compute).orElse(null);
        }
    }

    static void clearCache() {
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    private static Optional<Stats> compute(Item item) {
        Stats base = builtIn(item);
        ToolMaterials.Entry entry = ToolMaterials.find(item);
        if (entry == null) return Optional.ofNullable(base);
        if (entry.remove()) return Optional.empty();
        return Optional.of(ToolMaterials.merge(base, entry));
    }

    /** Stats without datapacks: hand-tuned, borrowed from the material's own pickaxe, or iron-like for any ingot or gem. */
    private static @Nullable Stats builtIn(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        Stats known = KNOWN.get(id);
        if (known != null) return known;
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        if (!key.getNamespace().equals("minecraft")) return fromModPickaxe(item);
        // Vanilla: only ingots and gems (not planks or cobblestone, which repair wooden and stone tools).
        ItemStack stack = new ItemStack(item);
        if (!stack.is(tag("ingots")) && !stack.is(tag("gems"))) return null;
        return BY_TIER[Math.max(0, oreTier(materialName(item, key), "minecraft", item))];
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path));
    }

    /** Stats by mining level when a material has no tools of its own: like stone, iron, diamond and netherite tools. */
    private static final Stats[] BY_TIER = {
            new Stats(60, 4.0F, 0.0F, 20, 0, AUTO_COLOR, false, ""),
            new Stats(180, 5.0F, 1.0F, 14, 1, AUTO_COLOR, false, ""),
            new Stats(250, 6.0F, 2.0F, 14, 2, AUTO_COLOR, false, ""),
            new Stats(1200, 8.0F, 3.0F, 12, 3, AUTO_COLOR, false, ""),
            new Stats(1900, 9.0F, 4.0F, 15, 4, AUTO_COLOR, false, "")};

    /**
     * Another mod's material, best source first:
     * 1. its own pickaxe (repaired with it, or named "&lt;material&gt;_pickaxe"): durability, speed, level, damage, enchantability;
     * 2. its sword or another of its tools: durability and damage, the rest from the level of its ore;
     * 3. only the ore: the level the ore needs, plus one for rare or epic materials.
     */
    static @Nullable Stats fromModPickaxe(Item material) {
        Holder<Item> holder = material.builtInRegistryHolder();
        Identifier id = BuiltInRegistries.ITEM.getKey(material);
        String name = materialName(material, id);
        Item pickaxe = null, sword = null, other = null;
        for (Item candidate : BuiltInRegistries.ITEM) {
            if (candidate == material) continue;
            var components = candidate.components();
            Identifier cid = BuiltInRegistries.ITEM.getKey(candidate);
            Repairable repairable = components.get(DataComponents.REPAIRABLE);
            boolean repairedWith = repairable != null && repairable.items().contains(holder);
            boolean named = cid.getNamespace().equals(id.getNamespace()) && cid.getPath().startsWith(name + "_");
            if (!repairedWith && !named) continue;
            if (components.get(DataComponents.MAX_DAMAGE) == null) continue;
            String path = cid.getPath();
            if (pickaxe == null && (path.endsWith("_pickaxe") || minesStone(components.get(DataComponents.TOOL)))) pickaxe = candidate;
            else if (sword == null && path.endsWith("_sword")) sword = candidate;
            else if (other == null && (path.endsWith("_axe") || path.endsWith("_shovel") || path.endsWith("_hoe"))) other = candidate;
        }
        int oreTier = oreTier(name, id.getNamespace(), material);
        if (pickaxe == null && sword == null && other == null) {
            return oreTier < 0 ? null : BY_TIER[oreTier];
        }
        Stats base = BY_TIER[Math.max(oreTier, 2)];
        Item main = pickaxe != null ? pickaxe : sword != null ? sword : other;
        var components = main.components();
        int durability = components.getOrDefault(DataComponents.MAX_DAMAGE, base.durability());
        float speed = base.speed();
        int tier = oreTier >= 0 ? oreTier : base.tier();
        Tool tool = pickaxe != null ? components.get(DataComponents.TOOL) : null;
        if (tool != null) {
            for (Tool.Rule rule : tool.rules()) {
                var tagKey = rule.blocks().unwrapKey();
                if (tagKey.isEmpty()) continue;
                if (tagKey.get().equals(BlockTags.MINEABLE_WITH_PICKAXE) && rule.speed().isPresent()) speed = rule.speed().get();
                if (rule.correctForDrops().isPresent() && !rule.correctForDrops().get()) tier = tierOf(tagKey.get());
            }
        }
        // Damage bonus over the tool's own base, as vanilla materials count it (pickaxe base 1, sword base 3).
        float attack = base.attack();
        if (sword != null) attack = Math.max(0.0F, attackDamage(sword) - 3.0F);
        else if (pickaxe != null) attack = Math.max(0.0F, attackDamage(pickaxe) - 1.0F);
        Enchantable enchantable = components.get(DataComponents.ENCHANTABLE);
        int enchant = enchantable != null ? enchantable.value() : base.enchantability();
        boolean fireproof = components.get(DataComponents.DAMAGE_RESISTANT) != null;
        return new Stats(durability, speed, attack, enchant, Math.max(0, Math.min(4, tier)), AUTO_COLOR, fireproof, "");
    }

    private static boolean minesStone(@Nullable Tool tool) {
        if (tool == null) return false;
        for (Tool.Rule rule : tool.rules()) {
            if (rule.blocks().unwrapKey().map(BlockTags.MINEABLE_WITH_PICKAXE::equals).orElse(false) && rule.speed().isPresent()) return true;
        }
        return false;
    }

    private static float attackDamage(Item item) {
        ItemAttributeModifiers modifiers = item.components().get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) return 0.0F;
        float damage = 0.0F;
        for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            if (entry.attribute().value() == Attributes.ATTACK_DAMAGE.value()) damage += (float) entry.modifier().amount();
        }
        return damage;
    }

    /** "ruby" for c:gems/ruby, orespawn:ruby or orespawn:ruby_gem. */
    static String materialName(Item material, Identifier id) {
        for (var tag : material.builtInRegistryHolder().tags().toList()) {
            Identifier t = tag.location();
            if (!t.getNamespace().equals("c")) continue;
            for (String prefix : new String[] {"gems/", "ingots/"}) {
                if (t.getPath().startsWith(prefix) && t.getPath().length() > prefix.length()) return t.getPath().substring(prefix.length());
            }
        }
        return id.getPath().replaceFirst("_(ingot|gem|shard|crystal)$", "").replaceFirst("^raw_", "");
    }

    /**
     * Mining level the material's ore needs (0-4), plus one for a rare or epic material; -1 if no ore is found
     * and the material is no ingot or gem.
     */
    static int oreTier(String name, String namespace, Item material) {
        Block ore = null;
        TagKey<Block> ores = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores/" + name));
        var tagged = BuiltInRegistries.BLOCK.get(ores);
        if (tagged.isPresent() && tagged.get().size() > 0) ore = tagged.get().get(0).value();
        if (ore == null) {
            Block named = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(namespace, name + "_ore"));
            if (named != net.minecraft.world.level.block.Blocks.AIR) ore = named;
        }
        ItemStack stack = new ItemStack(material);
        int tier;
        if (ore != null) {
            var holder = ore.builtInRegistryHolder();
            if (holder.is(TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "needs_netherite_tool")))) tier = 4;
            else if (holder.is(BlockTags.NEEDS_DIAMOND_TOOL)) tier = 3;
            else if (holder.is(BlockTags.NEEDS_IRON_TOOL)) tier = 2;
            else tier = 1;
        } else if (stack.is(tag("ingots")) || stack.is(tag("gems"))) {
            tier = 2;
        } else {
            return -1;
        }
        var rarity = stack.getRarity();
        if (rarity == net.minecraft.world.item.Rarity.RARE || rarity == net.minecraft.world.item.Rarity.EPIC) tier++;
        return Math.min(4, tier);
    }

    private static int tierOf(TagKey<Block> incorrect) {
        if (incorrect.equals(BlockTags.INCORRECT_FOR_WOODEN_TOOL) || incorrect.equals(BlockTags.INCORRECT_FOR_GOLD_TOOL)) return 0;
        if (incorrect.equals(BlockTags.INCORRECT_FOR_STONE_TOOL)) return 1;
        if (incorrect.equals(BlockTags.INCORRECT_FOR_IRON_TOOL)) return 2;
        if (incorrect.equals(BlockTags.INCORRECT_FOR_DIAMOND_TOOL)) return 3;
        if (incorrect.equals(BlockTags.INCORRECT_FOR_NETHERITE_TOOL)) return 4;
        return 3;
    }

    private static TagKey<Block> incorrectFor(int tier) {
        return switch (tier) {
            case 0 -> BlockTags.INCORRECT_FOR_WOODEN_TOOL;
            case 1 -> BlockTags.INCORRECT_FOR_STONE_TOOL;
            case 2 -> BlockTags.INCORRECT_FOR_IRON_TOOL;
            case 3 -> BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
            default -> BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
        };
    }

    /** Main colour of an item texture for tinting a forged head (the client uses it on the material texture). {@code pixels} are ARGB; only the first frame ({@code w} x {@code h}) is used. */
    public static int textureColour(int[] pixels, int w, int h) {
        double r = 0, g = 0, b = 0, weight = 0;
        for (int i = 0; i < w * h && i < pixels.length; i++) {
            int p = pixels[i];
            if ((p >>> 24) < 128) continue;
            int pr = (p >> 16) & 0xFF, pg = (p >> 8) & 0xFF, pb = p & 0xFF;
            int max = Math.max(pr, Math.max(pg, pb)), min = Math.min(pr, Math.min(pg, pb));
            double saturation = max == 0 ? 0 : (max - min) / (double) max;
            double wgt = 0.15 + saturation * (max / 255.0);
            r += pr * wgt; g += pg * wgt; b += pb * wgt; weight += wgt;
        }
        if (weight == 0) return 0xFFFFFFFF;
        r /= weight; g /= weight; b /= weight;
        double top = Math.max(r, Math.max(g, b));
        if (top < 1) return 0xFFFFFFFF;
        double scale = 235.0 / top;  // the tint multiplies a light grey head, so lift it to full brightness
        int cr = (int) Math.min(255, r * scale), cg = (int) Math.min(255, g * scale), cb = (int) Math.min(255, b * scale);
        return 0xFF000000 | (cr << 16) | (cg << 8) | cb;
    }

    // ---------------------------------------------------------------- forging

    public static Item itemFor(Kind kind) {
        return switch (kind) {
            case DRILL -> FactoryCraft.FORGED_DRILL.value();
            case HAMMER -> FactoryCraft.FORGED_HAMMER.value();
            case CHAINSAW -> FactoryCraft.FORGED_CHAINSAW.value();
            case SHOVEL -> FactoryCraft.FORGED_SHOVEL.value();
            case MULTITOOL -> FactoryCraft.MULTITOOL.value();
        };
    }

    /** Builds the finished tool of {@code kind} out of {@code material}. */
    public static ItemStack forge(Kind kind, ItemStack material, Stats stats, net.minecraft.core.HolderLookup.Provider registries) {
        ItemStack tool = new ItemStack(itemFor(kind));
        var blocks = BuiltInRegistries.BLOCK;
        List<Tool.Rule> rules = new ArrayList<>();
        rules.add(Tool.Rule.deniesDrops(blocks.getOrThrow(incorrectFor(stats.tier()))));
        List<TagKey<Block>> mines = switch (kind) {
            case DRILL, HAMMER -> List.of(BlockTags.MINEABLE_WITH_PICKAXE);
            case CHAINSAW -> List.of(BlockTags.MINEABLE_WITH_AXE);
            case SHOVEL -> List.of(BlockTags.MINEABLE_WITH_SHOVEL);
            case MULTITOOL -> List.of(BlockTags.MINEABLE_WITH_PICKAXE, BlockTags.MINEABLE_WITH_AXE,
                    BlockTags.MINEABLE_WITH_SHOVEL, BlockTags.MINEABLE_WITH_HOE);
        };
        for (TagKey<Block> tag : mines) rules.add(Tool.Rule.minesAndDrops(blocks.getOrThrow(tag), stats.speed()));
        tool.set(DataComponents.TOOL, new Tool(rules, 1.0F, 1, true));
        tool.set(DataComponents.MAX_DAMAGE, stats.durability());
        tool.set(DataComponents.DAMAGE, 0);
        tool.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Identifier.withDefaultNamespace("base_attack_damage"),
                        kind.damage + stats.attack(), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Identifier.withDefaultNamespace("base_attack_speed"),
                        kind.attackSpeed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build());
        tool.set(DataComponents.ENCHANTABLE, new Enchantable(stats.enchantability()));
        tool.set(DataComponents.REPAIRABLE, new Repairable(HolderSet.direct(material.getItem().builtInRegistryHolder())));
        if (stats.fireproof()) tool.set(DataComponents.DAMAGE_RESISTANT, new DamageResistant(registries.lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypeTags.IS_FIRE)));
        tool.set(DataComponents.ITEM_NAME, Component.translatable("item.factorycraft.forged." + kind.id(), materialName(material)));
        // No colour: the client takes it from the material's texture (see ForgedTint).
        if (stats.color() != AUTO_COLOR) {
            tool.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(stats.color())));
        }
        String materialId = BuiltInRegistries.ITEM.getKey(material.getItem()).toString();
        CustomData.update(DataComponents.CUSTOM_DATA, tool, tag -> {
            tag.putString("Material", materialId);
            if (!stats.trait().isEmpty()) tag.putString("Trait", stats.trait());
            tag.putInt("Durability", stats.durability());
            tag.putFloat("Attack", stats.attack());
        });
        return tool;
    }

    // ---------------------------------------------------------------- keeping forged stats

    private static final Identifier BASE_ATTACK_DAMAGE = Identifier.withDefaultNamespace("base_attack_damage");
    private static final Identifier BASE_ATTACK_SPEED = Identifier.withDefaultNamespace("base_attack_speed");

    static @Nullable Kind kindOf(Item item) {
        for (Kind kind : Kind.values()) {
            if (itemFor(kind) == item) return kind;
        }
        return null;
    }

    /**
     * What gear-levelling mods treat as a forged tool's "defaults". Bonded rebuilds a tool's durability and damage
     * from {@code getDefaultInstance()} every time it gains experience; a forged tool's real stats live on the stack,
     * so the default instance leaves out durability and damage and those mods keep the stack's own values (adding
     * their bonuses on top) instead of turning every forged tool back into the iron-like item it is registered as.
     */
    public static ItemStack forgedDefault(Item item, ItemStack stack) {
        if (kindOf(item) == null) return stack;
        stack.remove(DataComponents.MAX_DAMAGE);
        stack.remove(DataComponents.ATTRIBUTE_MODIFIERS);
        return stack;
    }

    private static final Identifier BONDED_MAX_DAMAGE = Identifier.fromNamespaceAndPath("bonded", "max_damage_modifiers");

    /** Bonded's stored base durability for this stack, or -1 if it has none. */
    private static int bondedBase(ItemStack stack) {
        var type = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(BONDED_MAX_DAMAGE);
        if (type == null) return -1;
        Object component = stack.get(type);
        if (component == null) return -1;
        try {
            return ((Number) component.getClass().getMethod("baseMaxDamage").invoke(component)).intValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    /**
     * Repairs forged tools that a mod already reset to the registered item's defaults (Bonded did this before
     * {@link #forgedDefault}): 250 durability and iron damage. Puts the forged durability and damage back, keeping
     * the extra durability the mod added. Returns true if anything changed.
     */
    public static boolean restoreForgedStats(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Kind kind = kindOf(stack.getItem());
        if (kind == null) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return false;
        var tag = data.copyTag();
        String materialId = tag.getStringOr("Material", "");
        if (materialId.isEmpty()) return false;
        int durability = tag.getIntOr("Durability", -1);
        float attack = tag.getFloatOr("Attack", Float.NaN);
        if (durability <= 0 || Float.isNaN(attack)) {
            // Tools forged before these were saved: work the stats out again from the material.
            Identifier id = Identifier.tryParse(materialId);
            Item material = id == null ? net.minecraft.world.item.Items.AIR : BuiltInRegistries.ITEM.getValue(id);
            if (material == net.minecraft.world.item.Items.AIR) return false;
            Stats stats = statsFor(new ItemStack(material));
            if (stats == null) return false;
            durability = stats.durability();
            attack = stats.attack();
        }
        float damage = kind.damage + attack;
        int defaultMax = stack.getItem().components().getOrDefault(DataComponents.MAX_DAMAGE, 0);
        int current = stack.getMaxDamage();

        ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        boolean attackReset = true;
        for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            if (entry.modifier().id().equals(BASE_ATTACK_DAMAGE) && Math.abs(entry.modifier().amount() - damage) < 1.0E-4) attackReset = false;
        }
        int bondedBase = bondedBase(stack);
        boolean maxReset = durability != defaultMax && current > 0
                && (attackReset || bondedBase == defaultMax || (bondedBase < 0 && current == defaultMax));
        if (maxReset) {
            int max = Math.max(1, durability + Math.max(0, current - defaultMax));
            // Drop Bonded's record of the old base; it rebuilds its bonus on top of the stack's durability next time.
            var type = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(BONDED_MAX_DAMAGE);
            if (type != null) stack.remove(type);
            stack.set(DataComponents.MAX_DAMAGE, max);
            stack.set(DataComponents.DAMAGE, Math.min(stack.getDamageValue(), max - 1));
        }
        if (attackReset) {
            ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
            for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
                Identifier id = entry.modifier().id();
                if (id.equals(BASE_ATTACK_DAMAGE) || id.equals(BASE_ATTACK_SPEED)) continue;
                builder.add(entry.attribute(), entry.modifier(), entry.slot(), entry.display());
            }
            builder.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE, damage, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
            builder.add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED, kind.attackSpeed, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, builder.build());
        }
        if (!tag.contains("Durability")) {
            int finalDurability = durability;
            float finalAttack = attack;
            CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> {
                t.putInt("Durability", finalDurability);
                t.putFloat("Attack", finalAttack);
            });
        }
        return maxReset || attackReset;
    }

    /** Checks the player's forged tools once a second (cheap: only forged items with a material are looked at). */
    @SubscribeEvent
    public static void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 20 != 7) return;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && kindOf(stack.getItem()) != null) restoreForgedStats(stack);
        }
    }

    /** "cobalt" rather than "Cobalt Ingot": a material name key, falling back to the item's own name. */
    static Component materialName(ItemStack material) {
        Identifier id = BuiltInRegistries.ITEM.getKey(material.getItem());
        String path = id.getPath().replace("_ingot", "");
        return Component.translatableWithFallback("material." + id.getNamespace() + "." + path, material.getHoverName().getString());
    }

    public static String trait(ItemStack tool) {
        CustomData data = tool.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getStringOr("Trait", "");
    }

    // ---------------------------------------------------------------- traits

    /** Igneous tools smelt what they mine. */
    @SubscribeEvent
    public static void onDrops(BlockDropsEvent event) {
        if (!"smelt".equals(trait(event.getTool())) || !(event.getLevel() instanceof ServerLevel level)) return;
        for (ItemEntity drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            var recipe = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level);
            if (recipe.isEmpty()) continue;
            ItemStack result = recipe.get().value().assemble(new SingleRecipeInput(stack));
            if (result.isEmpty()) continue;
            drop.setItem(result.copyWithCount(Math.min(result.getMaxStackSize(), result.getCount() * stack.getCount())));
        }
    }
}
