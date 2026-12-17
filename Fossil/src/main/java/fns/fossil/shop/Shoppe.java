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

package fns.fossil.shop;

import fns.fossil.Fossil;
import fns.fossil.trail.types.BasicTrail;
import fns.fossil.trail.types.FlameTrail;
import fns.fossil.trail.types.HeartTrail;
import fns.fossil.trail.types.RainbowTrail;
import fns.fossil.trail.types.StrobeTrail;
import fns.patchwork.base.Registration;
import fns.patchwork.user.UserData;
import java.util.Locale;
import org.bukkit.Color;
import org.bukkit.entity.Player;

public class Shoppe
{
    public static final long TRAIL_PRICE = 100L;

    private final Fossil plugin;

    public Shoppe(final Fossil plugin)
    {
        this.plugin = plugin;
    }

    public String buyTrail(final Player player, final String trailName)
    {
        final UserData data = Registration.getUserRegistry().fromPlayer(player);
        if (data == null)
            return "Your player data is not ready yet.";
        if (data.areTransactionsFrozen())
            return "Your transactions are currently frozen.";
        if (data.getBalance() < TRAIL_PRICE)
            return "You need " + TRAIL_PRICE + " coins to buy a trail.";

        final var trail = switch (trailName.toLowerCase(Locale.ROOT))
        {
            case "basic" -> new BasicTrail(player);
            case "flame" -> new FlameTrail(player);
            case "heart" -> new HeartTrail(player);
            case "rainbow" -> new RainbowTrail(player);
            case "strobe" -> new StrobeTrail(player, Color.AQUA, Color.FUCHSIA);
            default -> null;
        };
        if (trail == null)
            return "Available trails: basic, flame, heart, rainbow, strobe.";

        data.removeFromBalance(TRAIL_PRICE);
        plugin.getTrailer().addTrail(trail);
        return "Purchased and equipped the " + trailName.toLowerCase(Locale.ROOT) + " trail for "
            + TRAIL_PRICE + " coins.";
    }
}
