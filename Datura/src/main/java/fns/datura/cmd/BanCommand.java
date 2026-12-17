package fns.datura.cmd;

import fns.datura.Datura;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

@Info(name = "ban", description = "Permanently ban a player.", usage = "/ban <player> [reason]")
@Permissive(perm = "datura.ban")
@Completion(index = 0, args = {"%player%"})
public final class BanCommand extends Commander
{
    public BanCommand(final @NotNull Datura plugin)
    {
        super(plugin);
    }

    @Subcommand(permission = "datura.ban", args = {OfflinePlayer.class})
    public void ban(final CommandSender sender, final OfflinePlayer target)
    {
        ban(sender, target, "No reason specified.");
    }

    @Subcommand(permission = "datura.ban", args = {OfflinePlayer.class, String.class})
    public void ban(final CommandSender sender, final OfflinePlayer target, final String reason)
    {
        final Datura plugin = (Datura) getPlugin();
        PunishmentCommandSupport.respond(plugin, sender,
            plugin.getPunishmentManager().ban(target, sender, reason, null),
            ignored -> "Banned " + PunishmentCommandSupport.nameOf(target) + ".");
    }
}
