package fns.cladis;

import fns.cladis.command.DeopCommand;
import fns.cladis.command.ModStaffCommand;
import fns.cladis.command.OpCommand;
import fns.patchwork.base.Registration;
import fns.patchwork.command.CommandHandler;
import org.bukkit.plugin.java.JavaPlugin;

public class Cladis extends JavaPlugin
{
    private LuckPermsLink luckPermsLink;

    @Override
    public void onEnable()
    {
        if (this.getServer().getPluginManager().getPlugin("LuckPerms") == null)
        {
            getLogger().severe("LuckPerms not found! Disabling Cladis...");
            this.getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.luckPermsLink = new LuckPermsLink(this);

        new CommandHandler(this).registerCommands(DeopCommand.class, ModStaffCommand.class, OpCommand.class);

        Registration.getModuleRegistry()
                    .addModule(this);

        getLogger().info("Cladis enabled!");
    }

    @Override
    public void onDisable()
    {
        Registration.getModuleRegistry()
                    .removeModule(this);

        getLogger().info("Cladis disabled!");
    }

    public LuckPermsLink getLuckPermsLink()
    {
        return this.luckPermsLink;
    }
}
