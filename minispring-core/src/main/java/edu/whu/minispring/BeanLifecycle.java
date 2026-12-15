package edu.whu.minispring;

import edu.whu.minispring.annotation.Destroy;
import edu.whu.minispring.annotation.Init;
import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class BeanLifecycle {
    private final String name;
    private final Object target;
    private final Method init;
    private final Method destroy;

    BeanLifecycle(String name, Object target) {
        this.name = name;
        this.target = target;
        Class<?> type = target.getClass();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (isCallback(method) && !Modifier.isPublic(method.getModifiers())) {
                    throw invalid(method);
                }
            }
        }
        init = findCallback(type, Init.class);
        destroy = findCallback(type, Destroy.class);
    }

    private Method findCallback(Class<?> type, Class<? extends Annotation> annotation) {
        Method found = null;
        for (Method method : type.getMethods()) {
            if (!method.isAnnotationPresent(annotation) || method.isBridge()) {
                continue;
            }
            if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0
                    || method.getReturnType() != void.class) {
                throw invalid(method);
            }
            if (found != null) {
                throw new IllegalArgumentException(name + " 存在多个 @" + annotation.getSimpleName());
            }
            found = method;
        }
        return found;
    }

    private static boolean isCallback(Method method) {
        return method.isAnnotationPresent(Init.class) || method.isAnnotationPresent(Destroy.class);
    }

    private IllegalArgumentException invalid(Method method) {
        return new IllegalArgumentException(name + "." + method.getName()
                + " 生命周期回调必须是 public 无参 void 实例方法");
    }

    void initialize() {
        if (init != null) {
            invoke(init);
        }
    }

    void destroy() {
        if (destroy != null) {
            invoke(destroy);
        }
    }

    private void invoke(Method method) {
        try {
            method.invoke(target);
        } catch (InvocationTargetException | IllegalAccessException error) {
            Throwable cause = error instanceof InvocationTargetException ? error.getCause() : error;
            throw new IllegalStateException(name + "." + method.getName() + " 回调失败", cause);
        }
    }
}
