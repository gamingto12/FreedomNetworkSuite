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

package fns.veritas.client;

import discord4j.core.DiscordClientBuilder;
import discord4j.core.GatewayDiscordClient;
import discord4j.core.event.domain.interaction.ChatInputInteractionEvent;
import discord4j.core.object.entity.Guild;
import discord4j.core.object.entity.PartialMember;
import discord4j.core.object.entity.User;
import discord4j.core.object.entity.channel.Channel;
import discord4j.core.object.entity.channel.TextChannel;
import discord4j.core.spec.MessageCreateSpec;
import discord4j.gateway.intent.Intent;
import discord4j.gateway.intent.IntentSet;
import fns.veritas.Aggregate;
import fns.veritas.Veritas;
import fns.veritas.cmd.base.BotCommandHandler;
import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;

public class BotClient
{
    private final GatewayDiscordClient client;
    private final BotConfig config;
    private final List<String> subdomains;
    private final BotCommandHandler commandHandler;

    public BotClient(final Veritas plugin, final BotConfig config)
    {
        this.config = config;
        this.subdomains = List.of("discordapp.com", "discord.com", "discord.gg");

        this.client = DiscordClientBuilder.create(config.getToken())
                                          .build()
                                          .gateway()
                                          .setEnabledIntents(IntentSet.of(Intent.GUILDS,
                                                                         Intent.GUILD_MESSAGES,
                                                                         Intent.MESSAGE_CONTENT))
                                          .login()
                                          .block();

        if (client == null)
            throw new IllegalStateException();

        this.commandHandler = new BotCommandHandler(plugin, client.getRestClient());
        commandHandler.registerCommands()
                      .onErrorResume(error ->
                      {
                          Aggregate.getLogger().error("Failed to register Discord slash commands.");
                          Aggregate.getLogger().error(error);
                          return Mono.empty();
                      })
                      .subscribe();

        client.on(ChatInputInteractionEvent.class)
              .flatMap(commandHandler::handle)
              .subscribe(ignored -> {},
                         error ->
                         {
                             Aggregate.getLogger().error("Discord slash command event stream failed.");
                             Aggregate.getLogger().error(error);
                         });
    }
    public GatewayDiscordClient getClient()
    {
        return client;
    }

    public void messageChatChannel(String message, boolean system)
    {
        sendChatChannelMessage(message, system)
            .onErrorResume(error ->
            {
                Aggregate.getLogger().error("Failed to send message to the chat channel.");
                Aggregate.getLogger().error(error);
                return Mono.empty();
            })
            .subscribe();
    }

    public Mono<Void> sendChatChannelMessage(final String message, final boolean system)
    {
        if (config.getChatChannelId().asLong() == 0)
            return Mono.empty();

        final String sanitizedMessage = (system) ? message : sanitizeChatMessage(message);

        if (sanitizedMessage.isBlank())
            return Mono.empty();

        final MessageCreateSpec spec = MessageCreateSpec.builder()
                                                        .content(sanitizedMessage)
                                                        .build();

        return getClient()
            .getChannelById(config.getChatChannelId())
            .ofType(TextChannel.class)
            .switchIfEmpty(Mono.error(new IllegalStateException(
                "The configured chat channel does not exist or is not a text channel.")))
            .flatMap(channel -> channel.createMessage(spec))
            .then();
    }

    public Mono<Void> shutdown()
    {
        return client.logout()
                     .doFinally(signal -> commandHandler.shutdown());
    }

    private String sanitizeChatMessage(String message)
    {
        String newMessage = message;

        if (message.contains("@"))
        {
            newMessage = message.replace("@", "@\u200B");
        }

        if (message.toLowerCase().contains("discord.gg")) // discord.gg/invite works as an invite
        {
            return "";
        }

        for (String subdomain : subdomains)
        {
            if (message.toLowerCase().contains(subdomain + "/invite"))
            {
                return "";
            }
        }

        if (message.contains("§"))
        {
            newMessage = message.replace("§", "");
        }

        return deformat(newMessage);
    }

    public Mono<Boolean> isAdmin(final User user)
    {
        return getGuild().flatMap(guild -> guild.getMemberById(user.getId()))
            .flatMapMany(PartialMember::getRoles)
            .filter(role -> getConfig().getAdminRoleId().asLong() == role.getId().asLong())
            .filter(Objects::nonNull)
            .next()
            .hasElement();
    }

    public Mono<Channel> getLogsChannel()
    {
        return getGuild().flatMap(guild -> guild.getChannelById(getConfig().getLogChannelId()));
    }

    public Mono<Channel> getChatChannel()
    {
        return getGuild().flatMap(guild -> guild.getChannelById(getConfig().getChatChannelId()));
    }

    public Mono<Guild> getGuild() {
        return getClient().getGuildById(getConfig().getGuildId());
    }

    public BotConfig getConfig()
    {
        return config;
    }

    public String deformat(String input)
    {
        return input.replaceAll("([_\\\\`*>|])", "\\\\$1");
    }
}
