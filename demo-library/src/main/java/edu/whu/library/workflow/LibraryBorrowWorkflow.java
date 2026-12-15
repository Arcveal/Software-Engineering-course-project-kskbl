package edu.whu.library.workflow;

import edu.whu.library.Book;
import edu.whu.library.BorrowRecord;
import edu.whu.library.BorrowRejectedException;
import edu.whu.library.BorrowRequest;
import edu.whu.library.ReturnRejectedException;
import edu.whu.library.event.BorrowEventPublisher;
import edu.whu.library.event.BorrowSucceededEvent;
import edu.whu.library.policy.BorrowPolicyRouter;
import edu.whu.library.store.BookCatalog;
import edu.whu.library.store.BorrowRecordStore;
import java.util.Objects;

/** 图书借阅的具体步骤：状态校验、按身份取借期、追加记录、同步发布成功事件。 */
public final class LibraryBorrowWorkflow extends AbstractBorrowWorkflow {
    private final BookCatalog catalog;
    private final BorrowRecordStore records;
    private final BorrowPolicyRouter policies;
    private final BorrowEventPublisher publisher;

    public LibraryBorrowWorkflow(BookCatalog catalog,
                                 BorrowRecordStore records,
                                 BorrowPolicyRouter policies,
                                 BorrowEventPublisher publisher) {
        this.catalog = Objects.requireNonNull(catalog);
        this.records = Objects.requireNonNull(records);
        this.policies = Objects.requireNonNull(policies);
        this.publisher = Objects.requireNonNull(publisher);
    }

    @Override
    protected Book loadBook(String bookId) {
        return catalog.require(bookId);
    }

    @Override
    protected void ensureBorrowable(Book book) {
        if (!book.isAvailable()) {
            throw new BorrowRejectedException("图书 " + book.id() + " 当前为 " + book.stateName() + "，不允许借阅");
        }
    }

    @Override
    protected int borrowDays(BorrowRequest request) {
        return policies.daysFor(request.type());
    }

    @Override
    protected BorrowRecord appendRecord(BorrowRequest request, Book book, int days) {
        return records.append(new BorrowRecord(request.borrowerId(), book.id(), days));
    }

    @Override
    protected void afterBorrow(BorrowRecord record) {
        publisher.publish(new BorrowSucceededEvent(record));
    }

    @Override
    protected void ensureReturnable(Book book) {
        if (!book.isBorrowed()) {
            throw new ReturnRejectedException("图书 " + book.id() + " 当前为 " + book.stateName() + "，不允许归还");
        }
    }

    @Override
    protected void afterReturn(Book book) {
        // 归还不发布借阅成功事件；后续如需归还审计，可在此处接入新的发布器。
    }
}
