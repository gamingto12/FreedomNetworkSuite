package fns.datura.cmd;

import fns.datura.Datura;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

@Info(name = "report", description = "Report a player to staff.", usage = "/report <player> <reason>")
@Permissive(perm = "", onlyPlayers = true)
@Completion(index = 0, args = {"%player%"})
public final class ReportCommand extends Commander
{
    public ReportCommand(final @NotNull Datura plugin)
    {
        super(plugin);
    }

    @Subcommand(permission = "", args = {Player.class, String.class})
    public void report(final CommandSender sender, final Player target, final String reason)
    {
        if (!(sender instanceof Player reporter))
            return;

        final Datura plugin = (Datura) getPlugin();
        ReportCommandSupport.respond(plugin, sender,
            plugin.getReportManager().submit(reporter, target, reason),
            id -> "Your report was sent to staff. Report ID: #" + id + ".");
    }
}
