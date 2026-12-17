package fns.datura.cmd;

import fns.datura.Datura;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

@Info(name = "kick", description = "Remove a player from the server.", usage = "/kick <player> [reason]")
@Permissive(perm = "datura.kick")
@Completion(index = 0, args = {"%player%"})
public final class KickCommand extends Commander
{
    public KickCommand(final @NotNull Datura plugin)
    {
        super(plugin);
    }

    @Subcommand(permission = "datura.kick", args = {Player.class})
    public void kick(final CommandSender sender, final Player target)
    {
        kick(sender, target, "Kicked by an operator.");
    }

    @Subcommand(permission = "datura.kick", args = {Player.class, String.class})
    public void kick(final CommandSender sender, final Player target, final String reason)
    {
        target.kick(Component.text(reason));
        sender.sendPlainMessage("Kicked " + target.getName() + ".");
    }
}
