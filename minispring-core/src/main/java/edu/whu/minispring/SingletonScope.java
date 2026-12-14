package edu.whu.minispring;

import java.util.LinkedHashMap;
import java.util.function.Supplier;

final class SingletonScope implements BeanScope {
    private final LinkedHashMap<String, Instance> completed = new LinkedHashMap<>();

    @Override
    public Object get(String name, Supplier<Instance> create) {
        Instance instance = completed.get(name);
        if (instance == null) {
            // 递归创建依赖时也会写入此表，不能使用 computeIfAbsent。
            instance = create.get();
            completed.put(name, instance);
        }
        return instance.exposed();
    }

    void clear() {
        var failures = new IllegalStateException("单例销毁失败，详见 suppressed 异常");
        while (!completed.isEmpty()) {
            try {
                completed.pollLastEntry().getValue().lifecycle().destroy();
            } catch (IllegalStateException failure) {
                failures.addSuppressed(failure);
            }
        }
        if (failures.getSuppressed().length > 0) {
            throw failures;
        }
    }
}
