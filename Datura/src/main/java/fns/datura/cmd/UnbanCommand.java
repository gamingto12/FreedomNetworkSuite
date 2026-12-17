package fns.datura.cmd;

import fns.datura.Datura;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

@Info(name = "unban", description = "Remove a player's ban.", usage = "/unban <player|uuid>")
@Permissive(perm = "datura.unban")
@Completion(index = 0, args = {"<player|uuid>"})
public final class UnbanCommand extends Commander
{
    public UnbanCommand(final @NotNull Datura plugin)
    {
        super(plugin);
    }

    @Subcommand(permission = "datura.unban", args = {String.class})
    public void unban(final CommandSender sender, final String target)
    {
        final Datura plugin = (Datura) getPlugin();
        PunishmentCommandSupport.respond(plugin, sender, plugin.getPunishmentManager().unban(target),
            removed -> removed ? "Unbanned " + target + "." : "That player is not banned.");
    }
}
