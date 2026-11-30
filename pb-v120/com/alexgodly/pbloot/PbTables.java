package com.alexgodly.pbloot;

import java.util.function.Consumer;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;

/** Rolls one of this mod's loot tables into a chest (Minecraft 1.20.1). */
public final class PbTables {
    private PbTables() {
    }

    public static void roll(LootContext context, String table, Consumer<ItemStack> out) {
        LootTable t = context.getResolver().getLootTable(new ResourceLocation(table));
        if (t != LootTable.EMPTY) {
            t.getRandomItemsRaw(context, out);
        }
    }
}
