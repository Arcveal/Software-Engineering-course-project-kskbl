package edu.whu.minispring.aop;

import java.lang.reflect.Method;

public interface MethodInvocation {
    Method method();
    Object proceed() throws Throwable;
}
