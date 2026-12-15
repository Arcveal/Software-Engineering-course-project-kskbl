package edu.whu.minispring.aop;

import java.util.Objects;
import java.util.function.Consumer;

/** 链中：进入记录 timer-start 并取起点，返回或异常都在 finally 中记录耗时。 */
public final class TimerInterceptor implements MethodInterceptor {
    private final Consumer<String> trace;

    public TimerInterceptor(Consumer<String> trace) {
        this.trace = Objects.requireNonNull(trace);
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        trace.accept("timer-start");
        long start = System.nanoTime();
        try {
            return invocation.proceed();
        } finally {
            long elapsed = System.nanoTime() - start;
            trace.accept("timer-end " + elapsed + " ns");
        }
    }
}