package fns.datura.cmd;

import fns.datura.Datura;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Function;
import java.util.logging.Level;
import org.bukkit.command.CommandSender;

final class ReportCommandSupport
{
    private ReportCommandSupport()
    {
        throw new AssertionError();
    }

    static <T> void respond(final Datura plugin, final CommandSender sender, final CompletableFuture<T> operation,
                            final Function<T, String> response)
    {
        operation.whenComplete((result, failure) ->
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (failure != null)
                {
                    Throwable cause = failure;
                    while (cause instanceof CompletionException && cause.getCause() != null)
                        cause = cause.getCause();
                    if (cause instanceof IllegalArgumentException || cause instanceof IllegalStateException)
                    {
                        sender.sendPlainMessage(cause.getMessage());
                        return;
                    }

                    plugin.getLogger().log(Level.SEVERE, "Report command database operation failed.", failure);
                    sender.sendPlainMessage("The report operation failed. Check the server log.");
                    return;
                }

                sender.sendPlainMessage(response.apply(result));
            }));
    }
}
