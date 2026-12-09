package com.factorycraft;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import org.jspecify.annotations.Nullable;

/**
 * Tint of a forged tool's head (client only): the colour stored on the tool
 * when its material has one, otherwise the main colour of the material's own
 * item texture, so a ruby from another mod gives a red hammer.
 */
public record ForgedTint() implements ItemTintSource {
    public static final ForgedTint INSTANCE = new ForgedTint();
    public static final MapCodec<ForgedTint> CODEC = MapCodec.unit(INSTANCE);
    private static final int WHITE = 0xFFFFFFFF;
    private static final Map<Item, Integer> TEXTURE_COLOURS = new ConcurrentHashMap<>();

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
        CustomModelData data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        if (data != null && !data.colors().isEmpty()) return 0xFF000000 | data.colors().get(0);
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return WHITE;
        String id = custom.copyTag().getStringOr("Material", "");
        if (id.isEmpty()) return WHITE;
        Item material = BuiltInRegistries.ITEM.getValue(Identifier.tryParse(id));
        if (material == null || material == Items.AIR) return WHITE;
        return TEXTURE_COLOURS.computeIfAbsent(material, ForgedTint::fromTexture);
    }

    @Override
    public MapCodec<ForgedTint> type() {
        return CODEC;
    }

    /** Forgets cached colours (resource packs changed). */
    static void clear() {
        TEXTURE_COLOURS.clear();
    }

    /** The item texture's main colour: average of its opaque pixels, colourful ones counting more, brightened for tinting. */
    static int fromTexture(Item item) {
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        Identifier texture = Identifier.fromNamespaceAndPath(key.getNamespace(), "textures/item/" + key.getPath() + ".png");
        var resource = Minecraft.getInstance().getResourceManager().getResource(texture);
        if (resource.isEmpty()) return WHITE;
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            return ToolForge.textureColour(image.getPixels(), image.getWidth(), Math.min(image.getHeight(), image.getWidth()));
        } catch (Exception e) {
            return WHITE;
        }
    }
}
