package fns.cladis;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import fns.patchwork.utils.logging.FNS4J;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.types.InheritanceNode;
import net.luckperms.api.node.types.MetaNode;
import org.bukkit.command.CommandSender;

public final class LuckPermsLink
{
    private static final String PSEUDO_OP_DISABLED_META = "cladis-pseudo-op-disabled";
    private static final String PSEUDO_OP_DISABLED_VALUE = "true";

    private final Cladis plugin;
    private final LuckPerms luckPerms;

    public LuckPermsLink(final Cladis plugin)
    {
        this.plugin = plugin;
        this.luckPerms = LuckPermsProvider.get();
        plugin.getSLF4JLogger().info("LuckPerms successfully linked!");
    }

    public Optional<User> getUser(final UUID uuid)
    {
        return Optional.ofNullable(luckPerms.getUserManager().getUser(uuid));
    }

    public Optional<Group> getGroup(final String name)
    {
        return Optional.ofNullable(luckPerms.getGroupManager().getGroup(name));
    }

    public Optional<Group> getPrimaryGroup(final UUID uuid)
    {
        return getUser(uuid).flatMap(user -> getGroup(user.getPrimaryGroup()));
    }

    public List<Group> getRankedGroups()
    {
        return luckPerms.getGroupManager().getLoadedGroups()
                        .stream()
                        .filter(group -> getRankWeight(group).isPresent())
                        .sorted(Comparator.comparingInt(group -> getRankWeight(group).getAsInt()))
                        .toList();
    }

    public OptionalInt getRankWeight(final Group group)
    {
        final OptionalInt weight = group.getWeight();
        if (weight.isPresent())
            return weight;

        return group.getName().equalsIgnoreCase("default")
            ? OptionalInt.of(Integer.MIN_VALUE)
            : OptionalInt.empty();
    }

    public boolean hasGroup(final UUID uuid, final String name)
    {
        return getUser(uuid).map(user -> user.getInheritedGroups(user.getQueryOptions())
                                             .stream()
                                             .anyMatch(group -> group.getName().equalsIgnoreCase(name)))
                            .orElse(false);
    }

    public CompletableFuture<Void> addGroup(final UUID uuid, final Group group)
    {
        return luckPerms.getUserManager().modifyUser(uuid,
            user -> user.data().add(InheritanceNode.builder(group).build()));
    }

    public CompletableFuture<Void> removeGroup(final UUID uuid, final Group group)
    {
        return luckPerms.getUserManager().modifyUser(uuid,
            user -> user.data().remove(InheritanceNode.builder(group).build()));
    }

    public CompletableFuture<Void> ensurePseudoOp(final UUID uuid)
    {
        final Group group = getGroup("fake_op")
            .orElseThrow(() -> new IllegalStateException("The LuckPerms group 'fake_op' does not exist."));

        return luckPerms.getUserManager().modifyUser(uuid, user -> {
            if (isPseudoOpDisabled(user))
                return;

            user.data().add(InheritanceNode.builder(group).build());
        });
    }

    public CompletableFuture<Void> setPseudoOp(final UUID uuid, final boolean enabled)
    {
        final Group group = getGroup("fake_op")
            .orElseThrow(() -> new IllegalStateException("The LuckPerms group 'fake_op' does not exist."));

        return luckPerms.getUserManager().modifyUser(uuid, user -> {
            final MetaNode disabledNode = MetaNode.builder(PSEUDO_OP_DISABLED_META, PSEUDO_OP_DISABLED_VALUE).build();
            if (enabled)
            {
                user.data().remove(disabledNode);
                user.data().add(InheritanceNode.builder(group).build());
            }
            else
            {
                user.data().remove(InheritanceNode.builder(group).build());
                user.data().add(disabledNode);
            }
        });
    }

    private boolean isPseudoOpDisabled(final User user)
    {
        return user.data().toCollection().stream()
            .filter(MetaNode.class::isInstance)
            .map(MetaNode.class::cast)
            .anyMatch(node -> PSEUDO_OP_DISABLED_META.equals(node.getMetaKey())
                && PSEUDO_OP_DISABLED_VALUE.equals(node.getMetaValue()));
    }

    public CompletableFuture<Void> changePrimaryGroup(final UUID uuid, final Group group)
    {
        return luckPerms.getUserManager().modifyUser(uuid, user -> {
            final String previousGroup = user.getPrimaryGroup();
            user.data().add(InheritanceNode.builder(group).build());

            if (!user.setPrimaryGroup(group.getName()).wasSuccessful())
            {
                throw new IllegalStateException("Could not set primary group to " + group.getName());
            }

            if (!previousGroup.equalsIgnoreCase(group.getName()))
            {
                user.data().remove(InheritanceNode.builder(previousGroup).build());
            }
        });
    }

    public void respondWhenComplete(final CompletableFuture<Void> operation, final CommandSender sender,
                                    final Runnable completion)
    {
        operation.whenComplete((ignored, failure) ->
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (failure != null)
                {
                    FNS4J.getLogger("Cladis").error("LuckPerms update failed");
                    sender.sendMessage(Component.text("Unable to update permissions. Check the server log.", NamedTextColor.RED));
                    return;
                }

                completion.run();
            }));
    }

    public boolean isAdmin(final UUID uuid)
    {
        return hasGroup(uuid, "admin")
                || hasGroup(uuid, "senior")
                || hasGroup(uuid, "dev")
                || hasGroup(uuid, "exec");
    }
}
