/*
 * This file is part of FreedomNetworkSuite - https://github.com/SimplexDevelopment/FreedomNetworkSuite
 * Copyright (C) 2023 Simplex Development and contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package fns.veritas.cmd.base;

import discord4j.common.JacksonResources;
import discord4j.core.event.domain.interaction.ChatInputInteractionEvent;
import discord4j.discordjson.json.ApplicationCommandRequest;
import discord4j.rest.RestClient;
import discord4j.rest.service.ApplicationService;
import fns.patchwork.utils.logging.FNS4J;
import fns.veritas.Veritas;
import fns.veritas.cmd.BanCommand;
import fns.veritas.cmd.HelpCommand;
import fns.veritas.cmd.KickCommand;
import fns.veritas.cmd.ListCommand;
import fns.veritas.cmd.TpsCommand;
import fns.veritas.cmd.WhisperCommand;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

public class BotCommandHandler
{
    private final Map<String, BotCommand> commands;
    private final RestClient restClient;
    private final Scheduler serverScheduler;

    public BotCommandHandler(final Veritas plugin, final RestClient restClient)
    {
        this.restClient = restClient;
        this.serverScheduler = Schedulers.fromExecutor(task -> Bukkit.getScheduler().runTask(plugin, task));
        this.commands = Stream.of(new BanCommand(),
                                new HelpCommand(),
                                new KickCommand(),
                                new ListCommand(),
                                new TpsCommand(),
                                new WhisperCommand())
            .collect(Collectors.toUnmodifiableMap(BotCommand::getName, Function.identity()));
    }

    public Mono<Void> registerCommands()
    {
        final List<ApplicationCommandRequest> requests;
        try
        {
            requests = loadCommandRequests();
        }
        catch (IOException exception)
        {
            return Mono.error(exception);
        }

        final ApplicationService applicationService = restClient.getApplicationService();
        return restClient.getApplicationId()
                         .switchIfEmpty(Mono.error(new IllegalStateException(
                             "Discord did not return an application ID.")))
                         .flatMap(applicationId -> applicationService
                             .bulkOverwriteGlobalApplicationCommand(applicationId, requests)
                             .doOnNext(command -> FNS4J.getLogger("Veritas")
                                                       .info("Registered Discord slash command: /" + command.name()))
                             .then());
    }

    private List<ApplicationCommandRequest> loadCommandRequests() throws IOException
    {
        final JacksonResources mapper = JacksonResources.create();
        final List<String> commandNames = commands.keySet().stream().sorted().toList();
        final List<ApplicationCommandRequest> requests = new java.util.ArrayList<>(commandNames.size());
        for (final String commandName : commandNames)
        {
            final String resourceName = "/commands/" + commandName + ".json";
            try (final InputStream resource = getClass().getResourceAsStream(resourceName))
            {
                if (resource == null)
                    throw new IOException("Missing Discord command definition: " + resourceName);
                requests.add(mapper.getObjectMapper().readValue(resource, ApplicationCommandRequest.class));
            }
        }
        return List.copyOf(requests);
    }

    public Mono<Void> handle(final ChatInputInteractionEvent event)
    {
        final BotCommand command = commands.get(event.getCommandName());
        if (command == null)
        {
            return event.reply("Unknown command.")
                         .withEphemeral(true)
                         .then();
        }

        return Mono.defer(() -> command.handle(event, serverScheduler))
                   .subscribeOn(serverScheduler)
                   .onErrorResume(error ->
                   {
                       FNS4J.getLogger("Veritas").error("Failed to handle Discord slash command.");
                       FNS4J.getLogger("Veritas").error(error);
                       return event.reply("The command failed. Please try again.")
                                   .withEphemeral(true)
                                   .then()
                                   .onErrorResume(replyError ->
                                   {
                                       FNS4J.getLogger("Veritas").error(
                                           "Failed to acknowledge the failed slash command.");
                                       FNS4J.getLogger("Veritas").error(replyError);
                                       return Mono.empty();
                                   });
                   });
    }

    public void shutdown()
    {
        serverScheduler.dispose();
    }
}
