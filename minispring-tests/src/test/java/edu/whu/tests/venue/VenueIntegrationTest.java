package edu.whu.tests.venue;

import edu.whu.minispring.MiniApplicationContext;
import edu.whu.venue.CampusNoticeSender;
import edu.whu.venue.EmailNoticeSender;
import edu.whu.venue.RecordingNoticeSender.Notice;
import edu.whu.venue.VenueDemo;
import edu.whu.venue.VenueOperations;
import edu.whu.venue.VenueStore;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VenueIntegrationTest {
    @Test
    void t14_v01_savesOnceAndEmailsTheExactReceipt() {
        List<String> trace = new ArrayList<>();
        try (var context = new MiniApplicationContext(trace::add)) {
            VenueDemo.registerBeans(context);
            context.start();
            var service = context.getBean(VenueOperations.class);
            assertEquals(0, service.getRegisteredCount());
            String receipt = service.reserve("A-801", "教学楼 201", "小林");
            assertEquals("场地已登记:A-801:教学楼 201", receipt);
            assertEquals(List.of("A-801:教学楼 201"), context.getBean(VenueStore.class).records());
            assertEquals(1, service.getRegisteredCount());
            assertEquals(List.of(new Notice("小林", receipt)), context.getBean(EmailNoticeSender.class).messages());
            assertTrue(context.getBean(CampusNoticeSender.class).messages().isEmpty());
            assertTrace(trace);
        }
    }

    @Test
    void v02_reusesProxyAndOnlyMonitorsReserve() {
        List<String> trace = new ArrayList<>();
        try (var context = new MiniApplicationContext(trace::add)) {
            VenueDemo.registerBeans(context);
            context.start();
            var service = context.getBean(VenueOperations.class);
            assertSame(service, context.getBean(VenueOperations.class));
            assertSame(service, context.getBean("venueService"));
            assertTrue(Proxy.isProxyClass(service.getClass()));
            service.reserve("A-801", "教学楼 201", "小林");
            assertTrace(trace);
            trace.clear();
            service.reserve("B-102", "教学楼 202", "小陈");
            assertTrace(trace);
            trace.clear();
            assertEquals(2, service.getRegisteredCount());
            assertTrue(trace.isEmpty());
        }
    }

    private static void assertTrace(List<String> trace) {
        assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"),
                trace.stream().map(event -> event.split(" ")[0]).toList());
        assertTrue(trace.get(3).matches("timer-end [0-9]+ ns"));
    }
}
