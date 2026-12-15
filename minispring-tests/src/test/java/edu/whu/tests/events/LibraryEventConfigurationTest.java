package edu.whu.tests.events;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.whu.library.BorrowRecord;
import edu.whu.library.config.LibraryEventConfiguration;
import edu.whu.library.config.LibraryEventConfiguration.Channel;
import edu.whu.library.event.BorrowAuditListener;
import edu.whu.library.event.BorrowSucceededEvent;
import edu.whu.library.event.SynchronousBorrowEventPublisher;
import edu.whu.library.notification.BorrowerRecipientDirectory;
import edu.whu.library.notification.LegacySmsClient;
import edu.whu.library.notification.RecordingNoticeSender;
import edu.whu.minispring.MiniApplicationContext;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 用真实容器验证5号模块的邮件、短信两套装配。 */
class LibraryEventConfigurationTest {

    @Test
    void emailChannelIsWiredThroughTheContainer() {
        BorrowSucceededEvent event =
                new BorrowSucceededEvent(new BorrowRecord("S-001", "B-001", 14));

        try (MiniApplicationContext context = new MiniApplicationContext(message -> { })) {
            LibraryEventConfiguration.register(context, Channel.EMAIL);
            context.start();
            context.getBean(BorrowerRecipientDirectory.class)
                    .register("S-001", "s001@example.edu");

            LibraryEventConfiguration.attachListeners(context);
            LibraryEventConfiguration.attachListeners(context);
            context.getBean(SynchronousBorrowEventPublisher.class).publish(event);

            assertEquals(
                    List.of(new RecordingNoticeSender.Notice(
                            "s001@example.edu",
                            "借阅成功:借阅者=S-001,图书=B-001,借期=14天")),
                    context.getBean(RecordingNoticeSender.class).notices());
            assertEquals(
                    List.of(event),
                    context.getBean(BorrowAuditListener.class).events());
        }
    }

    @Test
    void smsChannelIsWiredThroughTheContainerWithoutChangingEventFlow() {
        BorrowSucceededEvent event =
                new BorrowSucceededEvent(new BorrowRecord("S-002", "B-002", 30));

        try (MiniApplicationContext context = new MiniApplicationContext(message -> { })) {
            LibraryEventConfiguration.register(context, Channel.SMS);
            context.start();
            context.getBean(BorrowerRecipientDirectory.class)
                    .register("S-002", "13900000002");

            LibraryEventConfiguration.attachListeners(context);
            context.getBean(SynchronousBorrowEventPublisher.class).publish(event);

            assertEquals(
                    List.of(new LegacySmsClient.SmsCall(
                            "13900000002",
                            "借阅成功:借阅者=S-002,图书=B-002,借期=30天")),
                    context.getBean(LegacySmsClient.class).calls());
            assertEquals(
                    List.of(event),
                    context.getBean(BorrowAuditListener.class).events());
        }
    }
}
