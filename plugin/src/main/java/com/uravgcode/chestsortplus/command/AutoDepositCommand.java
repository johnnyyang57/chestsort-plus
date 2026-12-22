package com.uravgcode.chestsortplus.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.uravgcode.chestsortplus.ChestSortPlus;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class AutoDepositCommand {
    private static final int DEFAULT_RADIUS = 8;
    private static final int MAX_RADIUS = 16;

    public LiteralCommandNode<CommandSourceStack> build(String literal) {
        return Commands.literal(literal)
            .requires(source -> source.getSender().hasPermission("chestsort.use"))
            .executes(this::execute)
            .build();
    }

    private int execute(CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getExecutor() instanceof Player player)) {
            context.getSource().getSender().sendMessage(
                ChestSortPlus.instance().language().component("autodeposit.player-only"));
            return 0;
        }

        final var plugin = ChestSortPlus.instance();
        final int configuredRadius = plugin.getConfig().getInt("autodeposit.radius", DEFAULT_RADIUS);
        final int radius = Math.max(1, Math.min(MAX_RADIUS, configuredRadius));
        final int moved = depositNearby(player, radius);

        if (moved > 0) {
            player.sendMessage(plugin.language().component(
                "autodeposit.success", "amount", Integer.toString(moved)));
        } else {
            player.sendMessage(plugin.language().component("autodeposit.empty"));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int depositNearby(Player player, int radius) {
        final var world = player.getWorld();
        final var origin = player.getLocation();
        final int baseX = origin.getBlockX();
        final int baseY = origin.getBlockY();
        final int baseZ = origin.getBlockZ();
        final double radiusSquared = (double) radius * radius;
        int totalMoved = 0;

        for (int x = baseX - radius; x <= baseX + radius; x++) {
            for (int y = baseY - radius; y <= baseY + radius; y++) {
                for (int z = baseZ - radius; z <= baseZ + radius; z++) {
                    final double dx = x + 0.5 - origin.getX();
                    final double dy = y + 0.5 - origin.getY();
                    final double dz = z + 0.5 - origin.getZ();
                    if (dx * dx + dy * dy + dz * dz > radiusSquared) continue;

                    if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                    final Block block = world.getBlockAt(x, y, z);
                    if (!(block.getState() instanceof Chest chest)) continue;

                    // Respect vanilla chest locks and chests that cannot currently be opened.
                    if (chest.isLocked() || chest.isBlocked()) continue;

                    // Reuse the normal block-interaction event so protection plugins
                    // that guard chest access through PlayerInteractEvent can deny it.
                    final var accessCheck = new PlayerInteractEvent(
                        player,
                        Action.RIGHT_CLICK_BLOCK,
                        player.getInventory().getItemInMainHand(),
                        block,
                        BlockFace.UP,
                        EquipmentSlot.HAND
                    );
                    Bukkit.getPluginManager().callEvent(accessCheck);
                    if (accessCheck.isCancelled()) continue;

                    final Inventory chestInventory = chest.getBlockInventory();
                    totalMoved += depositMatchingItems(player, chestInventory);
                }
            }
        }
        return totalMoved;
    }

    private int depositMatchingItems(Player player, Inventory chestInventory) {
        int moved = 0;
        final var playerInventory = player.getInventory();

        // Storage slots 0-35 include the hotbar and main inventory, but not armor/offhand.
        for (int slot = 0; slot < 36; slot++) {
            final ItemStack source = playerInventory.getItem(slot);
            if (source == null || source.isEmpty()) continue;

            // Only deposit stacks that already have an exact metadata/data-component
            // match in this chest. isSimilar ignores amount but compares item data.
            if (!chestInventory.containsAtLeast(source, 1)) continue;

            final int originalAmount = source.getAmount();
            final var leftovers = chestInventory.addItem(source.clone());
            final ItemStack leftover = leftovers.get(0);

            if (leftover == null || leftover.isEmpty()) {
                playerInventory.setItem(slot, null);
                moved += originalAmount;
            } else {
                playerInventory.setItem(slot, leftover);
                moved += originalAmount - leftover.getAmount();
            }
        }
        return moved;
    }
}
