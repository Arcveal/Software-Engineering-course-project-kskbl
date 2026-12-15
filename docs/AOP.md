# MiniSpring AOP 拦截器链与统计装饰器设计与验证（2 号，T09–T13）

基于 main 的 98671ff（已含 1 号 T01–T08 与 4 号 T15 前半），开发分支为 feature/aop。本文供组长整合。ARCHITECTURE.md 与 README.md 中“当前用 JDK 动态代理直接记录轨迹”“后续迁移到装饰器”等描述属于原始基线，整合时需更新。

## 1. 问题与边界

业务类只关心保存登记、生成回执这类领域逻辑，但外部查询需要日志与耗时证据，容器又需要知道每个 Bean 被取用了多少次。若把这些语句写进业务方法，每新增一个业务类都要复制一遍，且调用方无法区分“被增强的接口调用”和“对象内部自调用”。

本分支只处理两类横切关注点：方法级增强（T09–T11）与 Bean 获取统计（T12–T13）。增强范围限定为“标注在实现方法上的 @Monitored，且类实现了业务接口”，因此不引入 CGLIB、不支持无接口类、也不处理类内部 this 自调用——这是 JDK 动态代理的固有边界，TASK 中同样写明。统计只覆盖外部两次 getBean 入口，容器内部的构造注入不计入，避免一次外部查询被拆成多条记录。

## 2. 计算模型与测试追踪

输入分为两类：一次代理方法调用（目标对象、方法、实参），一次外部 getBean（名称或类型）。代理侧维护一条只增不减的拦截器下标，统计侧维护成功数与失败数两个计数器。

| 规则 | 判断、状态变化与不变式 | 自动化证据 |
|---|---|---|
| T09 轨迹 | 只为实现方法标注 @Monitored 的类生成接口代理。每次调用新建 ReflectiveMethodInvocation，下标从 0 递增，链序为日志 → 计时 → 目标。未标注方法直接转发，不产生轨迹。 | AopProxyTest.t09_traceOrderAndTargetRunsOncePerCall、t09_unmonitoredMethodIsNotEnhanced |
| T09 目标一次 | 下标单调递增，走到链尾才反射调用一次目标；连续两次调用各自得到新的调用上下文。 | 同上的 executions 计数与 trace 中 target 恰一次 |
| T10 异常 | 目标异常在链尾解包 InvocationTargetException 后原样抛出；计时与日志的 finally 依内到外执行。 | t10_targetExceptionPropagatesAfterBothFinallyBlocks（assertSame 校验同一异常实例） |
| T11 注入 | 依赖解析返回的是代理，注入到其他 Bean 后仍增强；按具体实现类查询在 DefaultBeanFactory.checkedLookup 的 type.isInstance 处失败并提示按接口获取。 | t11_proxyInjectedIntoAnotherBeanStaysEnhanced、t11_lookupByImplementationClassFailsExplicitly |
| T12 统计 | MetricsBeanFactory 装饰 BeanFactory，名称与类型两个入口各计一次；成功累加成功数，运行时异常先记失败再原样抛出。 | BeanMetricsTest.t12_countsBothEntriesAndRethrowsFailure（3 次调用得 2 成功 1 失败） |
| T13 口径 | 状态校验位于统计之外：注册、启动、构造注入、关闭、读取快照均不计数；关闭后查询被拒绝且不计数；装饰不改变作用域与代理语义。 | t13_internalLookupsRegistrationAndLifecycleAreNotCounted、t13_decoratedFactoryKeepsScopeAndProxySemantics |

额外边界：@Monitored 标在无接口类上在创建 Bean 时即报错（monitoredClassWithoutInterfaceIsRejectedAtCreation）；未标注的 Bean 直接返回原对象，不产生代理。测试全部使用断言，不以控制台输出代替。

## 3. 结构模型与设计选择

MiniApplicationContext 同时持有工厂与统计装饰器：注册、启动、关闭直接操作 DefaultBeanFactory，只有外部查询经过 MetricsBeanFactory，因此内部 resolve 不会重复计数。DefaultBeanFactory 把代理创建交给 ProxyFactory，ProxyFactory 每次增强调用都新建 MethodInvocation 与拦截器实例，拦截器本身不持有跨调用状态。

