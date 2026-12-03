package de.miraculixx.veinminer.event;

import de.miraculixx.veinminer.Veinminer;
import de.miraculixx.veinminer.config.BlockGroup;
import de.miraculixx.veinminer.config.ConfigManager;
import de.miraculixx.veinminer.config.VeinminerSettings;
import de.miraculixx.veinminer.scheduler.ServerScheduler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorld;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Port of the upstream 1.21.1-era fabric veinmining logic
 * (PlayerBlockBreakEvents.BEFORE -> breakAdjusted recursion) to Forge 1.16.4/1.16.5.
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
        PlayerEntity player = event.getPlayer();
        World world = (World) event.getWorld();
        BlockPos pos = event.getPos();
        BlockState state = world.getBlockState(pos);

        if (!Veinminer.active) {
            return;
        }
        if (!(world instanceof ServerWorld)) {
            return;
        }

        String blockId = state.getBlock().getRegistryName() == null
                ? state.getBlock().toString()
                : state.getBlock().getRegistryName().toString();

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
                                      IWorld world, BlockPos position, PlayerEntity player,
                                      int searchRadius, BlockPos initialSource,
                                      ConfigManager cfg) {
        String id = source.getBlock().getRegistryName() == null
                ? source.getBlock().toString()
                : source.getBlock().getRegistryName().toString();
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
            if (!player.abilities.instabuild && damageItem(item, player)) {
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
    private static void destroyBlock(BlockState state, IWorld world, BlockPos position,
                                     PlayerEntity player, BlockPos initialSource, ConfigManager cfg) {
        Block block = state.getBlock();
        if (block != Blocks.AIR && (!state.requiresCorrectToolForDrops() || player.getMainHandItem().isCorrectToolForDrops(state))) {
            improvedDropResources(state, world, position,
                    world.getBlockEntity(position),
                    player, player.getMainHandItem(), initialSource, cfg);
        }
        world.removeBlock(position, false);
        block.destroy(world, position, state);
        if (world instanceof ServerWorld) {
            ((ServerWorld) world).levelEvent(2001, position, Block.getId(state));
        }
    }

    /**
     * Port of upstream improvedDropResources with mergeItemDrops support.
     */
    private static void improvedDropResources(BlockState state, IWorld world, BlockPos pos,
                                              TileEntity blockEntity, LivingEntity breaker,
                                              ItemStack tool, BlockPos initialSource, ConfigManager cfg) {
        if (!(world instanceof ServerWorld)) {
            return;
        }
        ServerWorld serverLevel = (ServerWorld) world;
        if (cfg.settings().mergeItemDrops) {
            // Custom loop mirroring vanilla dropResources but at the initial source position.
            for (ItemStack drop : Block.getDrops(state, serverLevel, pos, blockEntity, breaker, tool)) {
                Block.popResource(serverLevel, initialSource, drop);
            }
            state.spawnAfterBreak(serverLevel, pos, tool);
        } else {
            Block.dropResources(state, serverLevel, pos, blockEntity, breaker, tool);
            // Vanilla drops XP via spawnAfterBreak on ServerPlayerEntity#destroyBlock;
            // without this call veinmined ores would never drop experience.
            state.spawnAfterBreak(serverLevel, pos, tool);
        }
    }

    private static boolean damageItem(ItemStack item, PlayerEntity player) {
        if (item.isEmpty() || !item.isDamageableItem()) {
            return false;
        }
        // Stop the vein if the next hit would break the tool (mirrors upstream
        // `decreaseDurability && remainingDurability <= 1` guard).
        if (item.getDamageValue() + 1 >= item.getMaxDamage()) {
            return true;
        }
        item.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(net.minecraft.inventory.EquipmentSlotType.MAINHAND));
        return item.isEmpty();
    }
}
