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

package fns.fossil;

import fns.fossil.cmd.CakeCommand;
import fns.fossil.cmd.JumpPadCommand;
import fns.fossil.cmd.ShopCommand;
import fns.fossil.cmd.TrailCommand;
import fns.fossil.bouncypads.PadHolder;
import fns.fossil.reactions.ReactionSystem;
import fns.fossil.shop.Shoppe;
import fns.fossil.trail.Trailer;
import fns.patchwork.base.Registration;
import fns.patchwork.command.CommandHandler;
import fns.patchwork.provider.SubscriptionProvider;
import org.bukkit.plugin.java.JavaPlugin;

public class Fossil extends JavaPlugin
{
    private final Trailer trailer = new Trailer();
    private PadHolder padHolder;
    private Shoppe shop;

    @Override
    public void onEnable()
    {
        padHolder = new PadHolder(this);
        shop = new Shoppe(this);

        Registration.getServiceTaskRegistry()
                    .registerService(
                        SubscriptionProvider.syncService(this, trailer));

        new CommandHandler(this).registerCommands(CakeCommand.class,
                                                  JumpPadCommand.class,
                                                  ShopCommand.class,
                                                  TrailCommand.class);

        Registration.getModuleRegistry()
                    .addModule(this);

        ReactionSystem.start(this);
    }

    @Override
    public void onDisable()
    {
        final var serviceRegistry = Registration.getServiceTaskRegistry();
        if (serviceRegistry.getService(Trailer.class) != null)
        {
            serviceRegistry.stopService(Trailer.class);
            serviceRegistry.unregisterService(Trailer.class);
        }
        Registration.getModuleRegistry().removeModule(this);
    }

    public Trailer getTrailer()
    {
        return trailer;
    }

    public PadHolder getPadHolder()
    {
        return padHolder;
    }

    public Shoppe getShop()
    {
        return shop;
    }
}
