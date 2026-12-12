package edu.whu.library.notification;

public interface NoticeSender {
    void send(String recipient, String message);
}
