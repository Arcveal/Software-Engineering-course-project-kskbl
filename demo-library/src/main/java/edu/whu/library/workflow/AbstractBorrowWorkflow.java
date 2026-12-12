package edu.whu.library.workflow;

import edu.whu.library.Book;
import edu.whu.library.BorrowRecord;
import edu.whu.library.BorrowRequest;
import java.util.Objects;

/**
 * 借还流程模板：主流程的顺序固定且不可被子类改写，
 * 各步骤由子类实现。失败必须发生在任何写操作之前，保证状态与记录不变。
 */
public abstract class AbstractBorrowWorkflow {

    public final BorrowRecord borrow(BorrowRequest request) {
        Objects.requireNonNull(request, "借阅请求不能为空");
        Book book = loadBook(request.bookId());
        ensureBorrowable(book);
        int days = borrowDays(request);
        book.checkout();
        BorrowRecord record = appendRecord(request, book, days);
        afterBorrow(record);
        return record;
    }

    public final void returnBook(String bookId) {
        Book book = loadBook(bookId);
        ensureReturnable(book);
        book.restore();
        afterReturn(book);
    }

    protected abstract Book loadBook(String bookId);

    protected abstract void ensureBorrowable(Book book);

    protected abstract int borrowDays(BorrowRequest request);

    protected abstract BorrowRecord appendRecord(BorrowRequest request, Book book, int days);

    protected abstract void afterBorrow(BorrowRecord record);

    protected abstract void ensureReturnable(Book book);

    protected abstract void afterReturn(Book book);
}
