package edu.whu.library;

import static edu.whu.minispring.ScopeType.SINGLETON;

import edu.whu.library.config.LibraryEventConfiguration;
import edu.whu.library.config.LibraryEventConfiguration.Channel;
import edu.whu.library.event.BorrowAuditListener;
import edu.whu.library.notification.BorrowerRecipientDirectory;
import edu.whu.library.notification.LegacySmsClient;
import edu.whu.library.notification.RecordingNoticeSender;
import edu.whu.library.policy.BorrowPolicyRouter;
import edu.whu.library.policy.StudentBorrowPolicy;
import edu.whu.library.policy.TeacherBorrowPolicy;
import edu.whu.library.store.BookCatalog;
import edu.whu.library.store.BorrowRecordStore;
import edu.whu.library.workflow.LibraryBorrowWorkflow;
import edu.whu.minispring.MiniApplicationContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 图书借阅与5号事件通知模块的统一装配、演示入口。 */
public final class LibraryDemo {
    private static final String STUDENT_ID = "S-001";
    private static final String BOOK_ID = "B-001";
    private static final String EMAIL_ADDRESS = "s001@example.edu";
    private static final String PHONE_NUMBER = "13800000001";

    private LibraryDemo() {}

    /**
     * 在 NEW 状态注册完整图书业务和所选通知渠道。
     *
     * <p>切换邮件与短信只改变 channel，借阅服务、工作流、发布器和监听器不变。</p>
     */
    public static void registerBeans(MiniApplicationContext context, Channel channel) {
        Objects.requireNonNull(context, "应用上下文不能为空");
        Objects.requireNonNull(channel, "通知渠道不能为空");

        context.register("bookCatalog", BookCatalog.class, SINGLETON);
        context.register("borrowRecords", BorrowRecordStore.class, SINGLETON);
        context.register("studentPolicy", StudentBorrowPolicy.class, SINGLETON);
        context.register("teacherPolicy", TeacherBorrowPolicy.class, SINGLETON);
        context.register("policyRouter", BorrowPolicyRouter.class, SINGLETON);
        context.register("borrowWorkflow", LibraryBorrowWorkflow.class, SINGLETON);
        context.register("libraryService", LibraryService.class, SINGLETON);
        LibraryEventConfiguration.register(context, channel);
    }

    /** 启动容器并配置完收件人后调用，接入两个事件监听器。 */
    public static void attachEventListeners(MiniApplicationContext context) {
        LibraryEventConfiguration.attachListeners(context);
    }

    public static void main(String[] args) {
        runDemo(Channel.EMAIL);
        runDemo(Channel.SMS);
    }

    private static void runDemo(Channel channel) {
        List<String> trace = new ArrayList<>();
        try (MiniApplicationContext context = new MiniApplicationContext(trace::add)) {
            registerBeans(context, channel);
            context.start();

            context.getBean(BookCatalog.class)
                    .add(new Book(BOOK_ID, "《数据结构》"));
            BorrowerRecipientDirectory recipients =
                    context.getBean(BorrowerRecipientDirectory.class);
            if (channel == Channel.EMAIL) {
                recipients.register(STUDENT_ID, EMAIL_ADDRESS);
            } else {
                recipients.register(STUDENT_ID, PHONE_NUMBER);
            }
            attachEventListeners(context);

            LibraryOperations service = context.getBean(LibraryOperations.class);
            BorrowRecord record = service.borrow(
                    new BorrowRequest(STUDENT_ID, BorrowerType.STUDENT, BOOK_ID));

            System.out.println("=== " + channel + " 通知演示 ===");
            System.out.println("借阅记录 " + record);
            System.out.println("图书状态 "
                    + context.getBean(BookCatalog.class).require(BOOK_ID).stateName());
            if (channel == Channel.EMAIL) {
                System.out.println("模拟邮件 "
                        + context.getBean(RecordingNoticeSender.class).notices());
            } else {
                System.out.println("短信调用 "
                        + context.getBean(LegacySmsClient.class).calls());
            }
            System.out.println("审计事件数 "
                    + context.getBean(BorrowAuditListener.class).count());
            System.out.println("调用轨迹 " + trace);
        }
    }
}
