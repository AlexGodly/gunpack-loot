package com.alexgodly.taczloot;

import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Adds ammo and attachments that fit each gun found in a chest, following the settings. */
final class Matching {
    private Matching() {
    }

    static void add(ObjectArrayList<ItemStack> loot, RandomSource random) {
        List<ItemStack> extra = new ArrayList<>();
        for (ItemStack stack : loot) {
            ResourceLocation id = Tacz.gunIdOf(stack);
            if (id == null) continue;
            boolean own = "tacz".equals(id.getNamespace());
            boolean ammo = own ? LootConfig.TACZ_AMMO.get() : LootConfig.GUN_PACK_AMMO.get();
            boolean attachments = own ? LootConfig.TACZ_ATTACHMENTS.get() : LootConfig.GUN_PACK_ATTACHMENTS.get();
            if (ammo) {
                ItemStack a = Tacz.ammoFor(id, 8 + random.nextInt(17));
                if (!a.isEmpty()) extra.add(a);
            }
            if (attachments) {
                extra.addAll(Tacz.attachmentsFor(stack, LootConfig.ATTACHMENTS_PER_GUN.get(), random));
            }
        }
        loot.addAll(extra);
    }
}
