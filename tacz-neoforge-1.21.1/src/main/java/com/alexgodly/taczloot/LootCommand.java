package com.alexgodly.taczloot;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** /taczloot: change every setting in game. Changes are saved to the config file. */
final class LootCommand {
    private LootCommand() {
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("taczloot")
                .requires(s -> s.hasPermission(2))
                .executes(LootCommand::status)
                .then(Commands.literal("status").executes(LootCommand::status))
                .then(Commands.literal("mode")
                        .then(Commands.literal("default").executes(c -> mode(c, LootConfig.Mode.DEFAULT)))
                        .then(Commands.literal("equal").executes(c -> mode(c, LootConfig.Mode.EQUAL))))
                .then(Commands.literal("gunPackChance")
                        .then(Commands.argument("chance", DoubleArgumentType.doubleArg(0, 1))
                                .executes(c -> {
                                    LootConfig.GUN_PACK_CHANCE.set(DoubleArgumentType.getDouble(c, "chance"));
                                    return saved(c);
                                })))
                .then(Commands.literal("equalChance")
                        .then(Commands.argument("chance", DoubleArgumentType.doubleArg(0, 1))
                                .executes(c -> {
                                    LootConfig.EQUAL_CHANCE.set(DoubleArgumentType.getDouble(c, "chance"));
                                    return saved(c);
                                })))
                .then(Commands.literal("equalMaxItems")
                        .then(Commands.argument("items", IntegerArgumentType.integer(1, 10))
                                .executes(c -> {
                                    LootConfig.EQUAL_MAX_ITEMS.set(IntegerArgumentType.getInteger(c, "items"));
                                    return saved(c);
                                })))
                .then(Commands.literal("gunPackAmmo")
                        .then(Commands.literal("on").executes(c -> {
                            LootConfig.GUN_PACK_AMMO.set(true);
                            return saved(c);
                        }))
                        .then(Commands.literal("off").executes(c -> {
                            LootConfig.GUN_PACK_AMMO.set(false);
                            return saved(c);
                        })))
                .then(Commands.literal("taczGunAmmo")
                        .then(Commands.literal("on").executes(c -> {
                            LootConfig.TACZ_AMMO.set(true);
                            return saved(c);
                        }))
                        .then(Commands.literal("off").executes(c -> {
                            LootConfig.TACZ_AMMO.set(false);
                            return saved(c);
                        })))
                .then(Commands.literal("taczGunAttachments")
                        .then(Commands.literal("on").executes(c -> {
                            LootConfig.TACZ_ATTACHMENTS.set(true);
                            return saved(c);
                        }))
                        .then(Commands.literal("off").executes(c -> {
                            LootConfig.TACZ_ATTACHMENTS.set(false);
                            return saved(c);
                        })))
                .then(Commands.literal("gunPackAttachments")
                        .then(Commands.literal("on").executes(c -> {
                            LootConfig.GUN_PACK_ATTACHMENTS.set(true);
                            return saved(c);
                        }))
                        .then(Commands.literal("off").executes(c -> {
                            LootConfig.GUN_PACK_ATTACHMENTS.set(false);
                            return saved(c);
                        })))
                .then(Commands.literal("attachmentsPerGun")
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 5))
                                .executes(c -> {
                                    LootConfig.ATTACHMENTS_PER_GUN.set(IntegerArgumentType.getInteger(c, "count"));
                                    return saved(c);
                                })))
                .then(Commands.literal("exclude")
                        .then(Commands.literal("add").then(Commands.argument("pack", StringArgumentType.word())
                                .executes(c -> exclude(c, StringArgumentType.getString(c, "pack"), true))))
                        .then(Commands.literal("remove").then(Commands.argument("pack", StringArgumentType.word())
                                .executes(c -> exclude(c, StringArgumentType.getString(c, "pack"), false)))))
                .then(Commands.literal("modded")
                        .executes(LootCommand::status)
                        .then(Commands.literal("on").executes(c -> {
                            LootConfig.MODDED.set(true);
                            return saved(c);
                        }))
                        .then(Commands.literal("off").executes(c -> {
                            LootConfig.MODDED.set(false);
                            return saved(c);
                        }))
                        .then(Commands.literal("chance").then(Commands.argument("chance", DoubleArgumentType.doubleArg(0, 1))
                                .executes(c -> {
                                    LootConfig.MODDED_CHANCE.set(DoubleArgumentType.getDouble(c, "chance"));
                                    return saved(c);
                                })))
                        .then(Commands.literal("exclude")
                                .then(Commands.literal("add").then(Commands.argument("structure", StringArgumentType.greedyString())
                                        .executes(c -> editList(c, LootConfig.EXCLUDED_STRUCTURES,
                                                StringArgumentType.getString(c, "structure").trim(), null, true))))
                                .then(Commands.literal("remove").then(Commands.argument("structure", StringArgumentType.greedyString())
                                        .executes(c -> editList(c, LootConfig.EXCLUDED_STRUCTURES,
                                                StringArgumentType.getString(c, "structure").trim(), null, false)))))
                        .then(Commands.literal("tier")
                                .then(Commands.literal("clear").then(Commands.argument("structure", StringArgumentType.greedyString())
                                        .executes(c -> editList(c, LootConfig.TIER_OVERRIDES,
                                                StringArgumentType.getString(c, "structure").trim(), "=", false))))
                                .then(tier("common", ModdedChests.Tier.COMMON))
                                .then(tier("military", ModdedChests.Tier.MILITARY))
                                .then(tier("temple", ModdedChests.Tier.TEMPLE))
                                .then(tier("dangerous", ModdedChests.Tier.DANGEROUS))
                                .then(tier("end", ModdedChests.Tier.END)))
                        .then(Commands.literal("check").then(Commands.argument("structure", StringArgumentType.greedyString())
                                .executes(LootCommand::check)))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> tier(String name, ModdedChests.Tier t) {
        return Commands.literal(name).then(Commands.argument("structure", StringArgumentType.greedyString())
                .executes(c -> {
                    String id = StringArgumentType.getString(c, "structure").trim();
                    List<String> list = new ArrayList<>(LootConfig.TIER_OVERRIDES.get());
                    list.removeIf(o -> o.startsWith(id + "="));
                    list.add(id + "=" + t.name());
                    LootConfig.TIER_OVERRIDES.set(list);
                    return saved(c);
                }));
    }

    /** Adds or removes an entry; with prefix "=", removes every "id=..." entry. */
    private static int editList(CommandContext<CommandSourceStack> c, Object value, String id, String prefix, boolean add) {
        @SuppressWarnings("unchecked")
        var cv = (net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<List<? extends String>>) value;
        List<String> list = new ArrayList<>(cv.get());
        if (prefix != null) {
            list.removeIf(o -> o.startsWith(id + prefix));
        } else {
            list.remove(id);
            if (add) {
                list.add(id);
            }
        }
        cv.set(list);
        return saved(c);
    }

    private static int check(CommandContext<CommandSourceStack> c) {
        String id = StringArgumentType.getString(c, "structure").trim();
        String text;
        if (!ModdedChests.isModded(id)) {
            text = id + ": vanilla chest, uses the normal tiered loot";
        } else if (ModdedChests.excluded(id)) {
            text = id + ": excluded, gets no loot";
        } else {
            text = id + ": tier " + ModdedChests.tierFor(id).name().toLowerCase(java.util.Locale.ROOT)
                    + (LootConfig.MODDED.get() ? "" : " (modded structures are off)");
        }
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int mode(CommandContext<CommandSourceStack> c, LootConfig.Mode mode) {
        LootConfig.MODE.set(mode);
        TaczLoot.syncMode(c.getSource().getServer());
        return saved(c);
    }

    private static int exclude(CommandContext<CommandSourceStack> c, String pack, boolean add) {
        List<String> list = new ArrayList<>(LootConfig.EXCLUDED_PACKS.get());
        list.remove(pack);
        if (add) {
            list.add(pack);
        }
        LootConfig.EXCLUDED_PACKS.set(list);
        return saved(c);
    }

    private static int saved(CommandContext<CommandSourceStack> c) {
        LootConfig.MODE.save();
        return status(c);
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        CommandSourceStack s = c.getSource();
        s.sendSuccess(() -> Component.literal("TACZ: Loot settings").withStyle(ChatFormatting.GOLD), false);
        s.sendSuccess(() -> Component.literal(" Loot mode: " + LootConfig.MODE.get()), false);
        s.sendSuccess(() -> Component.literal(" Gun pack chance: " + LootConfig.GUN_PACK_CHANCE.get()), false);
        s.sendSuccess(() -> Component.literal(" TACZ guns come with matching ammo: " + (LootConfig.TACZ_AMMO.get() ? "on" : "off")
                + ", attachments: " + (LootConfig.TACZ_ATTACHMENTS.get() ? "on" : "off")), false);
        s.sendSuccess(() -> Component.literal(" Gun pack guns come with matching ammo: " + (LootConfig.GUN_PACK_AMMO.get() ? "on" : "off")
                + ", attachments: " + (LootConfig.GUN_PACK_ATTACHMENTS.get() ? "on" : "off")), false);
        s.sendSuccess(() -> Component.literal(" Attachments per gun: up to " + LootConfig.ATTACHMENTS_PER_GUN.get()), false);
        s.sendSuccess(() -> Component.literal(" Equal chance: " + LootConfig.EQUAL_CHANCE.get()
                + ", up to " + LootConfig.EQUAL_MAX_ITEMS.get() + " items"), false);
        s.sendSuccess(() -> Component.literal(" Excluded gun packs: " + LootConfig.EXCLUDED_PACKS.get()), false);
        s.sendSuccess(() -> Component.literal(" Modded structures: " + (LootConfig.MODDED.get() ? "on" : "off")
                + ", chance " + LootConfig.MODDED_CHANCE.get()), false);
        if (!LootConfig.EXCLUDED_STRUCTURES.get().isEmpty())
            s.sendSuccess(() -> Component.literal(" Excluded structures: " + LootConfig.EXCLUDED_STRUCTURES.get()), false);
        if (!LootConfig.TIER_OVERRIDES.get().isEmpty())
            s.sendSuccess(() -> Component.literal(" Tier changes: " + LootConfig.TIER_OVERRIDES.get()), false);
        return 1;
    }
}
