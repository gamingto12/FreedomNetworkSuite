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

import fns.patchwork.command.annotation.Base;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
import fns.patchwork.provider.ContextProvider;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.kyori.adventure.text.Component;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Base for Paper Brigadier-backed commands. Annotations describe handlers while
 * Paper owns registration, dispatch, permissions, and completion lifecycle.
 */
public abstract class Commander implements BasicCommand
{
    private final JavaPlugin plugin;
    private final Info info;
    private final Permissive perms;
    private final List<SubcommandHandler> subcommands;
    private final List<Completion> completions;
    private final Method baseMethod;

    protected Commander(final @NotNull JavaPlugin plugin)
    {
        this.plugin = plugin;
        this.info = requireAnnotation(Info.class);
        this.perms = requireAnnotation(Permissive.class);
        if (info.name().isBlank())
            throw new IllegalArgumentException("Command name cannot be blank: " + getClass().getName());

        final List<Method> methods = Arrays.stream(getClass().getDeclaredMethods())
                                           .sorted(Comparator.comparing(Method::getName))
                                           .toList();
        final List<Method> baseMethods = methods.stream()
                                                .filter(method -> method.isAnnotationPresent(Base.class))
                                                .toList();
        if (baseMethods.size() > 1)
            throw new IllegalArgumentException("Only one @Base handler is allowed: " + getClass().getName());
        this.baseMethod = baseMethods.isEmpty() ? null : baseMethods.getFirst();
        if (baseMethod != null)
            validateHandler(baseMethod, new Class<?>[0]);

        this.subcommands = methods.stream()
                                  .filter(method -> method.isAnnotationPresent(Subcommand.class))
                                  .map(method -> {
                                      final Subcommand annotation = method.getAnnotation(Subcommand.class);
                                      validateHandler(method, annotation.args());
                                      validateLiterals(annotation);
                                      return new SubcommandHandler(method, annotation);
                                  })
                                  .toList();
        this.completions = List.of(getClass().getAnnotationsByType(Completion.class));
        if (baseMethod == null && subcommands.isEmpty())
            throw new IllegalArgumentException("Command has no handlers: " + getClass().getName());
        for (final Completion completion : completions)
        {
            if (completion.index() < 0)
                throw new IllegalArgumentException("Completion index cannot be negative: " + getClass().getName());
        }
    }

    @Override
    public final @Nullable String permission()
    {
        return perms.perm().isBlank() ? null : perms.perm();
    }

    @Override
    public final boolean canUse(final CommandSender sender)
    {
        final String permission = permission();
        return permission == null || sender.hasPermission(permission);
    }

    @Override
    public final void execute(final CommandSourceStack source, final String[] args)
    {
        final CommandSender sender = source.getSender();
        if (perms.onlyPlayers() && !(sender instanceof Player))
        {
            sender.sendMessage(Component.text("This command can only be run by players."));
            return;
        }
        if (!canUse(sender))
        {
            sender.sendMessage(Component.text(perms.noPerms()));
            return;
        }

        if (args.length == 0)
        {
            if (baseMethod == null)
            {
                sendUsage(sender);
                return;
            }
            invoke(baseMethod, sender, new Object[0]);
            return;
        }

        final List<ResolvedHandler> matches = new ArrayList<>();
        final ContextProvider provider = new ContextProvider();
        for (final SubcommandHandler handler : subcommands)
        {
            final Optional<Object[]> parsed = parseArguments(args, handler, provider);
            parsed.ifPresent(objects -> matches.add(new ResolvedHandler(handler, objects)));
        }
        if (matches.isEmpty())
        {
            sendUsage(sender);
            return;
        }

        final int mostSpecificArgumentCount = matches.stream()
                                                     .mapToInt(match -> match.handler().annotation().args().length)
                                                     .max()
                                                     .orElseThrow();
        final List<ResolvedHandler> mostSpecific = matches.stream()
                                                          .filter(match -> match.handler()
                                                                                .annotation()
                                                                                .args()
                                                                                .length == mostSpecificArgumentCount)
                                                          .toList();
        final int mostSpecificLiteralCount = mostSpecific.stream()
                                                         .mapToInt(match -> match.handler()
                                                                                .annotation()
                                                                                .literals()
                                                                                .length)
                                                         .max()
                                                         .orElse(0);
        final List<ResolvedHandler> selected = mostSpecific.stream()
                                                           .filter(match -> match.handler()
                                                                                 .annotation()
                                                                                 .literals()
                                                                                 .length == mostSpecificLiteralCount)
                                                           .toList();
        if (selected.size() != 1)
        {
            plugin.getSLF4JLogger().error("Ambiguous command handlers for /{} {}",
                                          info.name(), String.join(" ", args));
            sendUsage(sender);
            return;
        }

        final ResolvedHandler resolved = selected.getFirst();
        final String permission = resolved.handler().annotation().permission();
        if (!permission.isBlank() && !sender.hasPermission(permission))
        {
            sender.sendMessage(Component.text(perms.noPerms()));
            return;
        }
        invoke(resolved.handler().method(), sender, resolved.arguments());
    }

