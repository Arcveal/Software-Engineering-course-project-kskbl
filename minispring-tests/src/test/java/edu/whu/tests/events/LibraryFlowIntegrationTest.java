package edu.whu.tests.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.whu.library.Book;
import edu.whu.library.BorrowRecord;
import edu.whu.library.BorrowRejectedException;
import edu.whu.library.BorrowRequest;
import edu.whu.library.BorrowerType;
import edu.whu.library.LibraryDemo;
import edu.whu.library.LibraryOperations;
import edu.whu.library.config.LibraryEventConfiguration.Channel;
import edu.whu.library.event.BorrowAuditListener;
import edu.whu.library.notification.BorrowerRecipientDirectory;
import edu.whu.library.notification.LegacySmsClient;
import edu.whu.library.notification.RecordingNoticeSender;
import edu.whu.library.store.BookCatalog;
import edu.whu.library.store.BorrowRecordStore;
import edu.whu.minispring.MiniApplicationContext;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 真实借阅流程与5号事件、通知、审计和短信渠道的集成验证。 */
class LibraryFlowIntegrationTest {

    @Test
    void t16_successfulBorrowNotifiesAndAuditsExactlyOnce() {
        List<String> trace = new ArrayList<>();
        try (MiniApplicationContext context = new MiniApplicationContext(trace::add)) {
            prepare(context, Channel.EMAIL, "s001@example.edu");
            LibraryOperations service = context.getBean(LibraryOperations.class);

            BorrowRecord record = service.borrow(
                    new BorrowRequest("S-001", BorrowerType.STUDENT, "B-001"));

            assertEquals(new BorrowRecord("S-001", "B-001", 14), record);
            assertEquals("BORROWED",
                    context.getBean(BookCatalog.class).require("B-001").stateName());
            assertEquals(1, context.getBean(BorrowRecordStore.class).count());
            BorrowAuditListener audit = context.getBean(BorrowAuditListener.class);
            assertEquals(1, audit.count());
            assertEquals(record, audit.events().getFirst().record());
            assertEquals(
                    List.of(new RecordingNoticeSender.Notice(
                            "s001@example.edu",
                            "借阅成功:借阅者=S-001,图书=B-001,借期=14天")),
                    context.getBean(RecordingNoticeSender.class).notices());
            assertFalse(trace.isEmpty());
        }
    }

    @Test
    void t16_rejectedBorrowKeepsStateRecordsNotificationsAndAuditUnchanged() {
        try (MiniApplicationContext context = new MiniApplicationContext(event -> { })) {
            prepare(context, Channel.EMAIL, "s001@example.edu");
            BookCatalog catalog = context.getBean(BookCatalog.class);
            catalog.add(new Book("B-002", "《算法导论》"));
            catalog.require("B-002").markMaintenance();
            LibraryOperations service = context.getBean(LibraryOperations.class);

            service.borrow(new BorrowRequest("S-001", BorrowerType.STUDENT, "B-001"));
            assertThrows(BorrowRejectedException.class, () -> service.borrow(
                    new BorrowRequest("S-002", BorrowerType.STUDENT, "B-001")));
            assertThrows(BorrowRejectedException.class, () -> service.borrow(
                    new BorrowRequest("S-002", BorrowerType.STUDENT, "B-002")));

            assertEquals("BORROWED", catalog.require("B-001").stateName());
            assertEquals("MAINTENANCE", catalog.require("B-002").stateName());
            assertEquals(1, context.getBean(BorrowRecordStore.class).count());
            assertEquals(1, context.getBean(BorrowAuditListener.class).count());
            assertEquals(1, context.getBean(RecordingNoticeSender.class).notices().size());
        }
    }

    @Test
    void t18_l06_l07_smsBorrowUsesMonitoredInterfaceAndCallsLegacyClientOnce() {
        List<String> trace = new ArrayList<>();
        try (MiniApplicationContext context = new MiniApplicationContext(trace::add)) {
            prepare(context, Channel.SMS, "13800000001");
            LibraryOperations service = context.getBean(LibraryOperations.class);

            assertTrue(Proxy.isProxyClass(service.getClass()), "应返回 JDK 接口代理");
            assertSame(service, context.getBean(LibraryOperations.class));

            BorrowRecord record = service.borrow(
                    new BorrowRequest("S-001", BorrowerType.STUDENT, "B-001"));

            assertEquals("B-001", record.bookId());
            assertEquals(
                    List.of(new LegacySmsClient.SmsCall(
                            "13800000001",
                            "借阅成功:借阅者=S-001,图书=B-001,借期=14天")),
                    context.getBean(LegacySmsClient.class).calls());
            assertEquals(1, context.getBean(BorrowAuditListener.class).count());
            assertEquals(1, context.getBean(BorrowRecordStore.class).count());

            assertEquals(List.of("log-enter", "timer-start", "target"), trace.subList(0, 3));
            assertTrue(trace.get(3).startsWith("timer-end"));
            assertEquals("log-exit", trace.getLast());
        }
    }

    private static void prepare(
            MiniApplicationContext context, Channel channel, String recipient) {
        LibraryDemo.registerBeans(context, channel);
        context.start();
        context.getBean(BookCatalog.class).add(new Book("B-001", "《数据结构》"));
        context.getBean(BorrowerRecipientDirectory.class)
                .register("S-001", recipient);
        LibraryDemo.attachEventListeners(context);
    }
}
