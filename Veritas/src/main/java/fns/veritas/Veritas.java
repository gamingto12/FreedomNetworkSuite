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

package fns.veritas;

import fns.veritas.client.BotClient;
import java.time.Duration;
import org.bukkit.plugin.java.JavaPlugin;
import reactor.core.publisher.Mono;

public class Veritas extends JavaPlugin
{
    private Aggregate aggregate;

    @Override
    public void onEnable()
    {
        this.aggregate = new Aggregate(this);

        final BotClient bot = aggregate.getBot();
        if (bot == null)
            return;

        Aggregate.getLogger()
                 .info("Veritas has been enabled!");
        bot.messageChatChannel("**Server has started**", true);
    }

    @Override
    public void onDisable()
    {
        if (aggregate == null || aggregate.getBot() == null)
            return;

        final BotClient bot = aggregate.getBot();
        try
        {
            bot.sendChatChannelMessage("**Server is shutting down**", true)
               .onErrorResume(error ->
               {
                   Aggregate.getLogger().error("Failed to send the shutdown notification.");
                   Aggregate.getLogger().error(error);
                   return Mono.empty();
               })
               .then(bot.shutdown())
               .block(Duration.ofSeconds(5));
        }
        catch (RuntimeException error)
        {
            Aggregate.getLogger().error("Failed to shut down the Discord client cleanly.");
            Aggregate.getLogger().error(error);
        }
    }

    public Aggregate getAggregate()
    {
        return aggregate;
    }
}
