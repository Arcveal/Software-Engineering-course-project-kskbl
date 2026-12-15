package edu.whu.minispring;

import java.util.function.Supplier;

final class PrototypeScope implements BeanScope {
    @Override
    public Object get(String name, Supplier<Instance> create) {
        return create.get().exposed();
    }
}
