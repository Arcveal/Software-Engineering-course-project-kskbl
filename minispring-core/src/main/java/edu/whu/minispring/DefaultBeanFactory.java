package edu.whu.minispring;

import edu.whu.minispring.annotation.Qualifier;
import edu.whu.minispring.aop.ProxyFactory;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;

final class DefaultBeanFactory implements BeanFactory {
    private final Map<String, BeanDefinition> definitions = new LinkedHashMap<>();
    private final SingletonScope singletons = new SingletonScope();
    private final Map<ScopeType, BeanScope> scopes = Map.of(
            ScopeType.SINGLETON, singletons,
            ScopeType.PROTOTYPE, new PrototypeScope());
    private final Deque<String> creating = new ArrayDeque<>();
    private final ProxyFactory proxyFactory;

    DefaultBeanFactory(ProxyFactory proxyFactory) {
        this.proxyFactory = proxyFactory;
    }

    void register(BeanDefinition definition) {
        if (definitions.putIfAbsent(definition.name(), definition) != null) {
            throw new IllegalArgumentException("重复注册 " + definition.name());
        }
    }

    @Override
    public Object getBean(String name) {
        BeanDefinition definition = definitions.get(name);
        if (definition == null) {
            throw new IllegalArgumentException("缺少 Bean " + name);
        }
        return scopes.get(definition.scope()).get(name, () -> create(definition));
    }

    private BeanScope.Instance create(BeanDefinition definition) {
        String name = definition.name();
        if (creating.contains(name)) {
            throw new IllegalStateException("循环依赖 " + String.join(" → ", creating) + " → " + name);
        }
        creating.addLast(name);
        try {
            Object target = construct(definition.implementation());
            var lifecycle = new BeanLifecycle(name, target);
            lifecycle.initialize();
            return new BeanScope.Instance(proxyFactory.wrap(target), lifecycle);
        } finally {
            creating.removeLast();
        }
    }

    @Override
    public <T> T getBean(Class<T> type) {
        var candidates = definitions.values().stream()
                .filter(item -> type.isAssignableFrom(item.implementation()))
                .map(BeanDefinition::name).toList();
        if (candidates.size() != 1) {
            throw new IllegalArgumentException((candidates.isEmpty() ? "缺少 Bean " : "候选歧义 ")
                    + type.getName() + " " + candidates);
        }
        return checkedLookup(type, candidates.getFirst());
    }

    private <T> T checkedLookup(Class<T> type, String name) {
        BeanDefinition candidate = definitions.get(name);
        if (candidate == null || !type.isAssignableFrom(candidate.implementation())) {
            throw new IllegalArgumentException("找不到匹配 " + type.getName() + " 的 Bean " + name);
        }
        Object instance = getBean(name);
        if (!type.isInstance(instance)) {
            throw new IllegalArgumentException(name + " 已被代理，请按业务接口获取");
        }
        return type.cast(instance);
    }

    private Object resolve(Parameter parameter) {
        Qualifier qualifier = parameter.getAnnotation(Qualifier.class);
        return qualifier == null ? getBean(parameter.getType())
                : checkedLookup(parameter.getType(), qualifier.value());
    }

    private Object construct(Class<?> type) {
        var constructors = type.getConstructors();
        if (Modifier.isAbstract(type.getModifiers()) || constructors.length != 1) {
            throw new IllegalArgumentException(type.getName() + " 必须为具体类，且只有一个 public 构造器");
        }
        var constructor = constructors[0];
        Object[] args = Arrays.stream(constructor.getParameters()).map(this::resolve).toArray();
        try {
            return constructor.newInstance(args);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("无法构造 " + type.getName(), error);
        }
    }

    void clear() {
        definitions.clear();
        singletons.clear();
    }
}
