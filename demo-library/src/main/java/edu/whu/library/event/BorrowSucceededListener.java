package edu.whu.library.event;

/** 接收一次借阅成功事件的监听器。 */
@FunctionalInterface
public interface BorrowSucceededListener {
    void onBorrowSucceeded(BorrowSucceededEvent event);
}
