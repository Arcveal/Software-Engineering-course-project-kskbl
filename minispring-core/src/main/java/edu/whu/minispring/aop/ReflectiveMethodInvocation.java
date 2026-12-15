package edu.whu.minispring.aop;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;

/**
 * 一次被拦截调用的执行上下文：按顺序放行拦截器，走到链尾时反射调用目标方法。
 * 每次业务调用都新建实例，index 从 0 开始，调用路径不会跨请求累积。
 */
public final class ReflectiveMethodInvocation implements MethodInvocation {
    private final Object target;
    private final Method method;
    private final Object[] arguments;
    private final List<MethodInterceptor> interceptors;
    private int index;

    public ReflectiveMethodInvocation(Object target,
                                      Method method,
                                      Object[] arguments,
                                      List<MethodInterceptor> interceptors) {
        this.target = Objects.requireNonNull(target);
        this.method = Objects.requireNonNull(method);
        this.arguments = arguments == null ? new Object[0] : arguments.clone();
        this.interceptors = List.copyOf(interceptors);
    }

    @Override
    public Method method() {
        return method;
    }

    @Override
    public Object proceed() throws Throwable {
        if (index == interceptors.size()) {
            return invokeTarget();
        }
        return interceptors.get(index++).invoke(this);
    }

    // 反射异常只解包，目标抛出的原异常对象原样交给调用方。
    private Object invokeTarget() throws Throwable {
        try {
            return method.invoke(target, arguments);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }
}