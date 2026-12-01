package com.alexgodly.pbloot;

import java.util.function.Consumer;
import java.util.function.Predicate;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** /pbloot: change every setting in game. Changes are saved to the config file. */
public final class PbCommands {
    private PbCommands() {
    }

    /**
     * @param op         who may use the command (operators)
     * @param modeChange called after the loot mode changes, to update the score the data pack reads
     */
    public static void register(CommandDispatcher<CommandSourceStack> d, Predicate<CommandSourceStack> op,
                                Consumer<CommandSourceStack> modeChange) {
        d.register(Commands.literal("pbloot").requires(op)
                .executes(PbCommands::status)
                .then(Commands.literal("status").executes(PbCommands::status))
                .then(Commands.literal("mode")
                        .then(Commands.literal("default").executes(c -> mode(c, PbConfig.Mode.DEFAULT, modeChange)))
                        .then(Commands.literal("equal").executes(c -> mode(c, PbConfig.Mode.EQUAL, modeChange))))
                .then(Commands.literal("gunPackChance").then(Commands.argument("chance", DoubleArgumentType.doubleArg(0, 1))
                        .executes(c -> set(c, () -> PbConfig.get().gunPackChance = DoubleArgumentType.getDouble(c, "chance")))))
                .then(Commands.literal("equalChance").then(Commands.argument("chance", DoubleArgumentType.doubleArg(0, 1))
                        .executes(c -> set(c, () -> PbConfig.get().equalChance = DoubleArgumentType.getDouble(c, "chance")))))
                .then(Commands.literal("equalMaxItems").then(Commands.argument("items", IntegerArgumentType.integer(1, 10))
                        .executes(c -> set(c, () -> PbConfig.get().equalMaxItems = IntegerArgumentType.getInteger(c, "items")))))
                .then(Commands.literal("gunPackAmmo")
                        .then(Commands.literal("on").executes(c -> set(c, () -> PbConfig.get().gunPackAmmo = true)))
                        .then(Commands.literal("off").executes(c -> set(c, () -> PbConfig.get().gunPackAmmo = false))))
                .then(Commands.literal("pbGunAmmo")
                        .then(Commands.literal("on").executes(c -> set(c, () -> PbConfig.get().pbGunAmmo = true)))
                        .then(Commands.literal("off").executes(c -> set(c, () -> PbConfig.get().pbGunAmmo = false))))
                .then(Commands.literal("pbGunAttachments")
                        .then(Commands.literal("on").executes(c -> set(c, () -> PbConfig.get().pbGunAttachments = true)))
                        .then(Commands.literal("off").executes(c -> set(c, () -> PbConfig.get().pbGunAttachments = false))))
                .then(Commands.literal("gunPackAttachments")
                        .then(Commands.literal("on").executes(c -> set(c, () -> PbConfig.get().gunPackAttachments = true)))
                        .then(Commands.literal("off").executes(c -> set(c, () -> PbConfig.get().gunPackAttachments = false))))
                .then(Commands.literal("attachmentsPerGun").then(Commands.argument("count", IntegerArgumentType.integer(1, 5))
                        .executes(c -> set(c, () -> PbConfig.get().attachmentsPerGun = IntegerArgumentType.getInteger(c, "count")))))
                .then(Commands.literal("exclude")
                        .then(Commands.literal("add").then(Commands.argument("pack", StringArgumentType.word())
                                .executes(c -> set(c, () -> {
                                    String p = StringArgumentType.getString(c, "pack");
                                    PbConfig.get().excludedPacks.remove(p);
                                    PbConfig.get().excludedPacks.add(p);
                                }))))
                        .then(Commands.literal("remove").then(Commands.argument("pack", StringArgumentType.word())
                                .executes(c -> set(c, () -> PbConfig.get().excludedPacks.remove(StringArgumentType.getString(c, "pack")))))))
                .then(Commands.literal("modded")
                        .executes(PbCommands::status)
                        .then(Commands.literal("on").executes(c -> set(c, () -> PbConfig.get().moddedStructures = true)))
                        .then(Commands.literal("off").executes(c -> set(c, () -> PbConfig.get().moddedStructures = false)))
                        .then(Commands.literal("chance").then(Commands.argument("chance", DoubleArgumentType.doubleArg(0, 1))
                                .executes(c -> set(c, () -> PbConfig.get().moddedChance = DoubleArgumentType.getDouble(c, "chance")))))
                        .then(Commands.literal("exclude")
                                .then(Commands.literal("add").then(Commands.argument("structure", StringArgumentType.greedyString())
                                        .executes(c -> set(c, () -> {
                                            String id = StringArgumentType.getString(c, "structure").trim();
                                            PbConfig.get().excludedStructures.remove(id);
                                            PbConfig.get().excludedStructures.add(id);
                                        }))))
                                .then(Commands.literal("remove").then(Commands.argument("structure", StringArgumentType.greedyString())
                                        .executes(c -> set(c, () -> PbConfig.get().excludedStructures.remove(
                                                StringArgumentType.getString(c, "structure").trim()))))))
                        .then(Commands.literal("tier")
                                .then(Commands.literal("clear").then(Commands.argument("structure", StringArgumentType.greedyString())
                                        .executes(c -> set(c, () -> {
                                            String id = StringArgumentType.getString(c, "structure").trim();
                                            PbConfig.get().tierOverrides.removeIf(o -> o.startsWith(id + "="));
                                        }))))
                                .then(tier("common", ModdedChests.Tier.COMMON))
                                .then(tier("military", ModdedChests.Tier.MILITARY))
                                .then(tier("temple", ModdedChests.Tier.TEMPLE))
                                .then(tier("dangerous", ModdedChests.Tier.DANGEROUS))
                                .then(tier("end", ModdedChests.Tier.END)))
                        .then(Commands.literal("check").then(Commands.argument("structure", StringArgumentType.greedyString())
                                .executes(PbCommands::check))))
                .then(Commands.literal("reset").executes(c -> {
                    PbConfig.reset();
                    modeChange.accept(c.getSource());
                    return status(c);
                })));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> tier(String name, ModdedChests.Tier t) {
        return Commands.literal(name).then(Commands.argument("structure", StringArgumentType.greedyString())
                .executes(c -> set(c, () -> {
                    String id = StringArgumentType.getString(c, "structure").trim();
                    PbConfig.get().tierOverrides.removeIf(o -> o.startsWith(id + "="));
                    PbConfig.get().tierOverrides.add(id + "=" + t.name());
                })));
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
                    + (PbConfig.get().moddedStructures ? "" : " (modded structures are off)");
        }
        say(c.getSource(), Component.literal(text));
        return 1;
    }

