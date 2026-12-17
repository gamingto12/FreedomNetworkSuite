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

@Info(name = "tempmute", description = "Temporarily mute a player.",
    usage = "/tempmute <player> <duration> [reason]")
@Permissive(perm = "datura.tempmute")
@Completion(index = 0, args = {"%player%"})
@Completion(index = 1, args = {"<duration>"})
public final class TempmuteCommand extends Commander
{
    public TempmuteCommand(final @NotNull Datura plugin)
    {
        super(plugin);
    }

    @Subcommand(permission = "datura.tempmute", args = {OfflinePlayer.class, String.class})
    public void tempmute(final CommandSender sender, final OfflinePlayer target, final String durationAndReason)
    {
        final PunishmentCommandSupport.ParsedDurationAndReason parsed;
        try
        {
            parsed = PunishmentCommandSupport.parseDurationAndReason(durationAndReason);
        }
        catch (IllegalArgumentException exception)
        {
            sender.sendPlainMessage("Invalid duration. Use values such as 30m, 2h, 7d, or 1w2d.");
            return;
        }

        final Datura plugin = (Datura) getPlugin();
        PunishmentCommandSupport.respond(plugin, sender,
            plugin.getPunishmentManager().mute(target, sender, parsed.reason(), parsed.duration()),
            ignored -> "Temporarily muted " + PunishmentCommandSupport.nameOf(target) + " for "
                + parsed.duration() + ".");
    }
}