    @Override
    public final @NotNull List<String> suggest(final CommandSourceStack source, final String[] args)
    {
        if (args.length == 0)
            return List.of();

        final String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        final int argumentIndex = args.length - 1;
        final Set<String> suggestions = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (final Completion completion : completions)
        {
            if (completion.index() != argumentIndex)
                continue;
            for (final String suggestion : completion.args())
                addSuggestions(suggestions, suggestion, prefix);
        }
        return List.copyOf(suggestions);
    }

    private void addSuggestions(final Set<String> suggestions, final String value, final String prefix)
    {
        final List<String> values = switch (value)
        {
            case "%player%" -> Bukkit.getOnlinePlayers()
                                      .stream()
                                      .map(Player::getName)
                                      .toList();
            case "%world%" -> Bukkit.getWorlds()
                                     .stream()
                                     .map(World::getName)
                                     .toList();
            case "%number%" -> List.of("0", "1", "2", "3", "4", "5", "6", "7", "8", "9");
            case "%material%" -> Arrays.stream(Material.values())
                                       .map(Material::name)
                                       .toList();
            case "%location%" -> Bukkit.getWorlds()
                                        .stream()
                                        .map(World::getName)
                                        .map(world -> world + " 0 0 0")
                                        .toList();
            default -> List.of(value);
        };
        values.stream()
              .filter(suggestion -> suggestion.toLowerCase(Locale.ROOT).startsWith(prefix))
              .forEach(suggestions::add);
    }

    private Optional<Object[]> parseArguments(final String[] args,
                                              final SubcommandHandler handler,
                                              final ContextProvider provider)
    {
        final Subcommand annotation = handler.annotation();
        final Class<?>[] types = annotation.args();
        if (types.length == 0 || !matchesLiterals(args, annotation))
            return Optional.empty();

        final Object[] parsed = new Object[types.length];
        int cursor = 0;
        for (int i = 0; i < types.length; i++)
        {
            final Class<?> type = wrapPrimitive(types[i]);
            if (type == String.class)
            {
                if (i == types.length - 1)
                {
                    if (cursor >= args.length)
                        return Optional.empty();
                    parsed[i] = String.join(" ", Arrays.copyOfRange(args, cursor, args.length));
                    cursor = args.length;
                }
                else
                {
                    if (cursor >= args.length)
                        return Optional.empty();
                    parsed[i] = args[cursor++];
                }
                continue;
            }

            if (type == Location.class)
            {
                if (args.length - cursor < 4)
                    return Optional.empty();
                final String location = String.join(" ", Arrays.copyOfRange(args, cursor, cursor + 4));
                final Optional<?> result = provider.fromString(location, Location.class);
                if (result.isEmpty())
                    return Optional.empty();
                parsed[i] = result.get();
                cursor += 4;
                continue;
            }

            if (cursor >= args.length)
                return Optional.empty();
            final Optional<?> result = provider.fromString(args[cursor++], type);
            if (result.isEmpty())
                return Optional.empty();
            parsed[i] = result.get();
        }
        return cursor == args.length ? Optional.of(parsed) : Optional.empty();
    }

