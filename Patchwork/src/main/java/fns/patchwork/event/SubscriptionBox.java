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

package fns.patchwork.event;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

class SubscriptionBox<T extends FEvent>
{
    private final List<EventSubscription<? extends T>> subscriptions;

    public SubscriptionBox()
    {
        this.subscriptions = new ArrayList<>();
    }

    public void addSubscription(final EventSubscription<? extends T> subscription)
    {
        subscriptions.add(subscription);
    }

    public void removeSubscription(final EventSubscription<?> subscription)
    {
        subscriptions.remove(subscription);
    }

    public void tick(final Collection<? extends T> events)
    {
        final List<EventSubscription<? extends T>> snapshot = List.copyOf(subscriptions);
        for (final T event : List.copyOf(events))
        {
            if (!event.shouldCall())
                continue;

            try
            {
                for (final EventSubscription<? extends T> subscription : snapshot)
                {
                    if (subscription.event().getEventClass().isInstance(event))
                        subscription.dispatch(event);
                }
            }
            finally
            {
                event.reset();
            }
        }
    }

    public void dispatch(final T event)
    {
        final List<EventSubscription<? extends T>> snapshot = List.copyOf(subscriptions);
        for (final EventSubscription<? extends T> subscription : snapshot)
        {
            if (subscription.event().getEventClass().isInstance(event))
                subscription.dispatch(event);
        }
    }
}
