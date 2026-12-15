package edu.whu.tests.ioc;

import edu.whu.minispring.MiniApplicationContext;
import edu.whu.minispring.annotation.Destroy;
import edu.whu.minispring.annotation.Init;
import edu.whu.minispring.annotation.Monitored;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static edu.whu.minispring.ScopeType.*;
import static org.junit.jupiter.api.Assertions.*;

public class LifecycleTest {
    public static class Journal {
        final List<String> events = new ArrayList<>();
        @Init public void open() { events.add("open"); }
        @Destroy public void close() { events.add("close"); }
    }

    public interface Service { boolean ready(); }
    public static class Managed implements Service {
        private final Journal journal;
        private boolean ready;
        public Managed(Journal journal) {
            this.journal = journal;
            journal.events.add("constructed");
        }
        @Init public void init() {
            journal.events.add("initialized");
            ready = true;
        }
        @Monitored public boolean ready() { return ready; }
        @Destroy public void release() { journal.events.add("released"); }
    }

    @Test
    void t02_t08_cacheProxyAndRunCallbacksOnTarget() {
        var context = new MiniApplicationContext(event -> {});
        context.register("service", Managed.class, SINGLETON);
        context.register("journal", Journal.class, SINGLETON);
        context.start();
        Journal journal;
        try (context) {
            var service = context.getBean(Service.class);
            assertTrue(Proxy.isProxyClass(service.getClass()));
            assertSame(service, context.getBean("service"));
            assertTrue(service.ready());
            journal = context.getBean(Journal.class);
            assertEquals(List.of("open", "constructed", "initialized"), journal.events);
        }
        context.close();
        assertEquals(List.of("open", "constructed", "initialized", "released", "close"), journal.events);
        assertThrows(IllegalStateException.class, () -> context.getBean("service"));
        assertThrows(IllegalStateException.class, () -> context.getBean(Service.class));
    }

    public record Holder(Journal journal) {}

    @Test
    void t03_prototypesAreInitializedButNotTrackedForDestruction() {
        Journal injected;
        try (var context = new MiniApplicationContext()) {
            context.register("holder", Holder.class, SINGLETON);
            context.register("journal", Journal.class, PROTOTYPE);
            context.start();
            injected = context.getBean(Holder.class).journal();
            assertSame(injected, context.getBean(Holder.class).journal());
            var first = context.getBean(Journal.class);
            var second = context.getBean(Journal.class);
            assertNotSame(first, second);
            assertNotSame(injected, first);
            assertEquals(List.of("open"), first.events);
            assertEquals(List.of("open"), second.events);
        }
        assertEquals(List.of("open"), injected.events);
    }

    public record Retry(Journal journal) {
        public Retry { journal.events.add("new"); }
        @Init public void init() {
            if (!journal.events.contains("failed")) {
                journal.events.add("failed");
                throw new IllegalStateException("first attempt");
            }
            journal.events.add("ok");
        }
        @Destroy public void release() { journal.events.add("release"); }
    }

    @Test
    void t07_failedInitializationIsNeitherCachedNorDestroyed() {
        Journal journal;
        try (var context = new MiniApplicationContext()) {
            context.register("retry", Retry.class, SINGLETON);
            context.register("journal", Journal.class, SINGLETON);
            context.start();
            var error = assertThrows(IllegalStateException.class, () -> context.getBean("retry"));
            assertEquals("first attempt", error.getCause().getMessage());
            var retry = context.getBean(Retry.class);
            assertSame(retry, context.getBean("retry"));
            journal = retry.journal();
        }
        assertEquals(List.of("open", "new", "failed", "new", "ok", "release", "close"), journal.events);
    }

    public record Broken(Journal journal) {
        @Destroy public void fail() {
            journal.events.add("fail");
            throw new IllegalArgumentException("cleanup");
        }
    }

    @Test
    void t08_collectFailuresAndContinueInReverseCompletionOrder() {
        var context = new MiniApplicationContext();
        context.register("one", Broken.class, SINGLETON);
        context.register("two", Broken.class, SINGLETON);
        context.register("unused", Broken.class, SINGLETON);
        context.register("journal", Journal.class, SINGLETON);
        context.start();
        context.getBean("two");
        context.getBean("one");
        var journal = context.getBean(Journal.class);
        var error = assertThrows(IllegalStateException.class, context::close);
        var failures = error.getSuppressed();
        assertEquals(2, failures.length);
        assertTrue(failures[0].getMessage().contains("one.fail"));
        assertTrue(failures[1].getMessage().contains("two.fail"));
        assertEquals("cleanup", failures[0].getCause().getMessage());
        assertDoesNotThrow(context::close);
        assertEquals(List.of("open", "fail", "fail", "close"), journal.events);
        assertThrows(IllegalStateException.class, () -> context.getBean("two"));
    }

    public static class Invalid {
        @Destroy public void close(String reason) {}
    }

    @Test
    void invalidDestroySignatureRejectedBeforePublication() {
        try (var context = new MiniApplicationContext()) {
            context.register("invalid", Invalid.class, SINGLETON);
            context.start();
            assertThrows(IllegalArgumentException.class, () -> context.getBean("invalid"));
        }
    }

    public static class DuplicateInit {
        @Init public void first() {}
        @Init public void second() {}
    }

    public static class DuplicateDestroy {
        @Destroy public void first() {}
        @Destroy public void second() {}
    }

    @Test
    void rejectAmbiguousCallbacks() {
        try (var context = new MiniApplicationContext()) {
            context.register("init", DuplicateInit.class, SINGLETON);
            context.register("destroy", DuplicateDestroy.class, SINGLETON);
            context.start();
            assertThrows(IllegalArgumentException.class, () -> context.getBean("init"));
            assertThrows(IllegalArgumentException.class, () -> context.getBean("destroy"));
        }
    }
}
