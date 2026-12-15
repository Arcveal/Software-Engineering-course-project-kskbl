package edu.whu.library.config;

import static edu.whu.minispring.ScopeType.SINGLETON;

import edu.whu.library.event.BorrowAuditListener;
import edu.whu.library.event.BorrowNotificationListener;
import edu.whu.library.event.SynchronousBorrowEventPublisher;
import edu.whu.library.notification.BorrowerRecipientDirectory;
import edu.whu.library.notification.LegacySmsClient;
import edu.whu.library.notification.RecordingNoticeSender;
import edu.whu.library.notification.SmsNoticeAdapter;
import edu.whu.minispring.MiniApplicationContext;
import java.util.Objects;

/**
 * 5号模块的容器装配入口。
 *
 * <p>每个容器只注册一种 NoticeSender。切换邮件和短信只需要改变
 * {@link Channel}，借阅流程、事件发布器和监听器保持不变。</p>
 */
public final class LibraryEventConfiguration {
    public enum Channel {
        EMAIL,
        SMS
    }

    private LibraryEventConfiguration() {}

    public static void register(MiniApplicationContext context, Channel channel) {
        Objects.requireNonNull(context, "应用上下文不能为空");
        Objects.requireNonNull(channel, "通知渠道不能为空");

        context.register(
                "recipientDirectory", BorrowerRecipientDirectory.class, SINGLETON);
        if (channel == Channel.EMAIL) {
            context.register(
                    "noticeSender", RecordingNoticeSender.class, SINGLETON);
        } else {
            context.register("smsClient", LegacySmsClient.class, SINGLETON);
            context.register("noticeSender", SmsNoticeAdapter.class, SINGLETON);
        }
        context.register(
                "notificationListener", BorrowNotificationListener.class, SINGLETON);
        context.register("auditListener", BorrowAuditListener.class, SINGLETON);
        context.register(
                "eventPublisher", SynchronousBorrowEventPublisher.class, SINGLETON);
    }

    /**
     * 启动容器后调用一次，把两个监听器注册到同步发布器。
     *
     * <p>重复调用是安全的；发布器不会重复登记同一个监听器实例。</p>
     */
    public static void attachListeners(MiniApplicationContext context) {
        Objects.requireNonNull(context, "应用上下文不能为空");
        SynchronousBorrowEventPublisher publisher =
                context.getBean(SynchronousBorrowEventPublisher.class);
        publisher.addListener(context.getBean(BorrowNotificationListener.class));
        publisher.addListener(context.getBean(BorrowAuditListener.class));
    }
}
