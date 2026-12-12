package edu.whu.library;

/** 图书当前状态不允许借阅；抛出前不得修改状态、追加记录或发布事件。 */
public final class BorrowRejectedException extends IllegalStateException {
    public BorrowRejectedException(String message) {
        super(message);
    }
}
