package net.picklejar.ignemadferrum.commands;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * permission nodes for our commands (neo PermissionAPI), so LuckPerms and co can hand them to roles. by default
 * the same as before: ops only. the console and command blocks go by op level as usual
 */
public final class IafPermissions {
    public static final PermissionNode<Boolean> CONFIG_RELOAD = node("command.config.reload");
    public static final PermissionNode<Boolean> INTERACTION_RELOAD = node("command.interaction.reload");
    public static final PermissionNode<Boolean> SKILL = node("command.skill");
    public static final PermissionNode<Boolean> GUIDE = node("command.guide");

    private IafPermissions() {
    }

    private static PermissionNode<Boolean> node(String name) {
        return new PermissionNode<>(IgnemAdFerrum.MODID, name, PermissionTypes.BOOLEAN,
                (player, uuid, context) -> player != null && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PermissionGatherEvent.Nodes event) -> event.addNodes(CONFIG_RELOAD, INTERACTION_RELOAD, SKILL, GUIDE));
    }

    /** for a command's requires(): a player by the node, anyone else (console, command block) by op level */
    public static boolean has(CommandSourceStack source, PermissionNode<Boolean> node) {
        var player = source.getPlayer();
        return player != null ? PermissionAPI.getPermission(player, node)
                : source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }
}