    private boolean matchesLiterals(final String[] args, final Subcommand annotation)
    {
        final int index = annotation.literalIndex();
        if (index < 0)
            return true;
        if (index >= args.length)
            return false;
        return Arrays.stream(annotation.literals())
                     .anyMatch(literal -> literal.equalsIgnoreCase(args[index]));
    }

    private void invoke(final Method method, final CommandSender sender, final Object[] arguments)
    {
        final Object[] invocationArguments = new Object[arguments.length + 1];
        if (method.getParameterTypes()[0] == Player.class && !(sender instanceof Player))
        {
            sender.sendMessage(Component.text("This command can only be run by players."));
            return;
        }
        invocationArguments[0] = sender;
        System.arraycopy(arguments, 0, invocationArguments, 1, arguments.length);
        try
        {
            method.invoke(this, invocationArguments);
        }
        catch (IllegalAccessException | InvocationTargetException exception)
        {
            final Throwable cause = exception instanceof InvocationTargetException invocation
                ? invocation.getCause()
                : exception;
            plugin.getSLF4JLogger().error("Failed to execute /{} command handler {}",
                                          info.name(), method.getName(), cause);
            sender.sendMessage(Component.text("An error occurred while executing this command."));
        }
    }

    private void sendUsage(final CommandSender sender)
    {
        sender.sendMessage(Component.text(info.usage().replace("<command>", info.name())));
    }

    private void validateHandler(final Method method, final Class<?>[] argumentTypes)
    {
        if (!Modifier.isPublic(method.getModifiers()))
            throw new IllegalArgumentException("Command handler must be public: " + method);
        if (method.getReturnType() != void.class)
            throw new IllegalArgumentException("Command handler must return void: " + method);

        final Class<?>[] parameterTypes = method.getParameterTypes();
        if (parameterTypes.length != argumentTypes.length + 1
            || (parameterTypes[0] != CommandSender.class && parameterTypes[0] != Player.class))
        {
            throw new IllegalArgumentException("Command handler must take a CommandSender or Player followed by its "
                                               + "declared arguments: " + method);
        }
        for (int i = 0; i < argumentTypes.length; i++)
        {
            if (wrapPrimitive(parameterTypes[i + 1]) != wrapPrimitive(argumentTypes[i]))
                throw new IllegalArgumentException("Handler parameter does not match @Subcommand args: " + method);
        }
    }

    private void validateLiterals(final Subcommand annotation)
    {
        if (annotation.literalIndex() == -1 && annotation.literals().length == 0)
            return;
        if (annotation.literalIndex() < 0
            || annotation.literalIndex() >= annotation.args().length
            || annotation.args()[annotation.literalIndex()] != String.class
            || annotation.literals().length == 0)
        {
            throw new IllegalArgumentException("@Subcommand literals require a String argument and a valid index: "
                                               + getClass().getName());
        }
    }

    private Class<?> wrapPrimitive(final Class<?> type)
    {
        if (!type.isPrimitive())
            return type;
        if (type == boolean.class)
            return Boolean.class;
        if (type == double.class)
            return Double.class;
        if (type == int.class)
            return Integer.class;
        if (type == long.class)
            return Long.class;
        if (type == float.class)
            return Float.class;
        if (type == short.class)
            return Short.class;
        if (type == byte.class)
            return Byte.class;
        if (type == char.class)
            return Character.class;
        return type;
    }

    private <A extends java.lang.annotation.Annotation> A requireAnnotation(final Class<A> annotation)
    {
        final A value = getClass().getAnnotation(annotation);
        if (value == null)
            throw new IllegalArgumentException(getClass().getName() + " is missing @" + annotation.getSimpleName());
        return value;
    }

    @NotNull
    public final JavaPlugin getPlugin()
    {
        return plugin;
    }

    final Info getInfo()
    {
        return info;
    }

    private record SubcommandHandler(Method method, Subcommand annotation)
    {
    }

    private record ResolvedHandler(SubcommandHandler handler, Object[] arguments)
    {
    }
}
