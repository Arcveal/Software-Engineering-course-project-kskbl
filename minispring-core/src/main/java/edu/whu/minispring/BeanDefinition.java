package edu.whu.minispring;

public record BeanDefinition(String name, Class<?> implementation, ScopeType scope) {}
