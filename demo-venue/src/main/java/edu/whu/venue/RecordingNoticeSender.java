package edu.whu.venue;

import java.util.ArrayList;
import java.util.List;

public abstract class RecordingNoticeSender implements NoticeSender {
    public record Notice(String recipient, String message) {}

    private final List<Notice> sent = new ArrayList<>();

    @Override
    public void send(String recipient, String message) {
        sent.add(new Notice(recipient, message));
    }

    public List<Notice> messages() {
        return List.copyOf(sent);
    }
}
