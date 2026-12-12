package edu.whu.minispring.aop;

import edu.whu.minispring.annotation.Monitored;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.function.Consumer;

public final class ProxyFactory {
    private final Consumer<String> trace;

    public ProxyFactory(Consumer<String> trace) {
        this.trace = trace;
    }

    public Object wrap(Object target) {
        Class<?> type = target.getClass();
        if (Arrays.stream(type.getMethods()).noneMatch(m -> m.isAnnotationPresent(Monitored.class))) {
            return target;
        }
        if (type.getInterfaces().length == 0) {
            throw new IllegalArgumentException(type.getName() + " 使用 @Monitored 需要业务接口");
        }
        return Proxy.newProxyInstance(type.getClassLoader(), type.getInterfaces(), (proxy, method, args) -> {
            Method implementation = type.getMethod(method.getName(), method.getParameterTypes());
            if (!implementation.isAnnotationPresent(Monitored.class)) {
                return invoke(target, implementation, args);
            }
            // 仅供首轮场地联调，2 号将此处替换为每次调用独立的拦截器链。
            trace.accept("log-enter");
            trace.accept("timer-start");
            long start = System.nanoTime();
            try {
                trace.accept("target");
                return invoke(target, implementation, args);
            } finally {
                long elapsed = System.nanoTime() - start;
                trace.accept("timer-end " + elapsed + " ns");
                trace.accept("log-exit");
            }
        });
    }

    private static Object invoke(Object target, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }
}
