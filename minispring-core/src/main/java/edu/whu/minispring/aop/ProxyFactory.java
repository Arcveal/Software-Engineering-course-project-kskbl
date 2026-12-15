package edu.whu.minispring.aop;

import edu.whu.minispring.annotation.Monitored;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 只为标注了 @Monitored 的实现方法生成 JDK 接口代理。
 * 被增强的方法每次调用都新建调用上下文和拦截器链，未标注的方法直接转发。
 */
public final class ProxyFactory {
    private final Consumer<String> trace;

    public ProxyFactory(Consumer<String> trace) {
        this.trace = Objects.requireNonNull(trace);
    }

    public Object wrap(Object target) {
        Class<?> type = target.getClass();
        if (Arrays.stream(type.getMethods()).noneMatch(method -> method.isAnnotationPresent(Monitored.class))) {
            return target;
        }
        Class<?>[] interfaces = type.getInterfaces();
        if (interfaces.length == 0) {
            throw new IllegalArgumentException(type.getName() + " 使用 @Monitored 需要业务接口");
        }
        return Proxy.newProxyInstance(type.getClassLoader(), interfaces, (proxy, method, args) -> {
            Method implementation = type.getMethod(method.getName(), method.getParameterTypes());
            if (!implementation.isAnnotationPresent(Monitored.class)) {
                return invoke(target, implementation, args);
            }
            return new ReflectiveMethodInvocation(target, implementation, args, chain()).proceed();
        });
    }

    // 每次调用重新建链，拦截器不持有跨调用的进度或计时状态。
    private List<MethodInterceptor> chain() {
        return List.of(new LogInterceptor(trace),
                new TimerInterceptor(trace),
                new TargetInvocationInterceptor(trace));
    }

    private static Object invoke(Object target, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }
}