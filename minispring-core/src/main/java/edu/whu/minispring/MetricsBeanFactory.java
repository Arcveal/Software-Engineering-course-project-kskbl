package edu.whu.minispring;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * BeanFactory 装饰器：只统计外部两种 getBean 入口的调用结果，
 * 构造注入等内部查找不经过这里，异常计数后原样抛出。
 */
public final class MetricsBeanFactory implements BeanFactory {
    private final BeanFactory delegate;
    private final Runnable beforeLookup;
    private long successes;
    private long failures;

    public MetricsBeanFactory(BeanFactory delegate) {
        this(delegate, () -> {});
    }

    MetricsBeanFactory(BeanFactory delegate, Runnable beforeLookup) {
        this.delegate = Objects.requireNonNull(delegate);
        this.beforeLookup = Objects.requireNonNull(beforeLookup);
    }

    @Override
    public Object getBean(String name) {
        return record(() -> delegate.getBean(name));
    }

    @Override
    public <T> T getBean(Class<T> type) {
        return record(() -> delegate.getBean(type));
    }

    public BeanAccessStats snapshot() {
        return new BeanAccessStats(successes + failures, successes, failures);
    }

    private <T> T record(Supplier<T> lookup) {
        try {
            beforeLookup.run();
            T bean = lookup.get();
            successes++;
            return bean;
        } catch (RuntimeException error) {
            failures++;
            throw error;
        }
    }
}