```mermaid
classDiagram
    class BeanFactory {
        <<interface>>
        getBean(name)
        getBean(type)
    }
    class MiniApplicationContext {
        register(name, type, scope)
        start()
        getBean(name)
        getBeanAccessStats()
        close()
    }
    class DefaultBeanFactory {
        register(definition)
        create(definition)
        resolve(parameter)
    }
    class MetricsBeanFactory {
        snapshot()
        record(lookup)
    }
    class ProxyFactory {
        wrap(target)
        chain()
    }
    class MethodInvocation {
        <<interface>>
        method()
        proceed()
    }
    class ReflectiveMethodInvocation {
        proceed()
        invokeTarget()
    }
    class MethodInterceptor {
        <<interface>>
        invoke(invocation)
    }
    class LogInterceptor
    class TimerInterceptor
    class TargetInvocationInterceptor
    BeanFactory <|.. MiniApplicationContext
    BeanFactory <|.. DefaultBeanFactory
    BeanFactory <|.. MetricsBeanFactory
    MiniApplicationContext --> DefaultBeanFactory : 注册、启动、清理
    MiniApplicationContext --> MetricsBeanFactory : 外部查询计数
    MetricsBeanFactory --> BeanFactory : delegate
    DefaultBeanFactory --> ProxyFactory : wrap
    ProxyFactory --> ReflectiveMethodInvocation : 每次调用新建
    ProxyFactory --> MethodInterceptor : 建链
    ReflectiveMethodInvocation ..|> MethodInvocation
    LogInterceptor ..|> MethodInterceptor
    TimerInterceptor ..|> MethodInterceptor
    TargetInvocationInterceptor ..|> MethodInterceptor
```

| 设计思想 | 问题、关键方法和可观察路径 | 选择与代价 |
|---|---|---|
| 动态代理 | 如何在不改业务类的前提下插入日志与计时？ProxyFactory.wrap 用 Proxy.newProxyInstance 生成接口代理，见 T09、T11。 | 业务必须实现接口，按实现类取回会失败；换来零侵入。 |
| 拦截器责任链 | 多个横切动作如何按序组合？MethodInterceptor.invoke 逐层调用 MethodInvocation.proceed，下标推进到链尾才调目标，见 T09、T10。 | 新增关注点只需加一个拦截器并调整链序，代价是一次调用多两次对象创建。 |
| 统计装饰器 | 统计逻辑如何不污染容器？MetricsBeanFactory 实现同一 BeanFactory 接口并包装真实工厂，见 T12、T13。 | 口径集中在一处、可单独测试；调用链多一层委托。 |

拦截器链与简单的 if 判断相比，价值在于顺序与异常路径都由结构保证：日志在外层、计时在内层，两者都用 finally，因此目标无论正常返回还是抛异常，都会先记录 timer-end 再记录 log-exit。

**框架决策**　把目标调用做成链尾的 TargetInvocationInterceptor，而不是让计时拦截器顺手反射调用。这样“记录 target 标记”和“真正执行目标”在同一个位置，链上任何一环都无法让目标执行两次，同时也让 T09 的轨迹顺序在代码结构上直读即可得到。与之相对，若把反射调用写在 ReflectiveMethodInvocation 的 proceed 里并顺带打印标记，调用上下文就要额外持有轨迹回调，职责反而混乱。

**第二个决策**　状态校验留在 MiniApplicationContext，位于 MetricsBeanFactory 之外。基线把 require 放在 try 内，关闭后的一次拒绝查询会记一次失败；本项目按 T13 要求“关闭不计数”，因此把校验前移到计数之前。这一改动有对照数据，见第 5 节。

## 4. 执行模型与调用时序

以 VenueDemo 的 reserve 为例。正常路径与异常路径共用同一条链，差别只在异常依次穿过内层 finally。

