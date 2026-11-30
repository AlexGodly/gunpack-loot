package com.alexgodly.pbloot;

import java.util.function.Consumer;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;

/** Rolls one of this mod's loot tables into a chest (Minecraft 1.21 and newer). */
public final class PbTables {
    private PbTables() {
    }

    public static void roll(LootContext context, String table, Consumer<ItemStack> out) {
        ResourceKey<LootTable> key = ResourceKey.codec(Registries.LOOT_TABLE)
                .parse(JsonOps.INSTANCE, new JsonPrimitive(table)).result().orElse(null);
        if (key == null) {
            return;
        }
        LootTable t = context.getLevel().getServer().reloadableRegistries().getLootTable(key);
        if (t != LootTable.EMPTY) {
            t.getRandomItemsRaw(context, out);
        }
    }
}
