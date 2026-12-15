package edu.whu.tests.library.support;

import edu.whu.library.event.BorrowEventPublisher;
import edu.whu.library.event.BorrowSucceededEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 记录事件的测试替身：既能被直接 new 后注入，也能被容器按 Bean 构造，
 * 用来观察“借阅成功是否恰好发布一次事件”。
 */
public final class RecordingBorrowEventPublisher implements BorrowEventPublisher {
    private final List<BorrowSucceededEvent> events = new ArrayList<>();

    @Override
    public void publish(BorrowSucceededEvent event) {
        events.add(Objects.requireNonNull(event, "事件不能为空"));
    }

    public List<BorrowSucceededEvent> events() {
        return List.copyOf(events);
    }

    public int count() {
        return events.size();
    }

    public void clear() {
        events.clear();
    }
}
