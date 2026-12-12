package edu.whu.library;

/** 图书当前状态不允许归还；抛出前不得修改状态、追加记录或发布事件。 */
public final class ReturnRejectedException extends IllegalStateException {
    public ReturnRejectedException(String message) {
        super(message);
    }
}
