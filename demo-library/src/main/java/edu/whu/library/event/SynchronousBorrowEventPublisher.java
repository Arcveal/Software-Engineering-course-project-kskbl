package edu.whu.library.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 同步事件发布器：发布时按注册顺序调用全部监听器。
 *
 * <p>某个监听器抛出运行时异常时，其余监听器仍会收到当前事件；全部调用结束后再抛出
 * 最先发生的异常，其余异常作为 suppressed 异常保留。</p>
 */
public final class SynchronousBorrowEventPublisher implements BorrowEventPublisher {
    private final List<BorrowSucceededListener> listeners = new ArrayList<>();

    public SynchronousBorrowEventPublisher() {}

    public void addListener(BorrowSucceededListener listener) {
        BorrowSucceededListener required =
                Objects.requireNonNull(listener, "监听器不能为空");
        if (!listeners.contains(required)) {
            listeners.add(required);
        }
    }

    @Override
    public void publish(BorrowSucceededEvent event) {
        Objects.requireNonNull(event, "借阅成功事件不能为空");

        RuntimeException firstFailure = null;
        for (BorrowSucceededListener listener : List.copyOf(listeners)) {
            try {
                listener.onBorrowSucceeded(event);
            } catch (RuntimeException failure) {
                if (firstFailure == null) {
                    firstFailure = failure;
                } else {
                    firstFailure.addSuppressed(failure);
                }
            }
        }
        if (firstFailure != null) {
            throw firstFailure;
        }
    }
}
