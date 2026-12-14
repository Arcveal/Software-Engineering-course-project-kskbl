package edu.whu.minispring;

import java.util.function.Supplier;

@FunctionalInterface
interface BeanScope {
    // 对外引用可能是代理，回调始终绑定原始实例。
    record Instance(Object exposed, BeanLifecycle lifecycle) {}

    Object get(String name, Supplier<Instance> create);
}
