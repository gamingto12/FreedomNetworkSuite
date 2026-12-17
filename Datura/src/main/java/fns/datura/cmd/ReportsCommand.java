package fns.datura.cmd;

import fns.datura.Datura;
import fns.datura.report.ReportManager.Report;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Base;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
import java.util.List;
import java.util.Optional;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

@Info(name = "reports", description = "Review and resolve player reports.",
    usage = "/reports [view <id> | resolve <id> [note]]")
@Permissive(perm = "datura.reports.staff")
@Completion(index = 0, args = {"view", "resolve"})
public final class ReportsCommand extends Commander
{
    public ReportsCommand(final @NotNull Datura plugin)
    {
        super(plugin);
    }

    @Base
    public void list(final CommandSender sender)
    {
        final Datura plugin = (Datura) getPlugin();
        ReportCommandSupport.respond(plugin, sender, plugin.getReportManager().listOpen(),
            ReportsCommand::formatOpenReports);
    }

    @Subcommand(permission = "datura.reports.staff", args = {String.class, Long.class},
        literalIndex = 0, literals = {"view"})
    public void view(final CommandSender sender, final String action, final long id)
    {
        final Datura plugin = (Datura) getPlugin();
        ReportCommandSupport.respond(plugin, sender, plugin.getReportManager().get(id),
            report -> report.map(Report::details).orElse("No report exists with ID #" + id + "."));
    }

    @Subcommand(permission = "datura.reports.staff", args = {String.class, Long.class},
        literalIndex = 0, literals = {"resolve"})
    public void resolve(final CommandSender sender, final String action, final long id)
    {
        resolve(sender, id, "Resolved.");
    }

    @Subcommand(permission = "datura.reports.staff", args = {String.class, Long.class, String.class},
        literalIndex = 0, literals = {"resolve"})
    public void resolve(final CommandSender sender, final String action, final long id, final String note)
    {
        resolve(sender, id, note);
    }

    private void resolve(final CommandSender sender, final long id, final String note)
    {
        final Datura plugin = (Datura) getPlugin();
        ReportCommandSupport.respond(plugin, sender,
            plugin.getReportManager().resolve(id, sender.getName(), note),
            resolved -> resolved ? "Resolved report #" + id + "." : "Report #" + id + " is not open.");
    }

    private static String formatOpenReports(final List<Report> reports)
    {
        if (reports.isEmpty())
            return "There are no open reports.";
        return "Open reports:\n" + String.join("\n", reports.stream().map(Report::summary).toList());
    }
}