    private static int mode(CommandContext<CommandSourceStack> c, PbConfig.Mode mode, Consumer<CommandSourceStack> modeChange) {
        PbConfig.get().lootMode = mode;
        PbConfig.save();
        modeChange.accept(c.getSource());
        return status(c);
    }

    private static int set(CommandContext<CommandSourceStack> c, Runnable change) {
        change.run();
        PbConfig.save();
        return status(c);
    }

    private static void say(CommandSourceStack s, Component text) {
        s.sendSuccess(() -> text, false);
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        CommandSourceStack s = c.getSource();
        PbConfig cfg = PbConfig.get();
        say(s, Component.literal("Point Blank: Loot settings").withStyle(ChatFormatting.GOLD));
        say(s, Component.literal(" Loot mode: " + cfg.lootMode));
        say(s, Component.literal(" Gun pack chance: " + cfg.gunPackChance));
        say(s, Component.literal(" Point Blank guns come with matching ammo: " + (cfg.pbGunAmmo ? "on" : "off") + ", attachments: " + (cfg.pbGunAttachments ? "on" : "off")));
        say(s, Component.literal(" Gun pack guns come with matching ammo: " + (cfg.gunPackAmmo ? "on" : "off") + ", attachments: " + (cfg.gunPackAttachments ? "on" : "off")));
        say(s, Component.literal(" Attachments per gun: up to " + cfg.attachmentsPerGun));
        say(s, Component.literal(" Equal chance: " + cfg.equalChance + ", up to " + cfg.equalMaxItems + " items"));
        say(s, Component.literal(" Excluded gun packs: " + cfg.excludedPacks));
        say(s, Component.literal(" Modded structures: " + (cfg.moddedStructures ? "on" : "off") + ", chance " + cfg.moddedChance));
        if (!cfg.excludedStructures.isEmpty()) say(s, Component.literal(" Excluded structures: " + cfg.excludedStructures));
        if (!cfg.tierOverrides.isEmpty()) say(s, Component.literal(" Tier changes: " + cfg.tierOverrides));
        return 1;
    }
}
