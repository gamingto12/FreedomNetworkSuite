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

package fns.patchwork.command;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.util.List;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/**
 * Registers commands through Paper's reloadable command lifecycle.
 */
public final class CommandHandler
{
    private final JavaPlugin plugin;

    public CommandHandler(final @NotNull JavaPlugin plugin)
    {
        this.plugin = plugin;
    }

    @SafeVarargs
    public final void registerCommands(final @NotNull Class<? extends Commander>... commandTypes)
    {
        if (commandTypes.length == 0)
            throw new IllegalArgumentException("At least one command type must be provided.");

        final List<Commander> commands = Arrays.stream(commandTypes)
                                               .map(this::instantiate)
                                               .toList();

        plugin.getLifecycleManager()
              .registerEventHandler(LifecycleEvents.COMMANDS, event ->
              {
                  for (final Commander command : commands)
                  {
                      final var info = command.getInfo();
                      event.registrar()
                           .register(info.name(), info.description(), List.of(info.aliases()), command);
                  }
              });
    }

    private Commander instantiate(final Class<? extends Commander> commandType)
    {
        try
        {
            Constructor<? extends Commander> constructor;
            try
            {
                constructor = commandType.getDeclaredConstructor(plugin.getClass());
            }
            catch (NoSuchMethodException ignored)
            {
                constructor = commandType.getDeclaredConstructor(JavaPlugin.class);
            }
            return constructor.newInstance(plugin);
        }
        catch (NoSuchMethodException | InstantiationException | IllegalAccessException
               | InvocationTargetException exception)
        {
            final Throwable cause = exception instanceof InvocationTargetException invocation
                ? invocation.getCause()
                : exception;
            throw new IllegalStateException("Could not create command " + commandType.getName(), cause);
        }
    }
}
