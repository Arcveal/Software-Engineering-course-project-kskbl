package edu.whu.tests.library.support;

import edu.whu.library.Book;
import edu.whu.library.LibraryService;
import edu.whu.library.policy.BorrowPolicyRouter;
import edu.whu.library.policy.StudentBorrowPolicy;
import edu.whu.library.policy.TeacherBorrowPolicy;
import edu.whu.library.store.BookCatalog;
import edu.whu.library.store.BorrowRecordStore;
import edu.whu.library.workflow.LibraryBorrowWorkflow;

/** 业务单元测试用的真实对象图；不为测试改变生产代码的协作方式。 */
public final class LibraryFixture {
    public final BookCatalog catalog = new BookCatalog();
    public final BorrowRecordStore records = new BorrowRecordStore();
    public final RecordingBorrowEventPublisher publisher = new RecordingBorrowEventPublisher();
    public final BorrowPolicyRouter policies =
            new BorrowPolicyRouter(new StudentBorrowPolicy(), new TeacherBorrowPolicy());
    public final LibraryBorrowWorkflow workflow =
            new LibraryBorrowWorkflow(catalog, records, policies, publisher);
    public final LibraryService service = new LibraryService(workflow);

    public LibraryFixture book(String id) {
        catalog.add(new Book(id, "《" + id + "》"));
        return this;
    }

    public Book bookOf(String id) {
        return catalog.require(id);
    }

    public String stateOf(String id) {
        return catalog.require(id).stateName();
    }
}
