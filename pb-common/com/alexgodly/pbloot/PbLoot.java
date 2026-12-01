package com.alexgodly.pbloot;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Finds every Point Blank gun, ammo and attachment that is registered, whichever mod or gun pack added it,
 * and puts them in structure chests.
 */
public final class PbLoot {
    public static final String MOD_ID = "point_blank_loot";
    public static final String MODE_OBJECTIVE = "pb_loot_mode";
    static final Logger LOG = LoggerFactory.getLogger("Point Blank: Loot");

    private static Set<String> defaults;
    private static List<Item> guns, everything;
    private static Class<?> gunClass, ammoClass, attachmentClass;
    private static Method compatibleAmmo, initStack;

    private PbLoot() {
    }

    /** The score the data pack reads: 0 = tiered loot, 2 = the mod handles Equal mode itself. */
    public static int modeScore() {
        return PbConfig.get().lootMode == PbConfig.Mode.EQUAL ? 2 : 0;
    }

    private static Set<String> defaults() {
        if (defaults == null) {
            Set<String> s = new HashSet<>();
            try (InputStream in = PbLoot.class.getResourceAsStream("/point_blank_loot_defaults.txt")) {
                if (in != null) {
                    new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines()
                            .map(String::trim).filter(l -> !l.isEmpty()).forEach(s::add);
                }
            } catch (Exception e) {
                LOG.warn("Could not read the default item list", e);
            }
            defaults = s;
        }
        return defaults;
    }

    private static synchronized void scan() {
        if (guns != null) {
            return;
        }
        guns = new ArrayList<>();
        everything = new ArrayList<>();
        try {
            gunClass = Class.forName("com.vicmatskiv.pointblank.item.GunItem");
            ammoClass = Class.forName("com.vicmatskiv.pointblank.item.AmmoItem");
            attachmentClass = Class.forName("com.vicmatskiv.pointblank.item.AttachmentItem");
            try {
                compatibleAmmo = gunClass.getMethod("getCompatibleAmmo");
            } catch (NoSuchMethodException ignored) {
            }
            try {
                initStack = gunClass.getMethod("initStackForCrafting", ItemStack.class);
            } catch (NoSuchMethodException ignored) {
            }
        } catch (ClassNotFoundException e) {
            LOG.warn("Point Blank not found, gun pack loot is off");
            return;
        }
        for (Item item : BuiltInRegistries.ITEM) {
            if (gunClass.isInstance(item)) {
                guns.add(item);
                everything.add(item);
            } else if (ammoClass.isInstance(item) || attachmentClass.isInstance(item)) {
                everything.add(item);
            }
        }
        LOG.info("Found {} guns and {} guns, ammo and attachments in total", guns.size(), everything.size());
    }

    private static String id(Item item) {
        var key = BuiltInRegistries.ITEM.getKey(item);
        return key.getNamespace() + ":" + key.getPath();
    }

    private static boolean excluded(Item item) {
        var key = BuiltInRegistries.ITEM.getKey(item);
        return PbConfig.get().excludedPacks.contains(key.getNamespace());
    }

    /** Adds loot to a structure chest that is being filled. */
    public static void fillChest(List<ItemStack> loot, RandomSource random) {
        scan();
        PbConfig cfg = PbConfig.get();
        if (cfg.lootMode == PbConfig.Mode.EQUAL) {
            if (random.nextDouble() >= cfg.equalChance) {
                return;
            }
            List<Item> pool = new ArrayList<>();
            for (Item i : everything) {
                if (!excluded(i)) pool.add(i);
            }
            int n = 1 + random.nextInt(cfg.equalMaxItems);
            for (int k = 0; k < n && !pool.isEmpty(); k++) {
                Item item = pool.get(random.nextInt(pool.size()));
                loot.add(stack(item, ammoClass.isInstance(item) ? 8 + random.nextInt(17) : 1));
            }
            return;
        }
        if (random.nextDouble() >= cfg.gunPackChance) {
            return;
        }
        Set<String> base = defaults();
        List<Item> extra = new ArrayList<>();
        for (Item g : guns) {
            if (!base.contains(id(g)) && !excluded(g)) extra.add(g);
        }
        if (extra.isEmpty()) {
            return;
        }
        Item gun = extra.get(random.nextInt(extra.size()));
        loot.add(stack(gun, 1));
    }

    /** Adds ammo and attachments that fit each Point Blank gun in the chest, following the settings. */
    public static void addMatching(List<ItemStack> loot, RandomSource random) {
        scan();
        if (gunClass == null || loot.isEmpty()) {
            return;
        }
        PbConfig cfg = PbConfig.get();
        List<ItemStack> extra = new ArrayList<>();
        for (ItemStack s : loot) {
            Item gun = s.getItem();
            if (!gunClass.isInstance(gun)) continue;
            boolean own = "pointblank".equals(BuiltInRegistries.ITEM.getKey(gun).getNamespace());
            boolean ammo = own ? cfg.pbGunAmmo : cfg.gunPackAmmo;
            boolean att = own ? cfg.pbGunAttachments : cfg.gunPackAttachments;
            if (ammo && compatibleAmmo != null) {
                try {
                    List<?> list = (List<?>) compatibleAmmo.invoke(gun);
                    if (list != null && !list.isEmpty() && list.get(random.nextInt(list.size())) instanceof Item a) {
                        extra.add(stack(a, 8 + random.nextInt(17)));
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
            if (att) {
                List<Item> fits = attachmentsOf(gun);
                java.util.Collections.shuffle(fits, new java.util.Random(random.nextLong()));
                int want = 1 + random.nextInt(Math.max(1, Math.min(5, cfg.attachmentsPerGun)));
                for (int i = 0; i < want && i < fits.size(); i++) {
                    extra.add(stack(fits.get(i), 1));
                }
            }
        }
        loot.addAll(extra);
    }

    /** Attachments Point Blank says fit this gun (only real items). */
    private static List<Item> attachmentsOf(Item gun) {
        java.util.LinkedHashSet<Item> out = new java.util.LinkedHashSet<>();
        Object got = null;
        try {
            got = gunClass.getMethod("getCompatibleAttachments").invoke(gun);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        if (!(got instanceof java.util.Collection<?> c) || c.isEmpty()) {
            got = field(gun, "compatibleAttachments");
        }
        if (got instanceof java.util.Collection<?> c) {
            for (Object o : c) if (o instanceof Item i) out.add(i);
        }
        if (out.isEmpty() && field(gun, "compatibleAttachmentSuppliers") instanceof java.util.Collection<?> sup) {
            for (Object o : sup) {
                try {
                    Object v = o instanceof java.util.function.Supplier<?> s ? s.get() : null;
                    if (v instanceof Item i) out.add(i);
                } catch (RuntimeException ignored) {
                }
            }
        }
        out.removeIf(i -> excluded(i));
        return new ArrayList<>(out);
    }

    private static Object field(Object o, String name) {
        try {
            java.lang.reflect.Field f = gunClass.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static ItemStack stack(Item item, int count) {
        ItemStack s = new ItemStack(item, Math.min(count, new ItemStack(item).getMaxStackSize()));
        if (initStack != null && gunClass.isInstance(item)) {
            try {
                initStack.invoke(null, s);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return s;
    }
}
