package com.alexgodly.pbloot;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import net.minecraft.util.RandomSource;

/**
 * Point Blank loot for chests from other mods' structures (Apotheosis, YUNG's, When Dungeons Arise, ...).
 * Every structure gets loot by default. The tier (how good the loot is) comes from the loot table's name,
 * and can be changed per structure in the settings.
 */
public final class ModdedChests {
    /** Loot tables the data pack already fills. */
    private static final Set<String> COVERED = Set.of("minecraft", "pointblank", "alexs_pb_loot", "point_blank_loot");

    public enum Tier {
        COMMON("simple_dungeon"), MILITARY("pillager_outpost"), TEMPLE("desert_pyramid"),
        DANGEROUS("bastion_treasure"), END("end_city_treasure");

        final String table;

        Tier(String table) {
            this.table = table;
        }

        public String lootTable() {
            return "alexs_pb_loot:inject/" + table;
        }

        public static Tier parse(String s) {
            try {
                return valueOf(s.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    private static final Set<String> END = Set.of("end", "ender", "void", "endcity");
    private static final Set<String> DANGEROUS = Set.of("boss", "treasure", "vault", "bastion", "citadel", "throne",
            "reward", "rewards", "ancient", "hoard", "legendary", "epic", "lair", "final", "relic", "trial");
    private static final Set<String> TEMPLE = Set.of("temple", "pyramid", "tomb", "crypt", "catacomb", "catacombs",
            "ruin", "ruins", "stronghold", "mansion", "castle", "tower", "library", "sanctum", "shrine", "labyrinth",
            "maze", "dungeon", "dungeons", "mausoleum", "monastery", "cathedral", "palace");
    private static final Set<String> MILITARY = Set.of("outpost", "fort", "fortress", "barracks", "camp", "military",
            "bunker", "armory", "armoury", "weapon", "weapons", "weaponsmith", "pillager", "keep", "bandit", "raider",
            "illager", "guard", "watchtower", "base", "hideout", "garrison");

    private static Field idField;
    private static boolean idFieldSearched;

    private ModdedChests() {
    }

    /** The loot table's id ("namespace:path"), read without names so it works on every loader. "" if unknown. */
    public static String tableId(Object lootTable) {
        try {
            if (!idFieldSearched) {
                idFieldSearched = true;
                // The id class (ResourceLocation / Identifier), found from a real id so obfuscated names don't matter.
                Class<?> idClass = net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .getKey(net.minecraft.world.item.Items.STONE).getClass();
                for (Field f : lootTable.getClass().getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                        continue;
                    }
                    if (f.getType() == Optional.class || f.getType() == idClass) {
                        f.setAccessible(true);
                        idField = f;
                        break;
                    }
                }
            }
            if (idField == null) {
                return "";
            }
            Object v = idField.get(lootTable);
            if (v instanceof Optional<?> o) {
                v = o.orElse(null);
            }
            return v == null ? "" : v.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** Is this a chest table from another mod? id "" (unknown) counts as another mod's chest. */
    public static boolean isModded(String id) {
        if (id == null || id.isEmpty()) {
            return true;
        }
        int c = id.indexOf(':');
        String ns = c < 0 ? "minecraft" : id.substring(0, c);
        return !COVERED.contains(ns);
    }

    /** For loaders that only know the table's name: does it look like a chest? */
    public static boolean looksLikeChest(String id) {
        int c = id.indexOf(':');
        String path = id.substring(c + 1);
        return path.contains("chest") && !path.startsWith("blocks/") && !path.startsWith("entities/")
                && !path.startsWith("gameplay/") && !path.startsWith("archaeology/");
    }

    public static Tier tierFor(String id) {
        PbConfig cfg = PbConfig.get();
        for (String o : cfg.tierOverrides) {
            int eq = o.lastIndexOf('=');
            if (eq > 0 && matches(id, o.substring(0, eq).trim())) {
                Tier t = Tier.parse(o.substring(eq + 1));
                if (t != null) {
                    return t;
                }
            }
        }
        String path = id.substring(id.indexOf(':') + 1).toLowerCase(Locale.ROOT);
        Set<String> words = new java.util.HashSet<>(java.util.Arrays.asList(path.split("[/_\\-.]+")));
        if (any(words, END)) return Tier.END;
        if (any(words, DANGEROUS)) return Tier.DANGEROUS;
        if (any(words, TEMPLE)) return Tier.TEMPLE;
        if (any(words, MILITARY)) return Tier.MILITARY;
        return Tier.COMMON;
    }

    private static boolean any(Set<String> words, Set<String> keys) {
        for (String w : words) {
            if (keys.contains(w)) {
                return true;
            }
        }
        return false;
    }

    /** "mod" matches every table of that mod, "mod:path" matches that table (and tables under it). */
    static boolean matches(String id, String rule) {
        if (rule.isEmpty()) {
            return false;
        }
        if (rule.indexOf(':') < 0) {
            return id.startsWith(rule + ":");
        }
        return id.equals(rule) || id.startsWith(rule.endsWith("/") ? rule : rule + "/");
    }

    public static boolean excluded(String id) {
        for (String r : PbConfig.get().excludedStructures) {
            if (matches(id, r.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Which loot table to roll into this modded chest, or null for none.
     * Only in Default mode: Equal mode already fills every chest.
     */
    public static String lootFor(String id, RandomSource random) {
        PbConfig cfg = PbConfig.get();
        if (!cfg.moddedStructures || cfg.lootMode != PbConfig.Mode.DEFAULT || !isModded(id) || excluded(id)) {
            return null;
        }
        if (random.nextDouble() >= cfg.moddedChance) {
            return null;
        }
        return tierFor(id).lootTable();
    }
}
