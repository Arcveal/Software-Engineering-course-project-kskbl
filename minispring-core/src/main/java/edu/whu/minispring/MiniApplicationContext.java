package edu.whu.minispring;

import edu.whu.minispring.aop.ProxyFactory;
import java.util.Objects;
import java.util.function.Consumer;

public final class MiniApplicationContext implements BeanFactory, AutoCloseable {
    private enum State { NEW, RUNNING, CLOSED }

    private final DefaultBeanFactory factory;
    private State state = State.NEW;
    private long successes;
    private long failures;

    public MiniApplicationContext() {
        this(System.out::println);
    }

    public MiniApplicationContext(Consumer<String> trace) {
        factory = new DefaultBeanFactory(new ProxyFactory(Objects.requireNonNull(trace)));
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

    @Override
    public Object getBean(String name) {
        return request(() -> factory.getBean(name));
    }

    @Override
    public <T> T getBean(Class<T> type) {
        return request(() -> factory.getBean(type));
    }

    // 场地联调基线。2 号将计数逻辑迁入 MetricsBeanFactory，保持对外统计口径。
    private <T> T request(java.util.function.Supplier<T> lookup) {
        try {
            require(State.RUNNING);
            T bean = lookup.get();
            successes++;
            return bean;
        } catch (RuntimeException error) {
            failures++;
            throw error;
        }
    }

    public BeanAccessStats getBeanAccessStats() {
        return new BeanAccessStats(successes + failures, successes, failures);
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
