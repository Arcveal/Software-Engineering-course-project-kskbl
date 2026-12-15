package edu.whu.tests.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.whu.library.BorrowRecord;
import edu.whu.library.event.BorrowAuditListener;
import edu.whu.library.event.BorrowNotificationListener;
import edu.whu.library.event.BorrowSucceededEvent;
import edu.whu.library.event.SynchronousBorrowEventPublisher;
import edu.whu.library.notification.BorrowerRecipientDirectory;
import edu.whu.library.notification.LegacySmsClient;
import edu.whu.library.notification.NotificationDeliveryException;
import edu.whu.library.notification.RecordingNoticeSender;
import edu.whu.library.notification.SmsNoticeAdapter;
import java.util.List;
import org.junit.jupiter.api.Test;

/** T16、T17：手工事件下的同步分发、通知渠道切换和失败传播。 */
class BorrowEventListenerTest {

    @Test
    void t16_successfulEventReachesNotificationAndAuditListenersOnce() {
        BorrowRecord record = new BorrowRecord("S-001", "B-001", 14);
        BorrowSucceededEvent event = new BorrowSucceededEvent(record);
        BorrowerRecipientDirectory recipients = recipients();
        RecordingNoticeSender sender = new RecordingNoticeSender();
        BorrowAuditListener audit = new BorrowAuditListener();
        SynchronousBorrowEventPublisher publisher = new SynchronousBorrowEventPublisher();
        publisher.addListener(new BorrowNotificationListener(sender, recipients));
        publisher.addListener(audit);

        publisher.publish(event);

        assertEquals(
                List.of(new RecordingNoticeSender.Notice(
                        "13800000001",
                        "借阅成功:借阅者=S-001,图书=B-001,借期=14天")),
                sender.notices());
        assertEquals(1, audit.count());
        assertSame(event, audit.events().get(0));
    }

    @Test
    void t17_switchingToSmsChangesOnlyTheNoticeSenderAssembly() {
        BorrowRecord record = new BorrowRecord("S-002", "B-002", 30);
        BorrowSucceededEvent event = new BorrowSucceededEvent(record);
        LegacySmsClient smsClient = LegacySmsClient.returning(true);
        BorrowAuditListener audit = new BorrowAuditListener();
        SynchronousBorrowEventPublisher publisher = new SynchronousBorrowEventPublisher();
        publisher.addListener(new BorrowNotificationListener(
                new SmsNoticeAdapter(smsClient), recipients()));
        publisher.addListener(audit);

        publisher.publish(event);

        assertEquals(
                List.of(new LegacySmsClient.SmsCall(
                        "13900000002",
                        "借阅成功:借阅者=S-002,图书=B-002,借期=30天")),
                smsClient.calls());
        assertEquals(List.of(event), audit.events());
    }

    @Test
    void notificationFailureIsPropagatedAfterAllListenersReceiveTheEvent() {
        BorrowSucceededEvent event =
                new BorrowSucceededEvent(new BorrowRecord("S-003", "B-003", 14));
        BorrowAuditListener audit = new BorrowAuditListener();
        SynchronousBorrowEventPublisher publisher = new SynchronousBorrowEventPublisher();
        publisher.addListener(new BorrowNotificationListener(
                new SmsNoticeAdapter(LegacySmsClient.returning(false)), recipients()));
        publisher.addListener(audit);

        NotificationDeliveryException error = assertThrows(
                NotificationDeliveryException.class, () -> publisher.publish(event));

        assertTrue(error.getMessage().contains("短信通知发送失败"));
        assertEquals(1, audit.count());
        assertSame(event, audit.events().get(0));
    }

    @Test
    void noEventDoesNotTriggerEitherListener() {
        RecordingNoticeSender sender = new RecordingNoticeSender();
        BorrowAuditListener audit = new BorrowAuditListener();
        SynchronousBorrowEventPublisher publisher = new SynchronousBorrowEventPublisher();
        publisher.addListener(new BorrowNotificationListener(sender, recipients()));
        publisher.addListener(audit);

        assertTrue(sender.notices().isEmpty());
        assertEquals(0, audit.count());
    }

    @Test
    void registeringSameListenerTwiceDoesNotDuplicateDelivery() {
        BorrowAuditListener audit = new BorrowAuditListener();
        SynchronousBorrowEventPublisher publisher = new SynchronousBorrowEventPublisher();
        publisher.addListener(audit);
        publisher.addListener(audit);

        publisher.publish(
                new BorrowSucceededEvent(new BorrowRecord("S-001", "B-001", 14)));

        assertEquals(1, audit.count());
    }

    private static BorrowerRecipientDirectory recipients() {
        return new BorrowerRecipientDirectory()
                .register("S-001", "13800000001")
                .register("S-002", "13900000002")
                .register("S-003", "13700000003");
    }
}