```mermaid
sequenceDiagram
    participant U as VenueDemo
    participant C as MiniApplicationContext
    participant M as MetricsBeanFactory
    participant F as DefaultBeanFactory
    participant P as 代理
    participant I as ReflectiveMethodInvocation
    participant L as LogInterceptor
    participant T as TimerInterceptor
    participant G as TargetInvocationInterceptor
    participant S as VenueService
    U->>C: getBean(VenueOperations.class)
    C->>C: require(RUNNING)
    C->>M: getBean(type)
    M->>F: 按类型查找，注入依赖时不再经过 M
    F-->>M: 单例代理
    M-->>C: 成功数 +1
    C-->>U: 代理
    U->>P: reserve(A-801, 教学楼 201, 小林)
    P->>I: 新建调用上下文，链为 Log→Timer→Target
    I->>L: proceed(0)
    L->>L: log-enter
    L->>T: proceed(1)
    T->>T: timer-start，取起点
    T->>G: proceed(2)
    G->>G: target
    G->>I: proceed(3)，下标等于链长
    I->>S: method.invoke 原始对象
    alt 目标正常返回
        S-->>I: 回执
        I-->>G: 回执
        G-->>T: 回执
        T->>T: finally 记录 timer-end 与耗时
        T-->>L: 回执
        L->>L: finally 记录 log-exit
        L-->>P: 回执
        P-->>U: 同一回执
    else 目标抛出运行时异常
        S-->>I: 运行时异常
        I-->>G: 解包 InvocationTargetException 后原样抛出
        G-->>T: 同一异常实例，target 不再执行
        T->>T: finally 记录 timer-end 与耗时
        T-->>L: 同一异常实例
        L->>L: finally 记录 log-exit
        L-->>P: 同一异常实例
        P-->>U: 未被包装
    end
```

异常路径不改变链的执行顺序：计时与日志的 finally 依内到外执行，异常对象本身不被包装。AopProxyTest.t10 用 assertSame 校验抛出的就是目标里那个实例。

若方法未标注 @Monitored，代理 handler 直接转发，轨迹为空；若类没有任何 @Monitored 方法，wrap 直接返回原对象，连代理都不创建。若类标注了 @Monitored 却没有接口，创建 Bean 时立即失败。

## 5. 复现与验证

Windows 11，Eclipse Temurin 21.0.12，Apache Maven 3.9.16，JUnit 5.11.4。

```powershell
mvn -v
mvn clean verify
java "-Dstdout.encoding=UTF-8" -cp "demo-venue/target/classes;minispring-core/target/classes" edu.whu.venue.VenueDemo
```

| 2026-12-15 的运行范围 | 执行 | 失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|
| 基线 98671ff（IoC 15、图书 11、场地 3） | 29 | 0 | 0 | 0 |
| 基线 98671ff 叠加 AopProxyTest 对照实验 | 6 | 0 | 0 | 0 |
| feature/aop 全量（AOP 6、统计 3、IoC 15、图书 11、场地 3） | 38 | 0 | 0 | 0 |

**对照实验结论**　把 AopProxyTest 放到基线 98671ff 上运行，6 项全部通过，说明旧的 ProxyFactory 已经满足 T09–T11 的可观察行为，本次改造是把内联的 trace 语句替换为拦截器链，属于结构重构而非行为修复。测试能否证明链真的存在？不能，它只能保证对外语义不变；链的合理性由 T12–T13 与结构本身承担。

统计口径的差异则真实存在。同一个探针在基线上得到 `BeanAccessStats[totalRequests=2, successfulRequests=1, failedRequests=1]`，本分支为 `totalRequests=1, successfulRequests=1, failedRequests=0`：基线把关闭后的拒绝查询计了一次失败，本分支按 T13 把状态校验移到计数之外，关闭、注册、启动、快照读取都不再计数。

场地演示输出与基线一致：轨迹五条（timer-end 后带纳秒），登记总数 1，模拟邮件 1 条，访问统计 totalRequests=2、successfulRequests=2、failedRequests=0。

## 6. AI 辅助记录与个人总结草稿

AI 协助梳理 TASK 中 T09–T13 的判定点、起草拦截器链与装饰器实现，并执行上述对照实验。人工复核需重点检查三处：一是链下标是否每次调用都从 0 开始（若复用 invocation，第二次调用会跳过全部拦截器直接执行目标）；二是状态校验放在计数之外是否影响既有 T01 用例（关闭后与未启动时仍抛 IllegalStateException，只是不再计数）；三是 MetricsBeanFactory 只装饰两个入口，内部注入是否会漏计或重计（由 t13 的构造注入断言覆盖）。

**个人总结草稿**　我负责 T09–T13。在已有的接口代理和统计基线上，我把四行内嵌的 trace 语句拆成可组合的拦截器链，并把计数从上下文移进独立的装饰器。最需要注意的地方是“调用上下文”的生命周期：拦截器链的下标是有状态的，一旦复用就会让第二次调用绕过增强，所以每次调用都必须新建链。另一个收获是对照实验——同样的测试在基线上也能通过，说明可观察行为的一致性本身就是重构的安全网，而真正被我改变的是关闭场景下的统计口径。

贡献比例待小组统一确认。个人总结与人工复核记录由本人核对后交组长汇总。