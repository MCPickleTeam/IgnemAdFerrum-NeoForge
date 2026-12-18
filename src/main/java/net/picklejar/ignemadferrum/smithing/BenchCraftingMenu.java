package net.picklejar.ignemadferrum.smithing;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;

public class BenchCraftingMenu extends CraftingMenu {
    private final ContainerLevelAccess where;

    public BenchCraftingMenu(int id, Inventory inventory, ContainerLevelAccess where) {
        super(id, inventory, where);
        this.where = where;
    }

    @Override
    public boolean stillValid(Player player) {
        return where.evaluate((level, pos) -> level.getBlockState(pos).getBlock() instanceof AssemblyBenchBlock
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0, true);
    }
}
