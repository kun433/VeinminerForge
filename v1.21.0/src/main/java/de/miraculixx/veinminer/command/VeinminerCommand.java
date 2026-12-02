package de.miraculixx.veinminer.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import de.miraculixx.veinminer.Veinminer;
import de.miraculixx.veinminer.config.BlockGroup;
import de.miraculixx.veinminer.config.ConfigManager;
import de.miraculixx.veinminer.config.VeinminerSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.blocks.BlockInput;
import net.minecraft.commands.arguments.blocks.BlockStateArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Port of the upstream /veinminer command tree (info, reload, toggle, blocks, settings, groups).
 * Permissions map to vanilla permission levels (level 3 = op level 2, matching upstream).
 */
@Mod.EventBusSubscriber(modid = Veinminer.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VeinminerCommand {

    private VeinminerCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher(), event.getBuildContext());
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        dispatcher.register(
                Commands.literal("veinminer")
                        .executes(ctx -> {
                            ctx.getSource().sendSuccess(() -> info("Veinminer Version: " + Veinminer.VERSION + " (forge, 1.21.0)"), false);
                            return 1;
                        })
                        // blocks
                        .then(Commands.literal("blocks")
                                .requires(src -> src.hasPermission(3))
                                .then(Commands.literal("add")
                                        .then(Commands.argument("block", BlockStateArgument.block(buildContext))
                                                .executes(ctx -> {
                                                    ResourceLocation id = blockId(ctx, "block");
                                                    if (id == null) {
                                                        return 0;
                                                    }
                                                    String key = id.toString();
                                                    ConfigManager cfg = ConfigManager.INSTANCE;
                                                    if (cfg.veinBlocks().add(key)) {
                                                        cfg.save();
                                                        ctx.getSource().sendSuccess(() -> ok("Added " + key + " to veinminer blocks"), false);
                                                    } else {
                                                        ctx.getSource().sendFailure(bad(key + " is already a veinminer block"));
                                                    }
                                                    return 1;
                                                })))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("block", StringArgumentType.string())
                                                .suggests(suggestBlocks())
                                                .executes(ctx -> {
                                                    String key = StringArgumentType.getString(ctx, "block");
                                                    ConfigManager cfg = ConfigManager.INSTANCE;
                                                    if (cfg.veinBlocks().remove(key)) {
                                                        cfg.save();
                                                        ctx.getSource().sendSuccess(() -> ok("Removed " + key + " from veinminer blocks"), false);
                                                    } else {
                                                        ctx.getSource().sendFailure(bad(key + " is not a veinminer block"));
                                                    }
                                                    return 1;
                                                }))))
                        // toggle
                        .then(Commands.literal("toggle")
                                .requires(src -> src.hasPermission(3))
                                .executes(ctx -> {
                                    if (Veinminer.active) {
                                        ctx.getSource().sendSuccess(() -> ok("Veinminer functions disabled"), false);
                                    } else {
                                        ctx.getSource().sendSuccess(() -> bad("Veinminer functions enabled"), false);
                                    }
                                    Veinminer.active = !Veinminer.active;
                                    return 1;
                                }))
                        // reload
                        .then(Commands.literal("reload")
                                .requires(src -> src.hasPermission(3))
                                .executes(ctx -> {
                                    ConfigManager.INSTANCE.reload();
                                    ctx.getSource().sendSuccess(() -> ok("Veinminer config reloaded!"), false);
                                    return 1;
                                }))
                        // settings
                        .then(Commands.literal("settings")
                                .requires(src -> src.hasPermission(3))
                                .then(setting("mustSneak", BoolArgumentType.bool(), s -> s.mustSneak, (s, v) -> s.mustSneak = v))
                                .then(setting("cooldown", IntegerArgumentType.integer(0), s -> s.cooldown, (s, v) -> s.cooldown = v))
                                .then(setting("delay", IntegerArgumentType.integer(0), s -> s.delay, (s, v) -> s.delay = v))
                                .then(setting("maxChain", IntegerArgumentType.integer(1), s -> s.maxChain, (s, v) -> s.maxChain = v))
                                .then(setting("needCorrectTool", BoolArgumentType.bool(), s -> s.needCorrectTool, (s, v) -> s.needCorrectTool = v))
                                .then(setting("searchRadius", IntegerArgumentType.integer(1), s -> s.searchRadius, (s, v) -> s.searchRadius = v))
                                .then(setting("permissionRestricted", BoolArgumentType.bool(), s -> s.permissionRestricted, (s, v) -> s.permissionRestricted = v))
                                .then(setting("mergeItemDrops", BoolArgumentType.bool(), s -> s.mergeItemDrops, (s, v) -> s.mergeItemDrops = v)))
                        // groups
                        .then(Commands.literal("groups")
                                .requires(src -> src.hasPermission(3))
                                .executes(ctx -> {
                                    ctx.getSource().sendSuccess(() -> info(
                                            "Groups can chain together multiple block types.\n" +
                                                    "E.g. creating a group 'oak' with oak_log & oak_leaves will veinmine the whole tree when breaking on part of it."), false);
                                    return 1;
                                })
                                .then(Commands.literal("list")
                                        .executes(ctx -> {
                                            for (BlockGroup group : ConfigManager.INSTANCE.groups()) {
                                                ctx.getSource().sendSuccess(() -> info("Group '" + group.name() + "'"), false);
                                                ctx.getSource().sendSuccess(() -> info(" -> Blocks: [" + String.join(", ", group.blocks()) + "]"), false);
                                            }
                                            return 1;
                                        }))
                                .then(Commands.literal("create")
                                        .then(Commands.argument("name", StringArgumentType.string())
                                                .executes(ctx -> createGroup(ctx, new LinkedHashSet<>()))
                                                .then(Commands.argument("block1", BlockStateArgument.block(buildContext))
                                                        .executes(ctx -> {
                                                            Set<String> set = new LinkedHashSet<>();
                                                            ResourceLocation b1 = blockId(ctx, "block1");
                                                            if (b1 != null) {
                                                                set.add(b1.toString());
                                                            }
                                                            return createGroup(ctx, set);
                                                        })
                                                        .then(Commands.argument("block2", BlockStateArgument.block(buildContext))
                                                                .executes(ctx -> {
                                                                    Set<String> set = new LinkedHashSet<>();
                                                                    ResourceLocation b1 = blockId(ctx, "block1");
                                                                    ResourceLocation b2 = blockId(ctx, "block2");
                                                                    if (b1 != null) {
                                                                        set.add(b1.toString());
                                                                    }
                                                                    if (b2 != null) {
                                                                        set.add(b2.toString());
                                                                    }
                                                                    return createGroup(ctx, set);
                                                                })))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("group", StringArgumentType.string())
                                                .suggests(suggestGroups())
                                                .executes(ctx -> {
                                                    String name = StringArgumentType.getString(ctx, "group").toLowerCase();
                                                    ConfigManager cfg = ConfigManager.INSTANCE;
                                                    boolean removed = cfg.groups().removeIf(g -> g.name().toLowerCase().equals(name));
                                                    if (removed) {
                                                        cfg.save();
                                                        ctx.getSource().sendSuccess(() -> ok("Removed group '" + name + "'"), false);
                                                    } else {
                                                        ctx.getSource().sendFailure(bad("The group '" + name + "' does not exist"));
                                                    }
                                                    return 1;
                                                })))
                                .then(Commands.literal("edit")
                                        .then(Commands.argument("group", StringArgumentType.string())
                                                .suggests(suggestGroups())
                                                .then(Commands.literal("add")
                                                        .then(Commands.argument("block", BlockStateArgument.block(buildContext))
                                                                .executes(ctx -> {
                                                                    String name = StringArgumentType.getString(ctx, "group");
                                                                    BlockGroup group = getGroup(name);
                                                                    if (group == null) {
                                                                        ctx.getSource().sendFailure(bad("Group '" + name + "' does not exist!"));
                                                                        return 0;
                                                                    }
                                                                    ResourceLocation id = blockId(ctx, "block");
                                                                    if (id == null) {
                                                                        return 0;
                                                                    }
                                                                    String key = id.toString();
                                                                    if (group.blocks().contains(key)) {
                                                                        ctx.getSource().sendFailure(bad("Block '" + key + "' is already present in group '" + group.name() + "'"));
                                                                        return 0;
                                                                    }
                                                                    group.blocks().add(key);
                                                                    ConfigManager.INSTANCE.save();
                                                                    ctx.getSource().sendSuccess(() -> ok("Added '" + key + "' to the group '" + group.name() + "'"), false);
                                                                    return 1;
                                                                })))
                                                .then(Commands.literal("remove")
                                                        .then(Commands.argument("block", BlockStateArgument.block(buildContext))
                                                                .executes(ctx -> {
                                                                    String name = StringArgumentType.getString(ctx, "group");
                                                                    BlockGroup group = getGroup(name);
                                                                    if (group == null) {
                                                                        ctx.getSource().sendFailure(bad("Group '" + name + "' does not exist!"));
                                                                        return 0;
                                                                    }
                                                                    ResourceLocation id = blockId(ctx, "block");
                                                                    if (id == null) {
                                                                        return 0;
                                                                    }
                                                                    String key = id.toString();
                                                                    if (!group.blocks().remove(key)) {
                                                                        ctx.getSource().sendFailure(bad("Block '" + key + "' is not present in group '" + group.name() + "'"));
                                                                        return 0;
                                                                    }
                                                                    ConfigManager.INSTANCE.save();
                                                                    ctx.getSource().sendSuccess(() -> ok("Removed '" + key + "' from the group '" + group.name() + "'"), false);
                                                                    return 1;
                                                                })))))));
    }

    private static int createGroup(CommandContext<CommandSourceStack> ctx, Set<String> content) {
        String name = StringArgumentType.getString(ctx, "name");
        ConfigManager cfg = ConfigManager.INSTANCE;
        for (BlockGroup g : cfg.groups()) {
            if (g.name().equalsIgnoreCase(name)) {
                ctx.getSource().sendFailure(bad("Group '" + name + "' already exists"));
                return 0;
            }
        }
        cfg.groups().add(new BlockGroup(name, content));
        ctx.getSource().sendSuccess(() -> ok("Created group '" + name + "'\nAdd blocks with '/veinminer groups edit " + name + " add <block>'"), false);
        cfg.save();
        return 1;
    }

    private static BlockGroup getGroup(String name) {
        for (BlockGroup g : ConfigManager.INSTANCE.groups()) {
            if (g.name().equalsIgnoreCase(name)) {
                return g;
            }
        }
        return null;
    }

    private static ResourceLocation blockId(CommandContext<CommandSourceStack> ctx, String arg) {
        BlockInput input = BlockStateArgument.getBlock(ctx, arg);
        return BuiltInRegistries.BLOCK.getKey(input.getState().getBlock());
    }

    private static SuggestionProvider<CommandSourceStack> suggestBlocks() {
        return (ctx, builder) -> SharedSuggestionProvider.suggest(ConfigManager.INSTANCE.veinBlocks(), builder);
    }

    private static SuggestionProvider<CommandSourceStack> suggestGroups() {
        List<String> names = new ArrayList<>();
        for (BlockGroup g : ConfigManager.INSTANCE.groups()) {
            names.add(g.name());
        }
        List<String> finalNames = names;
        return (ctx, builder) -> SharedSuggestionProvider.suggest(finalNames, builder);
    }

    private interface Getter<T> {
        T get(VeinminerSettings s);
    }

    private interface Setter<T> {
        void set(VeinminerSettings s, T value);
    }

    private static <T> LiteralArgumentBuilder<CommandSourceStack> setting(
            String name, com.mojang.brigadier.arguments.ArgumentType<T> type,
            Getter<T> getter, Setter<T> setter) {
        return Commands.literal(name)
                .executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> info(name + " is currently set to " + getter.get(ConfigManager.INSTANCE.settings())), false);
                    return 1;
                })
                .then(Commands.argument("new", type)
                        .executes(ctx -> {
                            @SuppressWarnings("unchecked")
                            Class<T> cls = (Class<T>) (getter.get(ConfigManager.INSTANCE.settings()) instanceof Boolean ? Boolean.class : Integer.class);
                            T value = ctx.getArgument("new", cls);
                            setter.set(ConfigManager.INSTANCE.settings(), value);
                            ConfigManager.INSTANCE.save();
                            ctx.getSource().sendSuccess(() -> ok(name + " set to " + value), false);
                            return 1;
                        }));
    }

    private static Component info(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GRAY);
    }

    private static Component ok(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GREEN);
    }

    private static Component bad(String text) {
        return Component.literal(text).withStyle(ChatFormatting.RED);
    }
}
