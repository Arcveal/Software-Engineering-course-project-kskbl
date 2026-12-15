package edu.whu.minispring.aop;

import java.util.Objects;
import java.util.function.Consumer;

/** 链首：进入记录 log-enter，成功或异常都在 finally 中记录 log-exit。 */
public final class LogInterceptor implements MethodInterceptor {
    private final Consumer<String> trace;

    public LogInterceptor(Consumer<String> trace) {
        this.trace = Objects.requireNonNull(trace);
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        trace.accept("log-enter");
        try {
            return invocation.proceed();
        } finally {
            trace.accept("log-exit");
        }
    }
}