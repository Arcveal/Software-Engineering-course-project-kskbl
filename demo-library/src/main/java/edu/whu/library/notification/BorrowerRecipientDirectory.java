package edu.whu.library.notification;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 通知侧的借阅者收件人目录。
 *
 * <p>电话号码或邮箱属于通知渠道信息，不放入 BorrowRequest 或 BorrowRecord。</p>
 */
public final class BorrowerRecipientDirectory {
    private final Map<String, String> recipients = new LinkedHashMap<>();

    public BorrowerRecipientDirectory() {}

    public BorrowerRecipientDirectory register(String borrowerId, String recipient) {
        String id = requireText(borrowerId, "借阅者编号");
        String target = requireText(recipient, "通知收件人");
        if (recipients.putIfAbsent(id, target) != null) {
            throw new IllegalArgumentException("借阅者收件人重复配置：" + id);
        }
        return this;
    }

    public String require(String borrowerId) {
        String id = requireText(borrowerId, "借阅者编号");
        String recipient = recipients.get(id);
        if (recipient == null) {
            throw new IllegalArgumentException("未配置借阅者 " + id + " 的通知收件人");
        }
        return recipient;
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + "不能为空");
        }
        return value.trim();
    }
}
