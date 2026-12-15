package edu.whu.library.notification;

import java.util.Objects;

/** 将系统内部的 NoticeSender 协议适配到不可修改的 LegacySmsClient。 */
public final class SmsNoticeAdapter implements NoticeSender {
    private final LegacySmsClient client;

    public SmsNoticeAdapter(LegacySmsClient client) {
        this.client = Objects.requireNonNull(client, "短信客户端不能为空");
    }

    @Override
    public void send(String recipient, String message) {
        boolean delivered = client.pushText(recipient, message);
        if (!delivered) {
            throw new NotificationDeliveryException(
                    "短信通知发送失败: recipient=" + recipient);
        }
    }
}
