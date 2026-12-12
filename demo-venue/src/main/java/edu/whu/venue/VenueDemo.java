package edu.whu.venue;

import edu.whu.minispring.MiniApplicationContext;
import static edu.whu.minispring.ScopeType.SINGLETON;

public final class VenueDemo {
    private VenueDemo() {}

    public static void registerBeans(MiniApplicationContext context) {
        context.register("venueStore", VenueStore.class, SINGLETON);
        context.register("campusNotice", CampusNoticeSender.class, SINGLETON);
        context.register("emailNotice", EmailNoticeSender.class, SINGLETON);
        context.register("venueService", VenueService.class, SINGLETON);
    }

    public static void main(String[] args) {
        try (var context = new MiniApplicationContext()) {
            registerBeans(context);
            context.start();
            VenueOperations service = context.getBean(VenueOperations.class);
            System.out.println(service.reserve("A-801", "教学楼 201", "小林"));
            System.out.println("登记总数 " + service.getRegisteredCount());
            System.out.println("模拟邮件 " + context.getBean(EmailNoticeSender.class).messages());
            System.out.println("访问统计 " + context.getBeanAccessStats());
        }
    }
}
