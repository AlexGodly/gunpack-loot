package com.alexgodly.taczloot;

import java.util.List;

import net.minecraftforge.common.ForgeConfigSpec;

public final class LootConfig {
    public enum Mode { DEFAULT, EQUAL }

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.EnumValue<Mode> MODE;
    public static final ForgeConfigSpec.DoubleValue GUN_PACK_CHANCE;
    public static final ForgeConfigSpec.DoubleValue EQUAL_CHANCE;
    public static final ForgeConfigSpec.IntValue EQUAL_MAX_ITEMS;
    public static final ForgeConfigSpec.BooleanValue GUN_PACK_AMMO;
    public static final ForgeConfigSpec.BooleanValue GUN_PACK_ATTACHMENTS;
    public static final ForgeConfigSpec.BooleanValue TACZ_AMMO;
    public static final ForgeConfigSpec.BooleanValue TACZ_ATTACHMENTS;
    public static final ForgeConfigSpec.IntValue ATTACHMENTS_PER_GUN;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_PACKS;
    public static final ForgeConfigSpec.BooleanValue MODDED;
    public static final ForgeConfigSpec.DoubleValue MODDED_CHANCE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_STRUCTURES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> TIER_OVERRIDES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MODE = b.comment("DEFAULT: tiered loot like before (better guns in harder structures), plus guns from installed gun packs.",
                        "EQUAL: every gun, ammo and attachment from TACZ and all gun packs has the same chance in every chest.")
                .defineEnum("lootMode", Mode.DEFAULT);
        GUN_PACK_CHANCE = b.comment("Default mode: chance that a structure chest also gets one gun from an installed gun pack.")
                .defineInRange("gunPackChance", 0.2, 0.0, 1.0);
        TACZ_AMMO = b.comment("Every TACZ gun found in a chest comes with ammo it uses.",
                        "Turn off to roll guns and ammo separately (the old way).")
                .define("taczGunAmmo", true);
        TACZ_ATTACHMENTS = b.comment("Every TACZ gun found in a chest comes with attachments that fit it.")
                .define("taczGunAttachments", true);
        GUN_PACK_AMMO = b.comment("Every gun pack gun found in a chest comes with its own ammo.")
                .define("gunPackAmmo", true);
        GUN_PACK_ATTACHMENTS = b.comment("Every gun pack gun found in a chest comes with attachments that fit it.")
                .define("gunPackAttachments", true);
        ATTACHMENTS_PER_GUN = b.comment("Most matching attachments that come with one gun (1 to this number).")
                .defineInRange("attachmentsPerGun", 1, 1, 5);
        EQUAL_CHANCE = b.comment("Equal mode: chance that a structure chest gets TACZ loot.")
                .defineInRange("equalChance", 0.35, 0.0, 1.0);
        EQUAL_MAX_ITEMS = b.comment("Equal mode: most items added to one chest.")
                .defineInRange("equalMaxItems", 2, 1, 10);
        EXCLUDED_PACKS = b.comment("Gun packs (namespaces) that never show up in chests, for example [\"some_pack\"].",
                        "Use \"tacz\" to leave out TACZ's own guns in Equal mode.")
                .defineListAllowEmpty("excludedPacks", List.of(), o -> o instanceof String);
        MODDED = b.comment("Chests from other mods' structures (Apotheosis, YUNG's, When Dungeons Arise and more) get TACZ loot too.",
                        "On by default for every structure. The loot tier comes from the structure's name.")
                .define("moddedStructures", true);
        MODDED_CHANCE = b.comment("Default mode: chance that a modded structure chest rolls its tier's loot.")
                .defineInRange("moddedChance", 1.0, 0.0, 1.0);
        EXCLUDED_STRUCTURES = b.comment("Mods (\"apotheosis\") or loot tables (\"apotheosis:chests/tower\") that never get TACZ loot.")
                .defineListAllowEmpty("excludedStructures", List.of(), o -> o instanceof String);
        TIER_OVERRIDES = b.comment("Change a structure's tier, for example \"apotheosis:chests/tower=DANGEROUS\" or \"somemod=TEMPLE\".",
                        "Tiers: COMMON, MILITARY, TEMPLE, DANGEROUS, END.")
                .defineListAllowEmpty("tierOverrides", List.of(), o -> o instanceof String);
        SPEC = b.build();
    }

    private LootConfig() {
    }
}
