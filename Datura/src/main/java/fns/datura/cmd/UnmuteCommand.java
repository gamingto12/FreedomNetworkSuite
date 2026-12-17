package fns.datura.cmd;

import fns.datura.Datura;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

@Info(name = "unmute", description = "Remove a player's mute.", usage = "/unmute <player|uuid>")
@Permissive(perm = "datura.unmute")
@Completion(index = 0, args = {"<player|uuid>"})
public final class UnmuteCommand extends Commander
{
    public UnmuteCommand(final @NotNull Datura plugin)
    {
        super(plugin);
    }

    @Subcommand(permission = "datura.unmute", args = {String.class})
    public void unmute(final CommandSender sender, final String target)
    {
        final Datura plugin = (Datura) getPlugin();
        PunishmentCommandSupport.respond(plugin, sender, plugin.getPunishmentManager().unmute(target),
            removed -> removed ? "Unmuted " + target + "." : "That player is not muted.");
    }
}
