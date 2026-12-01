package com.alexgodly.pbloot;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/** Settings, saved to config/point_blank_loot.json. */
public final class PbConfig {
    public enum Mode { DEFAULT, EQUAL }

    public Mode lootMode = Mode.DEFAULT;
    public double gunPackChance = 0.2;
    /** Point Blank's own guns come with ammo they use. */
    public boolean pbGunAmmo = true;
    /** Point Blank's own guns come with attachments that fit them. */
    public boolean pbGunAttachments = true;
    /** Gun pack guns come with their own ammo. */
    public boolean gunPackAmmo = true;
    /** Gun pack guns come with attachments that fit them. */
    public boolean gunPackAttachments = true;
    /** Most matching attachments with one gun (1 to this). */
    public int attachmentsPerGun = 1;
    public double equalChance = 0.35;
    public int equalMaxItems = 2;
    public List<String> excludedPacks = new ArrayList<>();
    /** Loot in chests from other mods' structures. On by default for every structure. */
    public boolean moddedStructures = true;
    /** Chance that a modded structure chest gets Point Blank loot. */
    public double moddedChance = 0.4;
    /** Mods ("modid") or single loot tables ("modid:chests/name") that never get loot. */
    public List<String> excludedStructures = new ArrayList<>();
    /** Tier changes, written as "modid:chests/name=DANGEROUS" (or "modid=TEMPLE" for a whole mod). */
    public List<String> tierOverrides = new ArrayList<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static PbConfig current = new PbConfig();
    private static Path file;
    /** Set by the loader code: runs after every save (updates the score the data pack reads). */
    public static Runnable onSave = () -> { };

    public static PbConfig get() {
        return current;
    }

    public static void load(Path configDir) {
        file = configDir.resolve("point_blank_loot.json");
        try {
            if (Files.exists(file)) {
                try (Reader r = Files.newBufferedReader(file)) {
                    PbConfig c = GSON.fromJson(r, PbConfig.class);
                    if (c != null) {
                        current = c;
                    }
                }
            }
        } catch (Exception e) {
            PbLoot.LOG.warn("Point Blank: Loot could not read its config, using defaults", e);
        }
        current.clean();
        save();
    }

    /** Puts every setting back to its default. */
    public static void reset() {
        current = new PbConfig();
        save();
    }

    public static void save() {
        if (file == null) {
            return;
        }
        current.clean();
        try {
            Files.createDirectories(file.getParent());
            try (Writer w = Files.newBufferedWriter(file)) {
                GSON.toJson(current, w);
            }
            onSave.run();
        } catch (Exception e) {
            PbLoot.LOG.warn("Point Blank: Loot could not save its config", e);
        }
    }

    private void clean() {
        if (lootMode == null) lootMode = Mode.DEFAULT;
        if (excludedPacks == null) excludedPacks = new ArrayList<>();
        if (excludedStructures == null) excludedStructures = new ArrayList<>();
        if (tierOverrides == null) tierOverrides = new ArrayList<>();
        moddedChance = Math.max(0, Math.min(1, moddedChance));
        gunPackChance = Math.max(0, Math.min(1, gunPackChance));
        equalChance = Math.max(0, Math.min(1, equalChance));
        equalMaxItems = Math.max(1, Math.min(10, equalMaxItems));
    }
}
