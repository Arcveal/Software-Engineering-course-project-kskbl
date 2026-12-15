package edu.whu.tests.library;

import static org.junit.jupiter.api.Assertions.*;

import edu.whu.library.Book;
import edu.whu.library.BookNotFoundException;
import edu.whu.library.BorrowRejectedException;
import edu.whu.library.BorrowRequest;
import edu.whu.library.BorrowerType;
import edu.whu.library.LibraryOperations;
import edu.whu.library.LibraryService;
import edu.whu.library.event.BorrowEventPublisher;
import edu.whu.library.policy.BorrowPolicyRouter;
import edu.whu.library.policy.StudentBorrowPolicy;
import edu.whu.library.policy.TeacherBorrowPolicy;
import edu.whu.library.store.BookCatalog;
import edu.whu.library.store.BorrowRecordStore;
import edu.whu.library.workflow.LibraryBorrowWorkflow;
import edu.whu.minispring.MiniApplicationContext;
import edu.whu.minispring.ScopeType;
import edu.whu.tests.library.support.RecordingBorrowEventPublisher;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 容器装配：真实类 + 记录事件的测试替身，验证构造注入、单例与借阅增强接线。 */
class LibraryContainerTest {

    @Test
    void containerWiresStudentBorrowAndPublisher() {
        List<String> trace = new ArrayList<>();
        try (MiniApplicationContext context = new MiniApplicationContext(trace::add)) {
            registerAll(context);
            context.start();

            context.getBean(BookCatalog.class).add(new Book("B-1", "《数据结构》"));
            context.getBean(BookCatalog.class).add(new Book("B-2", "《算法导论》"));

            LibraryOperations service = context.getBean(LibraryOperations.class);
            assertSame(service, context.getBean(LibraryOperations.class), "singleton 复用同一代理");
            assertTrue(Proxy.isProxyClass(service.getClass()), "借阅接口应返回 JDK 代理");

            var record = service.borrow(new BorrowRequest("S-1", BorrowerType.STUDENT, "B-1"));
            assertEquals(14, record.days());
            assertEquals("BORROWED", context.getBean(BookCatalog.class).require("B-1").stateName());
            var publisher = context.getBean(RecordingBorrowEventPublisher.class);
            assertEquals(1, publisher.count());
            assertEquals(record, publisher.events().get(0).record());
            assertFalse(trace.isEmpty(), "借阅方法应经过代理增强");
        }
    }

    @Test
    void failedBorrowKeepsStateRecordsAndEventsThenLaterBorrowStillWorks() {
        try (MiniApplicationContext context = new MiniApplicationContext(event -> { })) {
            registerAll(context);
            context.start();
            var catalog = context.getBean(BookCatalog.class);
            catalog.add(new Book("B-1", "《数据结构》"));
            catalog.add(new Book("B-2", "《算法导论》"));
            LibraryOperations service = context.getBean(LibraryOperations.class);
            var publisher = context.getBean(RecordingBorrowEventPublisher.class);

            service.borrow(new BorrowRequest("S-1", BorrowerType.STUDENT, "B-1"));
            var records = context.getBean(BorrowRecordStore.class);
            assertThrows(BorrowRejectedException.class,
                    () -> service.borrow(new BorrowRequest("S-2", BorrowerType.STUDENT, "B-1")));
            assertEquals("BORROWED", catalog.require("B-1").stateName());
            assertEquals(1, records.count());
            assertEquals(1, publisher.count());

            assertThrows(BookNotFoundException.class,
                    () -> service.borrow(new BorrowRequest("S-3", BorrowerType.STUDENT, "NONE")));
            assertEquals(1, publisher.count());

            service.borrow(new BorrowRequest("T-1", BorrowerType.TEACHER, "B-2"));
            assertEquals(2, records.count());
            assertEquals(2, publisher.count());
        }
    }

    @Test
    void removingPublisherRegistrationIsReportedAsMissingDependency() {
        try (MiniApplicationContext context = new MiniApplicationContext(event -> { })) {
            context.register("bookCatalog", BookCatalog.class, ScopeType.SINGLETON);
            context.register("borrowRecords", BorrowRecordStore.class, ScopeType.SINGLETON);
            context.register("studentPolicy", StudentBorrowPolicy.class, ScopeType.SINGLETON);
            context.register("teacherPolicy", TeacherBorrowPolicy.class, ScopeType.SINGLETON);
            context.register("policyRouter", BorrowPolicyRouter.class, ScopeType.SINGLETON);
            context.register("borrowWorkflow", LibraryBorrowWorkflow.class, ScopeType.SINGLETON);
            context.register("libraryService", LibraryService.class, ScopeType.SINGLETON);
            context.start();

            var error = assertThrows(IllegalArgumentException.class,
                    () -> context.getBean(LibraryOperations.class));
            assertTrue(error.getMessage().contains(BorrowEventPublisher.class.getName())
                            || error.getMessage().contains("缺少 Bean"),
                    "缺失依赖必须明确报告，不能静默注入 null：" + error.getMessage());
        }
    }

    private static void registerAll(MiniApplicationContext context) {
        context.register("bookCatalog", BookCatalog.class, ScopeType.SINGLETON);
        context.register("borrowRecords", BorrowRecordStore.class, ScopeType.SINGLETON);
        context.register("studentPolicy", StudentBorrowPolicy.class, ScopeType.SINGLETON);
        context.register("teacherPolicy", TeacherBorrowPolicy.class, ScopeType.SINGLETON);
        context.register("policyRouter", BorrowPolicyRouter.class, ScopeType.SINGLETON);
        context.register("publisher", RecordingBorrowEventPublisher.class, ScopeType.SINGLETON);
        context.register("borrowWorkflow", LibraryBorrowWorkflow.class, ScopeType.SINGLETON);
        context.register("libraryService", LibraryService.class, ScopeType.SINGLETON);
    }
}
