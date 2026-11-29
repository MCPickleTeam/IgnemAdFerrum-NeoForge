package net.picklejar.ignemadferrum.commands;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapData;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapRuntime;

import java.util.Locale;

public final class MapCommands {
    @SubscribeEvent
    public void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("iaf")
                .then(Commands.literal("map")
                        .then(Commands.literal("info")
                                .executes(context -> showInfo(context.getSource())))));
    }

    private int showInfo(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BlockPos position = player.blockPosition();
        String dimension = player.level().dimension().identifier().toString();
        String biome = player.level().getBiome(position).unwrapKey()
                .map(key -> key.identifier().toString()).orElse("unknown");
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        TerrumbraMapData.MapLocation mapLocation = runtime.map().locationAt(
                position.getX(), position.getZ(), runtime.seed());

        source.sendSuccess(() -> Component.literal("[IAF Map] Вимір: " + dimension
                + "; координати: " + position.getX() + ", " + position.getY() + ", " + position.getZ()
                + "; біом: " + biome), false);

        if (!mapLocation.inBounds()) {
            source.sendSuccess(() -> Component.literal("[IAF Map] Поза картою Terrumbra"), false);
            return 1;
        }

        String color = String.format(Locale.ROOT, "#%06X", mapLocation.color());
        String packStatus = mapLocation.hasBiomePack() ? "" : " (біомпак ще не налаштований)";
        source.sendSuccess(() -> Component.literal("[IAF Map] Піксель: " + mapLocation.pixelX() + ", "
                + mapLocation.pixelZ() + "; " + color + " — " + mapLocation.name() + packStatus), false);
        return 1;
    }
}