package edu.whu.library.event;

import edu.whu.library.BorrowRecord;
import edu.whu.library.notification.BorrowerRecipientDirectory;
import edu.whu.library.notification.NoticeSender;
import java.util.Objects;

/** 把借阅成功事件转换为一条发送给借阅者的通知。 */
public final class BorrowNotificationListener implements BorrowSucceededListener {
    private final NoticeSender sender;
    private final BorrowerRecipientDirectory recipients;

    public BorrowNotificationListener(NoticeSender sender,
                                      BorrowerRecipientDirectory recipients) {
        this.sender = Objects.requireNonNull(sender, "通知发送器不能为空");
        this.recipients = Objects.requireNonNull(recipients, "收件人目录不能为空");
    }

    @Override
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        BorrowRecord record = Objects.requireNonNull(event, "借阅成功事件不能为空").record();
        Objects.requireNonNull(record, "借阅记录不能为空");
        sender.send(recipients.require(record.borrowerId()), messageFor(record));
    }

    public static String messageFor(BorrowRecord record) {
        Objects.requireNonNull(record, "借阅记录不能为空");
        return "借阅成功:借阅者=" + record.borrowerId()
                + ",图书=" + record.bookId()
                + ",借期=" + record.days() + "天";
    }
}
