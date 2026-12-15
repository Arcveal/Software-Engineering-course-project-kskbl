package edu.whu.tests.ioc;

import edu.whu.minispring.MiniApplicationContext;
import edu.whu.minispring.annotation.Qualifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static edu.whu.minispring.ScopeType.*;
import static org.junit.jupiter.api.Assertions.*;

public class InjectionTest {
    private final MiniApplicationContext context = new MiniApplicationContext();

    @AfterEach
    void close() {
        context.close();
    }

    public interface Port {}
    public static class First implements Port {
        static int created;
        public First() { created++; }
    }
    public static class Second implements Port {}
    public record Middle(Port port) {}
    public record Root(Middle middle) {}
    public record Selected(@Qualifier("second") Port port) {}
    public record A(B b) {}
    public record B(A a) {}

    @Test
    void t01_explicitRegistrationAndLazyLookup() {
        First.created = 0;
        context.register("first", First.class, SINGLETON);
        assertThrows(IllegalStateException.class, () -> context.getBean("first"));
        context.start();
        assertEquals(0, First.created);
        assertThrows(IllegalStateException.class, () -> context.register("late", Second.class, SINGLETON));
        assertThrows(IllegalArgumentException.class, () -> context.getBean(Second.class));
        assertThrows(IllegalArgumentException.class, () -> context.getBean("unknown"));
        assertSame(context.getBean("first"), context.getBean(Port.class));
        assertEquals(1, First.created);
    }

    @Test
    void t04_recursiveInjectionReusesSingletonDependency() {
        context.register("root", Root.class, PROTOTYPE);
        context.register("middle", Middle.class, SINGLETON);
        context.register("second", Second.class, SINGLETON);
        context.start();
        Middle middle = context.getBean(Root.class).middle();
        assertSame(context.getBean("second"), middle.port());
        assertSame(middle, context.getBean(Root.class).middle());
    }

    @Test
    void t05_missingDependencyIdentifiesType() {
        context.register("middle", Middle.class, SINGLETON);
        context.start();
        var error = assertThrows(IllegalArgumentException.class, () -> context.getBean(Middle.class));
        assertTrue(error.getMessage().contains(Port.class.getName()));
    }

    @Test
    void t05_t06_ambiguityRequiresExactName() {
        context.register("first", First.class, SINGLETON);
        context.register("second", Second.class, SINGLETON);
        context.register("middle", Middle.class, SINGLETON);
        context.register("selected", Selected.class, SINGLETON);
        context.start();
        var error = assertThrows(IllegalArgumentException.class, () -> context.getBean(Middle.class));
        assertTrue(error.getMessage().contains("[first, second]"));
        assertSame(context.getBean("second"), context.getBean(Selected.class).port());
    }

    @Test
    void t06_missingNameDoesNotFallBackToUniqueType() {
        context.register("Second", Second.class, SINGLETON);
        context.register("selected", Selected.class, SINGLETON);
        context.start();
        var error = assertThrows(IllegalArgumentException.class, () -> context.getBean(Selected.class));
        assertTrue(error.getMessage().contains("second"));
    }

    @Test
    void t06_wrongTypeRejectedBeforeConstruction() {
        context.register("second", Root.class, SINGLETON);
        context.register("selected", Selected.class, SINGLETON);
        context.start();
        var error = assertThrows(IllegalArgumentException.class, () -> context.getBean(Selected.class));
        assertTrue(error.getMessage().contains(Port.class.getName()));
        assertTrue(error.getMessage().contains("second"));
    }

    @Test
    void t07_fullPathAndCleanRetry() {
        context.register("A", A.class, SINGLETON);
        context.register("B", B.class, PROTOTYPE);
        context.register("ok", Second.class, SINGLETON);
        context.start();
        var first = assertThrows(IllegalStateException.class, () -> context.getBean(A.class));
        assertTrue(first.getMessage().contains("A → B → A"));
        var retry = assertThrows(IllegalStateException.class, () -> context.getBean(B.class));
        assertEquals("循环依赖 B → A → B", retry.getMessage());
        assertSame(context.getBean("ok"), context.getBean(Second.class));
    }

    @Test
    void duplicateNamePreservesOriginal() {
        context.register("port", Second.class, SINGLETON);
        assertThrows(IllegalArgumentException.class, () -> context.register("port", First.class, SINGLETON));
        context.start();
        assertInstanceOf(Second.class, context.getBean("port"));
    }

    public static class Multiple {
        public Multiple() {}
        public Multiple(Port port) {}
    }

    @Test
    void multiplePublicConstructorsRejected() {
        context.register("multiple", Multiple.class, SINGLETON);
        context.start();
        var error = assertThrows(IllegalArgumentException.class, () -> context.getBean("multiple"));
        assertTrue(error.getMessage().contains("构造器"));
    }
}
