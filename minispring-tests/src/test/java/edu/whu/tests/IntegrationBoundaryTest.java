package edu.whu.tests;

import edu.whu.library.*;
import edu.whu.library.config.LibraryEventConfiguration.Channel;
import edu.whu.library.event.BorrowAuditListener;
import edu.whu.library.notification.*;
import edu.whu.library.store.*;
import edu.whu.minispring.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IntegrationBoundaryTest {
    @Test
    void externalLookupsCountEvenWhenContextRejectsThem() {
        var ctx = new MiniApplicationContext();
        assertThrows(IllegalStateException.class, () -> ctx.getBean("missing"));
        ctx.start();
        ctx.close();
        var before = ctx.getBeanAccessStats();
        assertEquals(new BeanAccessStats(1, 0, 1), before);
        assertThrows(IllegalStateException.class, () -> ctx.getBean(Object.class));
        assertEquals(new BeanAccessStats(2, 0, 2), ctx.getBeanAccessStats());
        assertEquals(1, before.totalRequests());
    }

    public static class Token {}
    public record Holder(Token token) {}

    @Test
    void singletonKeepsItsOriginalPrototypeDependency() {
        try (var ctx = new MiniApplicationContext()) {
            ctx.register("token", Token.class, ScopeType.PROTOTYPE);
            ctx.register("holder", Holder.class, ScopeType.SINGLETON);
            ctx.start();
            var token = ctx.getBean(Holder.class).token();
            assertSame(token, ctx.getBean(Holder.class).token());
            assertNotSame(token, ctx.getBean(Token.class));
            assertEquals(new BeanAccessStats(3, 3, 0), ctx.getBeanAccessStats());
        }
    }

    @Test
    void teacherReturnsThenStudentReborrowsWithSeparateNotifications() {
        try (var ctx = new MiniApplicationContext(ignored -> {})) {
            LibraryDemo.registerBeans(ctx, Channel.EMAIL);
            ctx.start();
            LibraryDemo.attachEventListeners(ctx);
            ctx.getBean(BorrowerRecipientDirectory.class)
                    .register("T", "t@example.org").register("S", "s@example.org");
            ctx.getBean(BookCatalog.class).add(new Book("B", "算法"));
            var service = ctx.getBean(LibraryOperations.class);
            var first = service.borrow(new BorrowRequest("T", BorrowerType.TEACHER, "B"));
            service.returnBook("B");
            var second = service.borrow(new BorrowRequest("S", BorrowerType.STUDENT, "B"));
            assertEquals(List.of(new BorrowRecord("T", "B", 30), new BorrowRecord("S", "B", 14)),
                    ctx.getBean(BorrowRecordStore.class).records());
            assertEquals(List.of(first, second), ctx.getBean(BorrowAuditListener.class)
                    .events().stream().map(e -> e.record()).toList());
            assertEquals(List.of(
                    new RecordingNoticeSender.Notice("t@example.org", "借阅成功:借阅者=T,图书=B,借期=30天"),
                    new RecordingNoticeSender.Notice("s@example.org", "借阅成功:借阅者=S,图书=B,借期=14天")),
                    ctx.getBean(RecordingNoticeSender.class).notices());
        }
    }
}
