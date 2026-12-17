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

@Info(name = "mute", description = "Mute a player.", usage = "/mute <player> [reason]")
@Permissive(perm = "datura.mute")
@Completion(index = 0, args = {"%player%"})
public final class MuteCommand extends Commander
{
    public MuteCommand(final @NotNull Datura plugin)
    {
        super(plugin);
    }

    @Subcommand(permission = "datura.mute", args = {OfflinePlayer.class})
    public void mute(final CommandSender sender, final OfflinePlayer target)
    {
        mute(sender, target, "No reason specified.");
    }

    @Subcommand(permission = "datura.mute", args = {OfflinePlayer.class, String.class})
    public void mute(final CommandSender sender, final OfflinePlayer target, final String reason)
    {
        final Datura plugin = (Datura) getPlugin();
        PunishmentCommandSupport.respond(plugin, sender,
            plugin.getPunishmentManager().mute(target, sender, reason, null),
            ignored -> "Muted " + PunishmentCommandSupport.nameOf(target) + ".");
    }
}
