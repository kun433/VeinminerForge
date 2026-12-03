package de.miraculixx.veinminer.event;

import de.miraculixx.veinminer.Veinminer;
import de.miraculixx.veinminer.config.BlockGroup;
import de.miraculixx.veinminer.config.ConfigManager;
import de.miraculixx.veinminer.config.VeinminerSettings;
import de.miraculixx.veinminer.scheduler.ServerScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Port of the upstream 1.21.1-era fabric veinmining logic
 * (PlayerBlockBreakEvents.BEFORE -> breakAdjusted recursion) to Forge 1.21.
 */
@Mod.EventBusSubscriber(modid = Veinminer.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VeinminerEventHandler {

    private VeinminerEventHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ServerScheduler.tick();
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        Level world = (Level) event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = world.getBlockState(pos);

        if (!Veinminer.active) {
            return;
        }
        if (!(world instanceof ServerLevel serverLevel)) {
            return;
        }

        String blockId = blockId(state);

        ConfigManager cfg = ConfigManager.INSTANCE;
        VeinminerSettings settings = cfg.settings();
        Set<String> groupBlocks = groupedBlocks(cfg.groups(), blockId);
        if (!cfg.veinBlocks().contains(blockId) && groupBlocks.isEmpty()) {
            return;
        }

        // Check for permission restriction (mirrors upstream `veinminer.use` check)
        if (settings.permissionRestricted && !player.hasPermissions(2)) {
            return;
        }
        // Check for sneak config
        if (settings.mustSneak && !player.isCrouching()) {
            return;
        }
        // Check for cooldown
        if (ServerScheduler.isOnCooldown(player.getUUID())) {
            return;
        }
        // Check for correct tool
        ItemStack mainHandItem = player.getMainHandItem();
        if (settings.needCorrectTool && state.requiresCorrectToolForDrops()
                && !mainHandItem.isCorrectToolForDrops(state)) {
            return;
        }

        Set<String> targets = new HashSet<>(groupBlocks);
        targets.add(blockId);

        breakAdjusted(state, targets, mainHandItem,
                settings.delay, settings.maxChain,
                new HashSet<>(), world, pos, player, settings.searchRadius, pos, cfg);

        int cooldownTime = settings.cooldown;
        if (cooldownTime > 0) {
            ServerScheduler.setCooldown(player.getUUID(), cooldownTime);
        }
    }

    private static String blockId(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key == null ? state.getBlock().toString() : key.toString();
    }

    private static Set<String> groupedBlocks(List<BlockGroup> groups, String id) {
        Set<String> out = new HashSet<>();
        for (BlockGroup group : groups) {
            if (group.blocks() != null && group.blocks().contains(id)) {
                out.addAll(group.blocks());
            }
        }
        return out;
    }

    /**
     * Recursively break blocks around the source block until the vein stops.
     * Mirrors upstream breakAdjusted semantics.
     */
    private static void breakAdjusted(BlockState source, Set<String> target, ItemStack item,
                                      int delay, int max, Set<BlockPos> processedBlocks,
                                      Level world, BlockPos position, Player player,
                                      int searchRadius, BlockPos initialSource,
                                      ConfigManager cfg) {
        String id = blockId(source);
        if (!target.contains(id) || processedBlocks.contains(position)) {
            return;
        }
        int size = processedBlocks.size();
        if (size >= max) {
            return;
        }
        if (item.isEmpty()) {
            return;
        }
        if (size != 0) {
            // Skip blocks the held tool cannot harvest (mirrors upstream canCombine);
            // destroying them without the right tool would silently drop nothing.
            if (!source.requiresCorrectToolForDrops() || item.isCorrectToolForDrops(source)) {
                destroyBlock(source, world, position, player, initialSource, cfg);
            }
            if (!player.getAbilities().instabuild && damageItem(item, player)) {
                // Tool cannot take more damage; stop the vein.
                return;
            }
        }
        processedBlocks.add(position);
        for (int x = -searchRadius; x <= searchRadius; x++) {
            for (int y = -searchRadius; y <= searchRadius; y++) {
                for (int z = -searchRadius; z <= searchRadius; z++) {
                    if (x == 0 && y == 0 && z == 0) {
                        continue;
                    }
                    BlockPos newPos = new BlockPos(position.getX() + x, position.getY() + y, position.getZ() + z);
                    BlockState block = world.getBlockState(newPos);
                    if (delay == 0) {
                        breakAdjusted(block, target, item, delay, max, processedBlocks, world, newPos, player, searchRadius, initialSource, cfg);
                    } else {
                        final BlockPos fPos = newPos;
                        final BlockState fState = block;
                        ServerScheduler.schedule(delay, () ->
                                breakAdjusted(fState, target, item, delay, max, processedBlocks, world, fPos, player, searchRadius, initialSource, cfg));
                    }
                }
            }
        }
    }

    /**
     * Port of upstream BlockState.destroyBlock: drops + XP, removeBlock, block.destroy, break event.
     */
    private static void destroyBlock(BlockState state, Level world, BlockPos position,
                                     Player player, BlockPos initialSource, ConfigManager cfg) {
        Block block = state.getBlock();
        if (block != Blocks.AIR && (!state.requiresCorrectToolForDrops() || player.getMainHandItem().isCorrectToolForDrops(state))) {
            improvedDropResources(state, world, position,
                    world.getBlockEntity(position),
                    player, player.getMainHandItem(), initialSource, cfg);
        }
        world.removeBlock(position, false);
        block.destroy(world, position, state);
        if (world instanceof ServerLevel serverLevel) {
            serverLevel.levelEvent(2001, position, Block.getId(state));
        }
    }

    /**
     * Port of upstream improvedDropResources with mergeItemDrops support.
     * On 1.21, spawnAfterBreak carries the dropExperience flag (upstream passes true).
     */
    private static void improvedDropResources(BlockState state, Level world, BlockPos pos,
                                              BlockEntity blockEntity, LivingEntity breaker,
                                              ItemStack tool, BlockPos initialSource, ConfigManager cfg) {
        if (!(world instanceof ServerLevel serverLevel)) {
            return;
        }
        if (cfg.settings().mergeItemDrops) {
            // Custom loop mirroring vanilla dropResources but at the initial source position.
            for (ItemStack drop : Block.getDrops(state, serverLevel, pos, blockEntity, breaker, tool)) {
                Block.popResource(serverLevel, initialSource, drop);
            }
            state.spawnAfterBreak(serverLevel, pos, tool, true);
        } else {
            Block.dropResources(state, serverLevel, pos, blockEntity, breaker, tool);
            state.spawnAfterBreak(serverLevel, pos, tool, true);
        }
    }

    private static boolean damageItem(ItemStack item, Player player) {
        if (item.isEmpty() || !item.isDamageableItem()) {
            return false;
        }
        // Stop the vein if the next hit would break the tool (mirrors upstream
        // `decreaseDurability && remainingDurability <= 1` guard).
        if (item.getDamageValue() + 1 >= item.getMaxDamage()) {
            return true;
        }
        item.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        return item.isEmpty();
    }
}
