package edu.whu.tests.aop;

import edu.whu.minispring.BeanAccessStats;
import edu.whu.minispring.BeanFactory;
import edu.whu.minispring.MetricsBeanFactory;
import edu.whu.minispring.MiniApplicationContext;
import edu.whu.minispring.ScopeType;
import edu.whu.venue.VenueDemo;
import edu.whu.venue.VenueOperations;
import edu.whu.venue.VenueStore;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** T12—T13：统计装饰器的计数口径与装饰前后的作用域、代理语义。 */
class BeanMetricsTest {

    private static final class StubFactory implements BeanFactory {
        private final Object bean;
        private final RuntimeException failure;
        private final int failingCall;
        private int calls;

        StubFactory(Object bean, RuntimeException failure, int failingCall) {
            this.bean = bean;
            this.failure = failure;
            this.failingCall = failingCall;
        }

        @Override
        public Object getBean(String name) {
            return next();
        }

        @Override
        public <T> T getBean(Class<T> type) {
            return type.cast(next());
        }

        private Object next() {
            calls++;
            if (calls == failingCall) {
                throw failure;
            }
            return bean;
        }
    }

    @Test
    void t12_countsBothEntriesAndRethrowsFailure() {
        var failure = new IllegalArgumentException("缺少 Bean absent");
        var stub = new StubFactory("bean", failure, 3);
        var metrics = new MetricsBeanFactory(stub);

        assertSame("bean", metrics.getBean("bean"));
        assertSame("bean", metrics.getBean(String.class));
        var error = assertThrows(IllegalArgumentException.class, () -> metrics.getBean("absent"));
        assertSame(failure, error, "异常不被装饰器吞掉或包装");
        assertEquals(new BeanAccessStats(3, 2, 1), metrics.snapshot());
        assertEquals(3, stub.calls, "每个入口恰好计数一次");
    }

    @Test
    void t13_internalLookupsRegistrationAndLifecycleAreNotCounted() {
        try (var context = new MiniApplicationContext(event -> { })) {
            VenueDemo.registerBeans(context);
            context.start();
            assertEquals(new BeanAccessStats(0, 0, 0), context.getBeanAccessStats(), "注册与启动不计数");

            var service = context.getBean(VenueOperations.class);
            assertEquals(1, context.getBeanAccessStats().totalRequests(), "构造注入的依赖不计入外部访问");
            service.reserve("A-801", "教学楼 201", "小林");
            assertEquals(new BeanAccessStats(1, 1, 0), context.getBeanAccessStats(), "业务调用不影响统计");

            context.getBeanAccessStats();
            assertEquals(1, context.getBeanAccessStats().totalRequests(), "读取快照不计数");

            context.close();
            assertEquals(new BeanAccessStats(1, 1, 0), context.getBeanAccessStats(), "关闭本身不计数");
            assertThrows(IllegalStateException.class, () -> context.getBean("venueService"), "关闭后拒绝取 Bean");
            assertEquals(new BeanAccessStats(2, 1, 1), context.getBeanAccessStats(), "关闭后的显式查询计一次失败");
        }
    }

    @Test
    void t13_decoratedFactoryKeepsScopeAndProxySemantics() {
        List<String> trace = new ArrayList<>();
        try (var context = new MiniApplicationContext(trace::add)) {
            VenueDemo.registerBeans(context);
            context.register("prototypeGadget", PrototypeGadget.class, ScopeType.PROTOTYPE);
            context.start();

            VenueOperations first = context.getBean(VenueOperations.class);
            assertSame(first, context.getBean(VenueOperations.class), "单例返回同一代理");
            assertTrue(Proxy.isProxyClass(first.getClass()), "@Monitored 服务被增强");
            assertEquals("场地已登记:A-801:教学楼 201", first.reserve("A-801", "教学楼 201", "小林"));
            assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"),
                    trace.stream().map(event -> event.split(" ")[0]).toList(), "代理仍按原轨迹执行");

            VenueStore store = context.getBean(VenueStore.class);
            assertFalse(Proxy.isProxyClass(store.getClass()), "未标注的 Bean 不被代理");

            assertNotSame(context.getBean(PrototypeGadget.class), context.getBean(PrototypeGadget.class),
                    "原型每次取新对象");
            assertEquals(new BeanAccessStats(5, 5, 0), context.getBeanAccessStats(), "五次外部查询恰好计数五次");
        }
    }

    public static class PrototypeGadget {}
}
