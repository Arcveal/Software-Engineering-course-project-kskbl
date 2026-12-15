# 模块与公共接口

## 模块依赖图

箭头从使用方指向被依赖方。根 pom 负责聚合、编译版本与插件管理。测试依赖仅在测试阶段生效。

```mermaid
flowchart TB
    T["minispring-tests · JUnit 5"] -->|test| V["demo-venue · 场地登记"]
    T -->|test| L["demo-library · 图书借阅"]
    T -->|test| C["minispring-core · IoC / AOP"]
    V --> C
    L --> C
```

核心模块只依赖 JDK。两个应用独立装配，各自拥有 NoticeSender 接口，避免为一条通知引入另一套业务。测试模块可同时验证两种装配。图书模块包含借阅、归还、事件发布和两种模拟通知渠道。

## 核心契约

| 包或类型 | 使用约定 |
|---|---|
| edu.whu.minispring.MiniApplicationContext | 默认输出到控制台。测试可传 Consumer<String> 收集轨迹。用 try-with-resources 关闭 |
| register(name, implementation, scope) | NEW 阶段注册元数据。ScopeType 可取 SINGLETON 或 PROTOTYPE |
| start() / BeanFactory.getBean | 启动后按名称或类型延迟获取。业务方优先按接口取代理 |
| annotation | 构造器参数加 @Qualifier，监控标在实现方法。@Init 和 @Destroy 由 BeanLifecycle 在原始目标上调用 |
| aop.ProxyFactory.wrap(target) | JDK 动态代理为每次受监控调用新建 ReflectiveMethodInvocation，通过 MethodInterceptor.invoke 与 MethodInvocation.proceed 逐层执行 |
| getBeanAccessStats() | 返回 BeanAccessStats 快照，含总数、成功数、失败数。MetricsBeanFactory 包装工厂，统计两种外部查询。状态拒绝计失败，内部依赖解析不计数。 |

## 场地登记的实际调用过程

```mermaid
sequenceDiagram
    participant U as VenueDemo
    participant C as MiniApplicationContext
    participant P as VenueOperations 代理
    participant S as VenueService
    participant R as VenueStore
    participant E as EmailNoticeSender
    U->>C: registerBeans 后 start
    U->>C: getBean(VenueOperations.class)
    C->>S: 构造注入 store 和 emailNotice
    C-->>U: 返回单例代理
    U->>P: reserve(A-801, 教学楼 201, 小林)
    P->>P: log-enter / timer-start
    P->>S: target
    S->>R: save(活动编号和场地)
    S->>E: send(小林, 回执)
    S-->>P: 返回同一回执
    P->>P: timer-end / log-exit
    P-->>U: 返回回执
    U->>P: getRegisteredCount()
    P->>S: 直接转发，无监控
    S-->>U: 1
```

VenueDemo 同时注册 campusNotice 和 emailNotice。VenueService 通过构造器参数上的 @Qualifier("emailNotice") 选择邮件。T14 断言校园通知为空，避免只注册一个实现而掩盖限定名称解析错误。V02 用两次登记检查代理复用和每次调用的独立轨迹。

## 图书借阅与通知

1. edu.whu.library.LibraryOperations.borrow 接收 BorrowRequest(borrowerId, type, bookId)，返回 BorrowRecord(borrowerId, bookId, days)。returnBook 接受 bookId。LibraryService 在借阅实现方法标注 @Monitored。
2. LibraryBorrowWorkflow 完成状态更新和记录追加后，调用 event.BorrowEventPublisher.publish，传入 BorrowSucceededEvent(record)。借阅校验失败时不发布。
3. SynchronousBorrowEventPublisher 同步发布事件，分别通知审计与通知监听器。通知监听器只依赖 notification.NoticeSender.send(recipient, message)。切换短信时只更改装配。
4. BorrowRequest 未携带电话。BorrowerRecipientDirectory 维护用户编号与模拟号码映射，由通知侧查找，避免把短信字段耦合进借阅策略。
