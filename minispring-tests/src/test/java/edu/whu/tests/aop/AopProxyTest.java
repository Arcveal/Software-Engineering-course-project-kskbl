package edu.whu.tests.aop;

import edu.whu.minispring.MiniApplicationContext;
import edu.whu.minispring.annotation.Monitored;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static edu.whu.minispring.ScopeType.SINGLETON;
import static org.junit.jupiter.api.Assertions.*;

/** T09—T11：拦截器链轨迹、异常路径、代理注入与按实现类取回。 */
class AopProxyTest {

    public interface Gadget {
        String work(String input);
        int calls();
    }

    public static class MonitoredGadget implements Gadget {
        static int executions;
        private int calls;

        @Override
        @Monitored
        public String work(String input) {
            executions++;
            calls++;
            return "done:" + input;
        }

        @Override
        public int calls() {
            return calls;
        }
    }

    public static final RuntimeException BOOM = new IllegalStateException("目标失败");

    public static class FailingGadget implements Gadget {
        @Override
        @Monitored
        public String work(String input) {
            throw BOOM;
        }

        @Override
        public int calls() {
            return 0;
        }
    }

    public record Holder(Gadget gadget) {}

    @Test
    void t09_traceOrderAndTargetRunsOncePerCall() {
        List<String> trace = new ArrayList<>();
        try (var context = new MiniApplicationContext(trace::add)) {
            context.register("gadget", MonitoredGadget.class, SINGLETON);
            context.start();
            MonitoredGadget.executions = 0;
            Gadget gadget = context.getBean(Gadget.class);

            assertEquals("done:A", gadget.work("A"));
            assertTrace(trace);
            assertEquals(1, MonitoredGadget.executions, "目标只执行一次");
            assertEquals(1, gadget.calls(), "calls 方法直接转发");

            trace.clear();
            assertEquals("done:B", gadget.work("B"));
            assertTrace(trace);
            assertEquals(2, MonitoredGadget.executions, "第二次调用重建调用上下文");
        }
    }

    @Test
    void t09_unmonitoredMethodIsNotEnhanced() {
        List<String> trace = new ArrayList<>();
        try (var context = new MiniApplicationContext(trace::add)) {
            context.register("gadget", MonitoredGadget.class, SINGLETON);
            context.start();
            Gadget gadget = context.getBean(Gadget.class);

            gadget.calls();
            assertTrue(trace.isEmpty(), "未标注 @Monitored 的方法不产生轨迹");
        }
    }

    @Test
    void t10_targetExceptionPropagatesAfterBothFinallyBlocks() {
        List<String> trace = new ArrayList<>();
        try (var context = new MiniApplicationContext(trace::add)) {
            context.register("gadget", FailingGadget.class, SINGLETON);
            context.start();
            Gadget gadget = context.getBean(Gadget.class);

            var error = assertThrows(IllegalStateException.class, () -> gadget.work("X"));
            assertSame(BOOM, error, "目标异常原样传播，不被包装");
            assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"),
                    trace.stream().map(event -> event.split(" ")[0]).toList(),
                    "计时与日志两层 finally 均执行");
            assertTrue(trace.get(3).matches("timer-end [0-9]+ ns"));
        }
    }

    @Test
    void t11_proxyInjectedIntoAnotherBeanStaysEnhanced() {
        List<String> trace = new ArrayList<>();
        try (var context = new MiniApplicationContext(trace::add)) {
            context.register("gadget", MonitoredGadget.class, SINGLETON);
            context.register("holder", Holder.class, SINGLETON);
            context.start();
            MonitoredGadget.executions = 0;

            Holder holder = context.getBean(Holder.class);
            assertTrue(Proxy.isProxyClass(holder.gadget().getClass()), "注入的是接口代理");
            assertEquals("done:C", holder.gadget().work("C"));
            assertTrace(trace);
            assertEquals(1, MonitoredGadget.executions);
        }
    }

    @Test
    void t11_lookupByImplementationClassFailsExplicitly() {
        try (var context = new MiniApplicationContext(event -> { })) {
            context.register("gadget", MonitoredGadget.class, SINGLETON);
            context.start();

            var error = assertThrows(IllegalArgumentException.class,
                    () -> context.getBean(MonitoredGadget.class));
            assertTrue(error.getMessage().contains("已被代理"), "必须提示按业务接口获取：" + error.getMessage());
        }
    }

    public static class BareGadget {
        @Monitored
        public String work() {
            return "bare";
        }
    }

    @Test
    void monitoredClassWithoutInterfaceIsRejectedAtCreation() {
        try (var context = new MiniApplicationContext(event -> { })) {
            context.register("bare", BareGadget.class, SINGLETON);
            context.start();

            var error = assertThrows(IllegalArgumentException.class, () -> context.getBean("bare"));
            assertTrue(error.getMessage().contains("需要业务接口"), error.getMessage());
        }
    }

    private static void assertTrace(List<String> trace) {
        assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"),
                trace.stream().map(event -> event.split(" ")[0]).toList());
        assertTrue(trace.get(3).matches("timer-end [0-9]+ ns"));
        assertEquals(1, trace.stream().filter("target"::equals).count(), "目标只执行一次");
    }
}