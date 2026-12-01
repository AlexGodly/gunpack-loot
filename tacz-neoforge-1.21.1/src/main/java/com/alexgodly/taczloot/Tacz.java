package com.alexgodly.taczloot;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import com.mojang.logging.LogUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

/**
 * Talks to TACZ through its public API classes, looked up at runtime so this mod works with any TACZ 1.x build.
 * TACZ lists every gun, ammo and attachment it has loaded, including the ones from gun packs.
 */
final class Tacz {
    private static final Logger LOG = LogUtils.getLogger();
    private static boolean checked;
    private static boolean ok;
    private static Method allGuns, allAmmo, allAttachments, gunIndex;

    record Entry(ResourceLocation id, String kind) {
        ItemStack make(RandomSource random) {
            return switch (kind) {
                case "gun" -> gun(id);
                case "ammo" -> ammo(id, 8 + random.nextInt(17));
                default -> attachment(id);
            };
        }
    }

    private Tacz() {
    }

    static synchronized boolean available() {
        if (!checked) {
            checked = true;
            try {
                Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
                allGuns = api.getMethod("getAllCommonGunIndex");
                allAmmo = api.getMethod("getAllCommonAmmoIndex");
                allAttachments = api.getMethod("getAllCommonAttachmentIndex");
                gunIndex = api.getMethod("getCommonGunIndex", ResourceLocation.class);
                ok = true;
            } catch (ReflectiveOperationException e) {
                LOG.warn("TACZ: Loot could not find the TACZ API, gun pack loot is off", e);
            }
        }
        return ok;
    }

    private static List<ResourceLocation> ids(Method m) {
        List<ResourceLocation> out = new ArrayList<>();
        try {
            for (Object o : (Collection<?>) m.invoke(null)) {
                if (o instanceof Map.Entry<?, ?> e && e.getKey() instanceof ResourceLocation id) {
                    out.add(id);
                }
            }
        } catch (ReflectiveOperationException | ClassCastException e) {
            LOG.warn("TACZ: Loot could not read the TACZ list", e);
        }
        return out;
    }

    static List<ResourceLocation> gunIds() {
        return ids(allGuns);
    }

    static List<Entry> everything() {
        List<Entry> out = new ArrayList<>();
        for (ResourceLocation id : ids(allGuns)) out.add(new Entry(id, "gun"));
        for (ResourceLocation id : ids(allAmmo)) out.add(new Entry(id, "ammo"));
        for (ResourceLocation id : ids(allAttachments)) out.add(new Entry(id, "attachment"));
        return out;
    }

    private static ItemStack stack(String item, String key, ResourceLocation id, int count) {
        ResourceLocation itemId = ResourceLocation.fromNamespaceAndPath("tacz", item);
        if (!BuiltInRegistries.ITEM.containsKey(itemId)) {
            return ItemStack.EMPTY;
        }
        Item it = BuiltInRegistries.ITEM.get(itemId);
        ItemStack stack = new ItemStack(it, count);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(key, id.toString()));
        return stack;
    }

    static ItemStack gun(ResourceLocation id) {
        ItemStack built = build("com.tacz.guns.api.item.builder.GunItemBuilder", id, 1);
        if (!built.isEmpty()) {
            return built;
        }
        ItemStack stack = stack("modern_kinetic_gun", "GunId", id, 1);
        if (!stack.isEmpty()) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("GunFireMode", "SEMI"));
        }
        return stack;
    }

    static ItemStack ammo(ResourceLocation id, int count) {
        ItemStack built = build("com.tacz.guns.api.item.builder.AmmoItemBuilder", id, count);
        return built.isEmpty() ? stack("ammo", "AmmoId", id, count) : built;
    }

    static ItemStack attachment(ResourceLocation id) {
        ItemStack built = build("com.tacz.guns.api.item.builder.AttachmentItemBuilder", id, 1);
        return built.isEmpty() ? stack("attachment", "AttachmentId", id, 1) : built;
    }

    /** TACZ's own item builders fill in everything a fresh item needs (fire mode, ammo count and so on). */
    private static ItemStack build(String builderClass, ResourceLocation id, int count) {
        try {
            Class<?> c = Class.forName(builderClass);
            Object b = c.getMethod("create").invoke(null);
            b = c.getMethod("setId", ResourceLocation.class).invoke(b, id);
            if (count > 1) {
                try {
                    b = c.getMethod("setCount", int.class).invoke(b, count);
                } catch (NoSuchMethodException ignored) {
                }
            }
            Object out = c.getMethod("build").invoke(b);
            if (out instanceof ItemStack s) {
                if (count > 1 && s.getCount() != count) {
                    s.setCount(count);
                }
                return s;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return ItemStack.EMPTY;
    }

    /** The ammo a gun uses, read from its gun data. */
    static ItemStack ammoFor(ResourceLocation gun, int count) {
        try {
            Object opt = gunIndex.invoke(null, gun);
            Object index = opt instanceof java.util.Optional<?> o ? o.orElse(null) : opt;
            if (index == null) {
                return ItemStack.EMPTY;
            }
            Object data = index.getClass().getMethod("getGunData").invoke(index);
            Object ammoId = data.getClass().getMethod("getAmmoId").invoke(data);
            if (ammoId instanceof ResourceLocation id) {
                return ammo(id, count);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return ItemStack.EMPTY;
    }

    private static Class<?> iGunClass;
    private static boolean iGunChecked;

    private static Object iGun(ItemStack stack) {
        try {
            if (!iGunChecked) {
                iGunChecked = true;
                iGunClass = Class.forName("com.tacz.guns.api.item.IGun");
            }
            return iGunClass == null ? null : iGunClass.getMethod("getIGunOrNull", ItemStack.class).invoke(null, stack);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** The TACZ gun id of a stack, or null when it is not a TACZ gun. */
    static ResourceLocation gunIdOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Object g = iGun(stack);
        if (g == null) return null;
        try {
            Object id = iGunClass.getMethod("getGunId", ItemStack.class).invoke(g, stack);
            if (id instanceof ResourceLocation r) return r;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return rawGunId(stack);
    }

    private static ResourceLocation rawGunId(ItemStack stack) {
        CustomData d = stack.get(DataComponents.CUSTOM_DATA);
        if (d == null) return null;
        String id = d.copyTag().getString("GunId");
        return id.isEmpty() ? null : ResourceLocation.tryParse(id);
    }

    /** Up to max attachments that TACZ says fit this gun (never attachments that don't fit). */
    static List<ItemStack> attachmentsFor(ItemStack gun, int max, RandomSource random) {
        List<ItemStack> out = new ArrayList<>();
        Object g = iGun(gun);
        if (g == null || max <= 0) return out;
        java.lang.reflect.Method allow;
        try {
            allow = iGunClass.getMethod("allowAttachment", ItemStack.class, ItemStack.class);
        } catch (ReflectiveOperationException e) {
            return out;
        }
        List<ResourceLocation> ids = ids(allAttachments);
        java.util.Collections.shuffle(ids, new java.util.Random(random.nextLong()));
        int want = 1 + random.nextInt(max);
        for (ResourceLocation id : ids) {
            if (out.size() >= want) break;
            ItemStack att = attachment(id);
            if (att.isEmpty()) continue;
            try {
                if (Boolean.TRUE.equals(allow.invoke(g, gun, att))) out.add(att);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return out;
    }
}
