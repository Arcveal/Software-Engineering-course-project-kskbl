package edu.whu.library.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 在内存中记录借阅成功事件的审计监听器。 */
public final class BorrowAuditListener implements BorrowSucceededListener {
    private final List<BorrowSucceededEvent> events = new ArrayList<>();

    public BorrowAuditListener() {}

    @Override
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        events.add(Objects.requireNonNull(event, "借阅成功事件不能为空"));
    }

    public List<BorrowSucceededEvent> events() {
        return List.copyOf(events);
    }

    public int count() {
        return events.size();
    }
}
