package com.alexgodly.taczloot;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/** Adds TACZ guns from every installed gun pack to structure chests. */
public class GunPackLoot extends LootModifier {
    public static final MapCodec<GunPackLoot> CODEC = MapCodec.unit(() -> new GunPackLoot(new LootItemCondition[0]));

    public GunPackLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        ResourceLocation table = context.getQueriedLootTableId();
        if (table == null || !Tacz.available()) {
            return loot;
        }
        String tableName = table.toString();
        boolean modded = ModdedChests.isModded(tableName);
        if (!table.getPath().startsWith("chests/") && !(modded && ModdedChests.looksLikeChest(tableName))) {
            return loot;
        }
        RandomSource random = context.getRandom();
        if (modded) {
            String tier = ModdedChests.lootFor(tableName, random);
            if (tier != null) {
                roll(context, tier, loot);
            }
        }
        List<? extends String> excluded = LootConfig.EXCLUDED_PACKS.get();
        if (LootConfig.MODE.get() == LootConfig.Mode.EQUAL) {
            if (random.nextDouble() >= LootConfig.EQUAL_CHANCE.get()) {
                return matched(loot, random);
            }
            List<Tacz.Entry> all = new ArrayList<>();
            for (Tacz.Entry e : Tacz.everything()) {
                if (!excluded.contains(e.id().getNamespace())) {
                    all.add(e);
                }
            }
            int count = 1 + random.nextInt(LootConfig.EQUAL_MAX_ITEMS.get());
            for (int i = 0; i < count && !all.isEmpty(); i++) {
                ItemStack stack = all.get(random.nextInt(all.size())).make(random);
                if (!stack.isEmpty()) {
                    loot.add(stack);
                }
            }
            return matched(loot, random);
        }
        if (random.nextDouble() >= LootConfig.GUN_PACK_CHANCE.get()) {
            return matched(loot, random);
        }
        List<ResourceLocation> guns = new ArrayList<>();
        for (ResourceLocation id : Tacz.gunIds()) {
            if (!"tacz".equals(id.getNamespace()) && !excluded.contains(id.getNamespace())) {
                guns.add(id);
            }
        }
        if (guns.isEmpty()) {
            return matched(loot, random);
        }
        ResourceLocation gun = guns.get(random.nextInt(guns.size()));
        ItemStack stack = Tacz.gun(gun);
        if (!stack.isEmpty()) {
            loot.add(stack);
        }
        return matched(loot, random);
    }

    private static ObjectArrayList<ItemStack> matched(ObjectArrayList<ItemStack> loot, RandomSource random) {
        Matching.add(loot, random);
        return loot;
    }

    /** Rolls one of this mod's tier loot tables into the chest. */
    private static void roll(LootContext context, String name, ObjectArrayList<ItemStack> loot) {
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                ResourceLocation.parse(name));
        net.minecraft.world.level.storage.loot.LootTable t = context.getLevel().getServer().reloadableRegistries().getLootTable(key);
        if (t != net.minecraft.world.level.storage.loot.LootTable.EMPTY) {
            t.getRandomItemsRaw(context, loot::add);
        }
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
