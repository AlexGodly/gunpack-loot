package com.alexgodly.taczloot;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import net.minecraft.util.RandomSource;

/**
 * TACZ loot for chests from other mods' structures (Apotheosis, YUNG's, When Dungeons Arise, ...).
 * Every structure gets loot by default. The tier comes from the loot table's name and can be changed per structure.
 */
final class ModdedChests {
    private static final Set<String> COVERED = Set.of("minecraft", "tacz", "tacz_loot");

    enum Tier {
        COMMON("t1_common"), MILITARY("t2_military"), TEMPLE("t3_temples"), DANGEROUS("t4_dangerous"), END("t5_end_city");

        final String table;

        Tier(String table) {
            this.table = table;
        }

        String lootTable() {
            return "tacz_loot:tiers/" + table;
        }

        static Tier parse(String s) {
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

    private ModdedChests() {
    }

    static boolean isModded(String id) {
        int c = id.indexOf(':');
        return !COVERED.contains(c < 0 ? "minecraft" : id.substring(0, c));
    }

    static boolean looksLikeChest(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        return path.contains("chest") && !path.startsWith("blocks/") && !path.startsWith("entities/")
                && !path.startsWith("gameplay/") && !path.startsWith("archaeology/");
    }

    static Tier tierFor(String id) {
        for (String o : LootConfig.TIER_OVERRIDES.get()) {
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

    static boolean matches(String id, String rule) {
        if (rule.isEmpty()) {
            return false;
        }
        if (rule.indexOf(':') < 0) {
            return id.startsWith(rule + ":");
        }
        return id.equals(rule) || id.startsWith(rule.endsWith("/") ? rule : rule + "/");
    }

    static boolean excluded(String id) {
        List<? extends String> rules = LootConfig.EXCLUDED_STRUCTURES.get();
        for (String r : rules) {
            if (matches(id, r.trim())) {
                return true;
            }
        }
        return false;
    }

    /** Which tier table to roll into this modded chest, or null for none (Default mode only). */
    static String lootFor(String id, RandomSource random) {
        if (!LootConfig.MODDED.get() || LootConfig.MODE.get() != LootConfig.Mode.DEFAULT || !isModded(id) || excluded(id)) {
            return null;
        }
        if (random.nextDouble() >= LootConfig.MODDED_CHANCE.get()) {
            return null;
        }
        return tierFor(id).lootTable();
    }
}
