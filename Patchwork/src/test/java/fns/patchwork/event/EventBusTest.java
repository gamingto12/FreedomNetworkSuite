package fns.patchwork.event;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EventBusTest
{
    @Test
    void invokesEverySubscriberOncePerPing()
    {
        final EventBus eventBus = new EventBus(null);
        final TestEvent event = new TestEvent();
        final List<Integer> calls = new ArrayList<>();
        eventBus.addEvent(event);
        eventBus.subscribe(TestEvent.class, ignored -> calls.add(1));
        eventBus.subscribe(TestEvent.class, ignored -> calls.add(2));

        event.ping();
        eventBus.tick();

        assertEquals(List.of(1, 2), calls);
        eventBus.tick();
        assertEquals(List.of(1, 2), calls);
    }

    @Test
    void classSubscriptionReceivesEveryRegisteredEventInstance()
    {
        final EventBus eventBus = new EventBus(null);
        final TestEvent first = new TestEvent();
        final TestEvent second = new TestEvent();
        final List<TestEvent> calls = new ArrayList<>();
        eventBus.addEvent(first);
        eventBus.addEvent(second);
        eventBus.subscribe(TestEvent.class, calls::add);

        first.ping();
        second.ping();
        eventBus.tick();

        assertEquals(Set.of(first, second), Set.copyOf(calls));
    }

    @Test
    void unsubscribeStopsCallbacks()
    {
        final EventBus eventBus = new EventBus(null);
        final TestEvent event = new TestEvent();
        final List<Integer> calls = new ArrayList<>();
        eventBus.addEvent(event);
        final EventSubscription<TestEvent> subscription =
            eventBus.subscribe(TestEvent.class, ignored -> calls.add(1));
        eventBus.unsubscribe(subscription);

        event.ping();
        eventBus.tick();

        assertEquals(List.of(), calls);
    }

    @Test
    void postDispatchesThePostedInstanceImmediately()
    {
        final EventBus eventBus = new EventBus(null);
        final TestEvent registeredEvent = new TestEvent();
        final TestEvent postedEvent = new TestEvent();
        final List<TestEvent> calls = new ArrayList<>();
        eventBus.addEvent(registeredEvent);
        eventBus.subscribe(TestEvent.class, calls::add);

        eventBus.post(postedEvent);

        assertEquals(List.of(postedEvent), calls);
    }

    private static final class TestEvent extends FEvent
    {
        @Override
        public Class<? extends FEvent> getEventClass()
        {
            return TestEvent.class;
        }
    }
}
