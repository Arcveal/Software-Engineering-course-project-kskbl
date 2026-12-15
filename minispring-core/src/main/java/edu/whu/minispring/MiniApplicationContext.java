package edu.whu.minispring;

import edu.whu.minispring.aop.ProxyFactory;
import java.util.Objects;
import java.util.function.Consumer;

public final class MiniApplicationContext implements BeanFactory, AutoCloseable {
    private enum State { NEW, RUNNING, CLOSED }

    private final DefaultBeanFactory factory;
    private final MetricsBeanFactory metrics;
    private State state = State.NEW;

    public MiniApplicationContext() {
        this(System.out::println);
    }

    public MiniApplicationContext(Consumer<String> trace) {
        factory = new DefaultBeanFactory(new ProxyFactory(Objects.requireNonNull(trace)));
        metrics = new MetricsBeanFactory(factory);
    }

    public void register(String name, Class<?> type, ScopeType scope) {
        require(State.NEW);
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bean 名称不能为空");
        }
        factory.register(new BeanDefinition(name, Objects.requireNonNull(type), Objects.requireNonNull(scope)));
    }

    public void start() {
        require(State.NEW);
        state = State.RUNNING;
    }

    // 状态校验在统计之外：未启动或已关闭的查询被拒绝，且不进入访问统计。
    @Override
    public Object getBean(String name) {
        require(State.RUNNING);
        return metrics.getBean(name);
    }

    @Override
    public <T> T getBean(Class<T> type) {
        require(State.RUNNING);
        return metrics.getBean(type);
    }

    public BeanAccessStats getBeanAccessStats() {
        return metrics.snapshot();
    }

    private void require(State expected) {
        if (state != expected) {
            throw new IllegalStateException("容器当前为 " + state + "，要求 " + expected);
        }
    }

    @Override
    public void close() {
        if (state != State.CLOSED) {
            state = State.CLOSED;
            factory.clear();
        }
    }
}