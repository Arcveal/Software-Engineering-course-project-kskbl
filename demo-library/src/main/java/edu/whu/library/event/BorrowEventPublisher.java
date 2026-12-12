package edu.whu.library.event;

public interface BorrowEventPublisher {
    void publish(BorrowSucceededEvent event);
}
