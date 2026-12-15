package edu.whu.tests.library;

import edu.whu.library.BorrowRecord;
import edu.whu.library.BorrowRejectedException;
import edu.whu.library.BorrowRequest;
import edu.whu.library.BorrowerType;
import edu.whu.library.ReturnRejectedException;
import edu.whu.tests.library.support.LibraryFixture;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** T15 与 B01—B05：借期、状态转换与失败不变。 */
class LibraryRulesTest {

    @Test
    void t15_l01_studentBorrowsFourteenDays() {
        var fixture = new LibraryFixture().book("B-1");
        BorrowRecord record = fixture.service.borrow(new BorrowRequest("S-1", BorrowerType.STUDENT, "B-1"));

        assertEquals("S-1", record.borrowerId());
        assertEquals("B-1", record.bookId());
        assertEquals(14, record.days());
        assertEquals("BORROWED", fixture.stateOf("B-1"));
        assertEquals(1, fixture.records.count());
        assertEquals(1, fixture.publisher.count());
        assertEquals(record, fixture.publisher.events().get(0).record());
    }

    @Test
    void t15_l02_teacherBorrowsThirtyDays() {
        var fixture = new LibraryFixture().book("B-2");
        BorrowRecord record = fixture.service.borrow(new BorrowRequest("T-1", BorrowerType.TEACHER, "B-2"));

        assertEquals(30, record.days());
        assertEquals("BORROWED", fixture.stateOf("B-2"));
        assertEquals(1, fixture.records.count());
        assertEquals(1, fixture.publisher.count());
    }

    @Test
    void l03_borrowingBorrowedBookIsRejectedWithoutSideEffects() {
        var fixture = new LibraryFixture().book("B-3");
        fixture.service.borrow(new BorrowRequest("S-1", BorrowerType.STUDENT, "B-3"));

        assertInvariant(fixture, "B-3", 1, 1, () ->
                fixture.service.borrow(new BorrowRequest("S-2", BorrowerType.STUDENT, "B-3")));
    }

    @Test
    void l04_borrowingUnderMaintenanceBookIsRejectedWithoutSideEffects() {
        var fixture = new LibraryFixture().book("B-4");
        fixture.bookOf("B-4").markMaintenance();
        assertEquals("MAINTENANCE", fixture.stateOf("B-4"));

        assertInvariant(fixture, "B-4", 0, 0, () ->
                fixture.service.borrow(new BorrowRequest("S-1", BorrowerType.STUDENT, "B-4")));
    }

    @Test
    void l05_returnRestoresAvailableAndBookCanBeBorrowedAgain() {
        var fixture = new LibraryFixture().book("B-5");
        var request = new BorrowRequest("S-1", BorrowerType.STUDENT, "B-5");
        fixture.service.borrow(request);
        fixture.publisher.clear();

        fixture.service.returnBook("B-5");

        assertEquals("AVAILABLE", fixture.stateOf("B-5"));
        assertEquals(0, fixture.publisher.count(), "归还不应发布借阅成功事件");
        assertEquals(1, fixture.records.count(), "归还只改状态，不删除历史记录");

        BorrowRecord again = fixture.service.borrow(request);
        assertEquals(14, again.days());
        assertEquals("BORROWED", fixture.stateOf("B-5"));
        assertEquals(2, fixture.records.count());
        assertEquals(1, fixture.publisher.count());
    }

    @Test
    void b05_onlyBorrowedBookCanBeReturned() {
        var fixture = new LibraryFixture().book("B-6");
        assertInvariant(fixture, "B-6", 0, 0, () -> fixture.service.returnBook("B-6"));

        fixture.bookOf("B-6").markMaintenance();
        assertInvariant(fixture, "B-6", 0, 0, () -> fixture.service.returnBook("B-6"));
    }

    @Test
    void b03_recordCarriesBorrowerBookAndDays() {
        var fixture = new LibraryFixture().book("B-7");
        BorrowRecord record = fixture.service.borrow(new BorrowRequest("S-7", BorrowerType.TEACHER, "B-7"));

        assertEquals("S-7", record.borrowerId());
        assertEquals("B-7", record.bookId());
        assertEquals(30, record.days());
        assertEquals(record, fixture.records.records().get(0));
        assertEquals(record, fixture.publisher.events().get(0).record(), "事件携带同一条记录");
    }

    @Test
    void missingBookIsReportedInsteadOfSilentlyCreated() {
        var fixture = new LibraryFixture();

        assertThrows(edu.whu.library.BookNotFoundException.class,
                () -> fixture.service.borrow(new BorrowRequest("S-1", BorrowerType.STUDENT, "NONE")));
        assertEquals(0, fixture.records.count());
        assertEquals(0, fixture.publisher.count());
    }

    private static void assertInvariant(LibraryFixture fixture,
                                        String bookId,
                                        int expectedRecords,
                                        int expectedEvents,
                                        Runnable rejectedCall) {
        String stateBefore = fixture.stateOf(bookId);
        int recordsBefore = fixture.records.count();
        int eventsBefore = fixture.publisher.count();
        assertEquals(expectedRecords, recordsBefore);
        assertEquals(expectedEvents, eventsBefore);

        assertThrows(RuntimeException.class, rejectedCall::run);

        assertEquals(stateBefore, fixture.stateOf(bookId), "失败操作不得改变图书状态");
        assertEquals(recordsBefore, fixture.records.count(), "失败操作不得追加借阅记录");
        assertEquals(eventsBefore, fixture.publisher.count(), "失败操作不得发布成功事件");
    }
}
