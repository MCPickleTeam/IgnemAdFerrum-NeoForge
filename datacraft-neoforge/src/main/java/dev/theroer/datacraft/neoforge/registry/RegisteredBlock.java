package dev.theroer.datacraft.neoforge.registry;

import java.util.function.Supplier;

import dev.theroer.datacraft.common.data.OverlayHostSpec;
import dev.theroer.datacraft.common.spec.BlockEntry;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

record RegisteredBlock(
        String id,
        BlockEntry entry,
        OverlayHostSpec host,
        Supplier<Block> block,
        Supplier<Item> blockItem) {}
