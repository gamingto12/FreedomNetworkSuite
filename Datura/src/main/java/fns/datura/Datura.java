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

package fns.datura;

import fns.datura.cmd.AdminChatCommand;
import fns.datura.cmd.BanCommand;
import fns.datura.cmd.CageCommand;
import fns.datura.cmd.ClearDropsCommand;
import fns.datura.cmd.ClearEntitiesCommand;
import fns.datura.cmd.CommandSpyCommand;
import fns.datura.cmd.FuckoffCommand;
import fns.datura.cmd.HaltCommand;
import fns.datura.cmd.KickCommand;
import fns.datura.cmd.LockerCommand;
import fns.datura.cmd.ManageUserCommand;
import fns.datura.cmd.MuteCommand;
import fns.datura.cmd.ReportCommand;
import fns.datura.cmd.ReportsCommand;
import fns.datura.cmd.SmiteCommand;
import fns.datura.cmd.TempbanCommand;
import fns.datura.cmd.TempmuteCommand;
import fns.datura.cmd.UnbanCommand;
import fns.datura.cmd.UnmuteCommand;
import fns.datura.features.CommandSpy;
import fns.datura.features.Fuckoff;
import fns.datura.punishment.Cager;
import fns.datura.punishment.Halter;
import fns.datura.punishment.JdbcPunishmentStore;
import fns.datura.punishment.Locker;
import fns.datura.punishment.PunishmentListener;
import fns.datura.punishment.PunishmentManager;
import fns.datura.report.ReportManager;
import fns.datura.user.SimpleUserData;
import fns.datura.user.JdbcPlayerDataStore;
import fns.networkdata.api.PlayerDataStore;
import fns.datura.sql.SQLite;
import fns.datura.sql.MySQL;
import fns.patchwork.sql.SQL;
import fns.datura.user.UserDataListener;
import fns.patchwork.base.Registration;
import fns.patchwork.command.CommandHandler;
import fns.patchwork.config.ConfigType;
import fns.patchwork.config.GenericConfig;
import fns.patchwork.provider.SubscriptionProvider;
import fns.patchwork.registry.ServiceTaskRegistry;
import fns.patchwork.service.Service;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class Datura extends JavaPlugin
{
    private SQL sql;
    private PlayerDataStore playerDataStore;
    private GenericConfig config;

    // Punishment
    private final Halter halter = new Halter();
    private final Locker locker = new Locker();
    // Features
    private final CommandSpy commandSpy = new CommandSpy();
    private final Fuckoff fuckoff = new Fuckoff();
    private Cager cager;
    private PunishmentManager punishmentManager;
    private ReportManager reportManager;
    private UserDataListener userDataListener;

    @Override
    public void onEnable()
    {
        try
        {
            config = new GenericConfig(ConfigType.TOML, this, "database.toml");
            final var configuredBackend = config.get("database.backend", String.class);
            if (configuredBackend.isEmpty() && config.get("database.host", String.class).isPresent())
            {
                getLogger().warning("No database.backend is configured; defaulting to SQLite. Existing MySQL data "
                    + "will not be migrated. Set database.backend = \"mysql\" to keep using MySQL.");
            }
            final String backend = configuredBackend.orElse("sqlite");
            getLogger().info("Using " + backend + " database backend.");
            sql = switch (backend.toLowerCase(java.util.Locale.ROOT))
            {
                case "sqlite" -> new SQLite(getDataFolder().toPath()
                    .resolve(config.getOrDefault("database.file", String.class, "datura.db")));
                case "mysql" -> new MySQL(config.getString("database.host"),
                                          config.getInt("database.port"),
                                          config.getString("database.name"),
                                          config.getString("database.username"),
                                          config.getString("database.password"));
                default -> throw new IllegalArgumentException("Unsupported database backend: " + backend);
            };
            Registration.getConfigRegistry().register("datura.database", config);
            Registration.getSQLRegistry().setSQL(sql);
            playerDataStore = new JdbcPlayerDataStore(sql);
            punishmentManager = new PunishmentManager(this, new JdbcPunishmentStore(sql));
            reportManager = new ReportManager(this);
        }
        catch (IOException | RuntimeException exception)
        {
            getLogger().severe("Could not initialize Datura's database: " + exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        cager = new Cager(this);
        userDataListener = new UserDataListener(this);
        Registration.getModuleRegistry().addModule(this);
        registerCommands();

        Registration.getServiceTaskRegistry()
                    .registerService(SubscriptionProvider.syncService(this, locker));
        Registration.getServiceTaskRegistry()
                    .registerService(SubscriptionProvider.syncService(this, cager));
        Registration.getServiceTaskRegistry()
                    .registerService(SubscriptionProvider.syncService(this, fuckoff));

        Bukkit.getPluginManager()
              .registerEvents(halter, this);
        Bukkit.getPluginManager()
              .registerEvents(commandSpy, this);

        initializeTables().thenCompose(ignored -> punishmentManager.load())
            .whenComplete((ignored, failure) -> {
                if (!isEnabled())
                    return;
                Bukkit.getScheduler().runTask(this, () -> {
                    if (!isEnabled())
                        return;
                    if (failure != null)
                    {
                        final Throwable cause = failure instanceof CompletionException && failure.getCause() != null
                            ? failure.getCause()
                            : failure;
                        getLogger().log(Level.SEVERE, "Could not initialize Datura's database.", cause);
                        getServer().getPluginManager().disablePlugin(this);
                        return;
                    }

                    Bukkit.getPluginManager().registerEvents(userDataListener, this);
                    Bukkit.getPluginManager().registerEvents(new PunishmentListener(this, punishmentManager), this);
                    for (final Player player : getServer().getOnlinePlayers())
                    {
                        punishmentManager.getBan(player.getUniqueId()).ifPresent(ban ->
                            player.kick(Component.text(ban.message())));
                        userDataListener.loadPlayer(player);
                    }
                    getLogger().info("Database initialized; Datura is ready.");
                });
            });
    }

    private void registerCommands()
    {
        new CommandHandler(this).registerCommands(AdminChatCommand.class,
                                                  BanCommand.class,
                                                  CageCommand.class,
                                                  ClearDropsCommand.class,
                                                  ClearEntitiesCommand.class,
                                                  CommandSpyCommand.class,
                                                  FuckoffCommand.class,
                                                  HaltCommand.class,
                                                  KickCommand.class,
                                                  LockerCommand.class,
                                                  ManageUserCommand.class,
                                                  MuteCommand.class,
                                                  ReportCommand.class,
                                                  ReportsCommand.class,
                                                  SmiteCommand.class,
                                                  TempbanCommand.class,
                                                  TempmuteCommand.class,
                                                  UnbanCommand.class,
                                                  UnmuteCommand.class);
    }

    private CompletableFuture<Void> initializeTables()
    {
        return CompletableFuture.allOf(
            getSQL().createTable("users",
                             "uuid VARCHAR(36) NOT NULL PRIMARY KEY",
                             "username VARCHAR(16) NOT NULL",
                             "player_group VARCHAR(64) NULL",
                             "playtime BIGINT NOT NULL DEFAULT 0",
                             "can_interact BOOLEAN NOT NULL DEFAULT TRUE",
                             "balance BIGINT NOT NULL DEFAULT 0",
                             "transactions_frozen BOOLEAN NOT NULL DEFAULT FALSE",
                             "custom_ac_format TEXT NOT NULL"),
            getSQL().createTable("bans",
                             "uuid VARCHAR(36) NOT NULL PRIMARY KEY",
                             "name VARCHAR(16)",
                             "issuer VARCHAR(16)",
                             "reason VARCHAR(255)",
                             "issued BIGINT",
                             "duration BIGINT"),
            getSQL().createTable("mutes",
                             "uuid VARCHAR(36) NOT NULL PRIMARY KEY",
                             "name VARCHAR(16)",
                             "issuer VARCHAR(16)",
                             "reason VARCHAR(255)",
                             "issued BIGINT",
                             "duration BIGINT"),
            getSQL().createTable("reports",
                             "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY",
                             "reporter_uuid VARCHAR(36) NOT NULL",
                             "reporter_name VARCHAR(16) NOT NULL",
                             "target_uuid VARCHAR(36) NOT NULL",
                             "target_name VARCHAR(16) NOT NULL",
                             "reason TEXT NOT NULL",
                             "created BIGINT NOT NULL",
                             "status VARCHAR(16) NOT NULL DEFAULT 'OPEN'",
                             "handled_by VARCHAR(16) NULL",
                             "resolution TEXT NULL",
                             "resolved BIGINT NULL"));
    }

    public SQL getSQL()
    {
        return sql;
    }

    public PlayerDataStore getPlayerDataStore()
    {
        return playerDataStore;
    }

    @Override
    public void onDisable()
    {
        final var serviceRegistry = Registration.getServiceTaskRegistry();
        unregisterService(serviceRegistry, Locker.class);
        unregisterService(serviceRegistry, Cager.class);
        unregisterService(serviceRegistry, Fuckoff.class);

        final var users = new HashMap<>(Registration.getUserRegistry().getUserDataMap());
        final var saves = new ArrayList<CompletableFuture<Boolean>>();
        users.forEach((user, data) -> {
            if (data instanceof SimpleUserData userData)
            {
                if (sql != null)
                    saves.add(userData.save());
                userData.unregister();
            }
        });
        try
        {
            CompletableFuture.allOf(saves.toArray(CompletableFuture[]::new))
                .orTimeout(5, TimeUnit.SECONDS)
                .join();
        }
        catch (RuntimeException exception)
        {
            getLogger().severe("Timed out or failed while saving user data during shutdown: "
                + exception.getMessage());
        }
        Registration.getModuleRegistry().removeModule(this);
        Registration.getConfigRegistry().unregister("datura.database");
        Registration.getSQLRegistry().setSQL(null);
    }

    private static void unregisterService(final ServiceTaskRegistry registry,
                                          final Class<? extends Service> serviceClass)
    {
        if (registry.getService(serviceClass) != null)
        {
            registry.stopService(serviceClass);
            registry.unregisterService(serviceClass);
        }
    }

    public Halter getHalter()
    {
        return halter;
    }

    public Locker getLocker()
    {
        return locker;
    }

    public Cager getCager()
    {
        return cager;
    }

    public PunishmentManager getPunishmentManager()
    {
        return punishmentManager;
    }

    public ReportManager getReportManager()
    {
        return reportManager;
    }

    public CommandSpy getCommandSpy()
    {
        return commandSpy;
    }

    public Fuckoff getFuckoff()
    {
        return fuckoff;
    }
}
