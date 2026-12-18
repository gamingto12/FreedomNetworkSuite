package fns.nexus;

import com.google.inject.Inject;
import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import fns.nexus.config.NexusConfig;
import fns.nexus.data.MySqlNetworkDataStore;
import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.kyori.adventure.text.Component;
import org.slf4j.Logger;

@Plugin(id = "nexus", name = "Nexus", version = "1.0.0",
    description = "Velocity network data authority for FreedomNetworkSuite",
    authors = "FreedomNetworkSuite Development Team + gamingto12")
public final class Nexus
{
    private static final Component UNAVAILABLE = Component.text(
        "Network data is temporarily unavailable. Please try again later.");

    private final Logger logger;
    private final Path dataDirectory;
    private volatile MySqlNetworkDataStore dataStore;
    private volatile CompletableFuture<Void> ready = CompletableFuture.failedFuture(
        new IllegalStateException("Nexus has not initialized."));

    @Inject
    public Nexus(final Logger logger, @DataDirectory final Path dataDirectory)
    {
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onProxyInitialize(final ProxyInitializeEvent event)
    {
        try
        {
            final NexusConfig config = NexusConfig.load(dataDirectory);
            dataStore = new MySqlNetworkDataStore(config, logger);
            ready = dataStore.initialize();
            ready.whenComplete((ignored, failure) -> {
                if (failure == null)
                    logger.info("Nexus connected to its network data database.");
                else
                    logger.error("Nexus could not initialize its network data database; proxy logins will fail "
                        + "closed.", unwrap(failure));
            });
        }
        catch (IOException | RuntimeException failure)
        {
            logger.error("Could not load Nexus configuration; proxy logins will fail closed.", failure);
            ready = CompletableFuture.failedFuture(failure);
        }
    }

    @Subscribe
    public EventTask onPreLogin(final PreLoginEvent event)
    {
        return EventTask.async(() -> {
            final UUID playerId = event.getUniqueId();
            if (playerId == null)
            {
                event.setResult(PreLoginEvent.PreLoginComponentResult.denied(UNAVAILABLE));
                logger.warn("Cannot verify a login without a UUID for {}.", event.getUsername());
                return;
            }

            try
            {
                ready.thenCompose(ignored -> dataStore.findActiveBan(playerId))
                    .join()
                    .ifPresent(ban -> event.setResult(PreLoginEvent.PreLoginComponentResult.denied(
                        Component.text(ban.message()))));
            }
            catch (CompletionException failure)
            {
                logger.error("Could not check the ban status for {} ({}); denying login.",
                    event.getUsername(), playerId, unwrap(failure));
                event.setResult(PreLoginEvent.PreLoginComponentResult.denied(UNAVAILABLE));
            }
        });
    }

    @Subscribe
    public void onProxyShutdown(final ProxyShutdownEvent event)
    {
        final MySqlNetworkDataStore store = dataStore;
        if (store != null)
            store.close();
    }

    private static Throwable unwrap(final Throwable failure)
    {
        return failure instanceof CompletionException && failure.getCause() != null
            ? failure.getCause()
            : failure;
    }
}
