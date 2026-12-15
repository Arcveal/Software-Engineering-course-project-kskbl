package edu.whu.library.notification;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 在内存中记录通知内容的模拟邮件发送器。 */
public final class RecordingNoticeSender implements NoticeSender {
    public record Notice(String recipient, String message) {}

    private final List<Notice> notices = new ArrayList<>();

    public RecordingNoticeSender() {}

    @Override
    public void send(String recipient, String message) {
        notices.add(new Notice(
                Objects.requireNonNull(recipient, "收件人不能为空"),
                Objects.requireNonNull(message, "通知内容不能为空")));
    }

    public List<Notice> notices() {
        return List.copyOf(notices);
    }
}
