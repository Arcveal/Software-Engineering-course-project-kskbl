package edu.whu.library.notification;

/** 通知渠道明确报告发送失败。 */
public final class NotificationDeliveryException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public NotificationDeliveryException(String message) {
        super(message);
    }
}
