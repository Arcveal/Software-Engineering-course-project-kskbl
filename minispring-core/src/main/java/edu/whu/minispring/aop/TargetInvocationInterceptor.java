package edu.whu.minispring.aop;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * 链尾：标记 target 后放行到真实目标。index 只增不减，
 * 因此每次调用最多执行一次目标方法。
 */
public final class TargetInvocationInterceptor implements MethodInterceptor {
    private final Consumer<String> trace;

    public TargetInvocationInterceptor(Consumer<String> trace) {
        this.trace = Objects.requireNonNull(trace);
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        trace.accept("target");
        return invocation.proceed();
    }
}