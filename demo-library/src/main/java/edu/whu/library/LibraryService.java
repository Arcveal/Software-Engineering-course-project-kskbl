package edu.whu.library;

import edu.whu.library.workflow.AbstractBorrowWorkflow;
import edu.whu.minispring.annotation.Monitored;
import java.util.Objects;

/** 对外门面：只做委托，借阅方法经容器代理获得日志与耗时增强。 */
public final class LibraryService implements LibraryOperations {
    private final AbstractBorrowWorkflow workflow;

    public LibraryService(AbstractBorrowWorkflow workflow) {
        this.workflow = Objects.requireNonNull(workflow, "借还流程不能为空");
    }

    @Override
    @Monitored
    public BorrowRecord borrow(BorrowRequest request) {
        return workflow.borrow(request);
    }

    @Override
    public void returnBook(String bookId) {
        workflow.returnBook(bookId);
    }
}
