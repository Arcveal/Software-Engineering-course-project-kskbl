# MiniSpring 容器设计与验证（1 号，T01–T08）

基于 main 的 28ed78b，开发分支为 feature/ioc。本文供组长整合。根 README 和 ARCHITECTURE 中的“待接入”描述属于原始基线，整合时需更新。

## 1. 问题与边界

场地服务依赖仓库和通知接口。若每个调用者都自己构造对象，就必须重复决定使用哪种通知、哪些对象共用、何时释放资源。应用在 NEW 阶段声明名称、实现类和作用域，容器在需要时完成装配。业务仍负责保存登记、计算借期等领域规则，请求和记录等普通数据无需注册。核心仅依赖 JDK，业务只引用公开契约，因而改变缓存结构或通知渠道时另一侧无需跟着改动。

发现回答有哪些候选类，注册把候选变成可查询的定义，创建才处理依赖、生命周期和代理。目前 DefaultBeanFactory 的 definitions 与 register 承担注册表职责。可选扫描尚未实现。若后续加入，应只在 NEW 阶段发现目录中直接带 @Component 的具体类，按简单类名首字母小写登记为单例，和显式注册共用同一注册表及重名检查。扫描时提前实例化会绕过作用域、依赖检查与代理，也会破坏延迟创建。

## 2. 计算模型与测试追踪

输入为名称或类型，输出为可赋给请求类型的最终引用或明确异常。记 D 为定义表，S 为按成功完成顺序排列的单例表，P 为当前递归路径。均属于单个容器。

| 规则 | 判断、状态变化与不变式 | 自动化证据 |
|---|---|---|
| T01 注册与启动 | 仅 NEW 可写 D，重名保留原定义。start 切换至 RUNNING，S 仍为空。未登记名称或类型不触发隐式创建。 | InjectionTest.t01、duplicateNamePreservesOriginal |
| T02 单例 | S 命中直接返回 exposed。未命中且创建成功才插入。名称和接口查询得到相同代理，构造和初始化各一次。 | LifecycleTest.t02_t08 |
| T03 原型 | 每次创建并初始化，不进入 S。注入单例时仅在此次构造解析，单例持有的引用保持不变。 | LifecycleTest.t03 |
| T04 装配 | 具体类恰有一个 public 构造器。按参数声明次序递归解析，成功后反射构造。 | InjectionTest.t04、multiplePublicConstructorsRejected |
| T05 类型 | 候选满足 type.isAssignableFrom(implementation)。零项报缺失，多项列出歧义，唯一项按名称取回并再次检查对外类型。 | InjectionTest.t05_missing、t05_t06 |
| T06 限定 | 有 @Qualifier 时按大小写精确匹配 D，再校验类型。名称错误或类型不符即失败，不能退回唯一候选。 | InjectionTest.t05_t06、两个 t06 用例 |
| T07 恢复 | 名称已在 P 中则报告完整路径。每次成功入栈都在 finally 出栈。失败项不写 S，已成功的依赖保留。 | InjectionTest.t07、LifecycleTest.t07 |
| T08 清理 | 先进入 CLOSED，清空 D，从 S 尾部逐项移除并销毁原始对象。逐项记录异常，最后统一抛出。再次关闭无操作，两种查询均拒绝。 | LifecycleTest.t02_t08、t08_collectFailures |

表中 t 编号为测试方法前缀。额外异常还覆盖非法销毁签名和同类重复回调。针对任务书 4.3 的次数限制，本实现对同一类多个同种回调报错。回调须为 public、无参、void 的实例方法。原型交给调用方管理，容器不保留其引用，也不替调用者释放它。

## 3. 结构模型与设计选择

实线表示本分支持有或使用的对象，空心三角表示接口实现。MetricsBeanFactory 相关关系标为待接入，供 2 号合入后更新。当前 MiniApplicationContext.request 直接统计外部获取，内部 resolve 只调用工厂，避免重复计数。

```mermaid
classDiagram
    class BeanFactory {
        <<interface>>
        getBean(name)
        getBean(type)
    }
    class BeanScope {
        <<interface>>
        get(name, create)
    }
    class DefaultBeanFactory {
        register(definition)
        create(definition)
        construct(type)
        resolve(parameter)
        clear()
    }
    class BeanLifecycle {
        initialize()
        destroy()
    }
    BeanFactory <|.. MiniApplicationContext
    BeanFactory <|.. DefaultBeanFactory
    MiniApplicationContext --> DefaultBeanFactory : 注册、查找与清理
    DefaultBeanFactory --> BeanDefinition : definitions
    DefaultBeanFactory --> BeanScope : 按 ScopeType 选择
    BeanScope <|.. PrototypeScope
    BeanScope <|.. SingletonScope
    SingletonScope --> Instance : completed
    Instance --> BeanLifecycle : 持有原始目标
    DefaultBeanFactory --> BeanLifecycle : 校验与初始化
    DefaultBeanFactory --> ProxyFactory : wrap
    MiniApplicationContext ..> MetricsBeanFactory : 待接入
    MetricsBeanFactory ..> BeanFactory : 计划包装
```

Instance 指 BeanScope.Instance，包含 exposed 和 lifecycle。代理可能只暴露业务接口，销毁方法常不在接口上，因此必须保留绑定原始目标的 BeanLifecycle。

| 设计思想 | 问题、关键方法和可观察路径 | 选择与代价 |
|---|---|---|
| 反射工厂 | 未知业务类型如何创建？DefaultBeanFactory.construct 读取构造器，resolve 逐级装配 Root → Middle → Port，见 T04。 | 免去按业务类逐个写 new 分支，构造器错误要到创建时才能发现。 |
| 作用域策略 | BeanScope.get 接收创建函数。SingletonScope 按名复用，PrototypeScope 每次调用创建函数，见 T02、T03。 | 集中管理缓存及销毁顺序，增加两个小实现类。直接在工厂穿插判断会把创建和复用规则耦合。 |
| 上下文外观 | 应用只需 register、start、getBean、close。MiniApplicationContext 统一检查状态并委托工厂，见 T01、T08。 | 隐藏缓存和代理细节，增加一层委托。直接暴露工厂会让调用者自行维护状态约束。 |

单例按容器和名称共享，同一类可用不同名称注册。原型通过构造器创建新实例，不复制样板对象。两者分别与全局唯一的 GoF Singleton 和克隆式 GoF Prototype 有区别。

**框架决策**　用 LinkedHashMap 保存完成顺序。先执行创建函数，成功后才 put。创建过程中依赖也要写同一张表，若用 computeIfAbsent 包裹递归创建，嵌套写入会干扰外层计算。按注册顺序清理也无法保证使用者先于依赖销毁。T08 故意打乱注册与获取顺序，验证两个销毁失败仍会释放最早完成的依赖。

## 4. 执行模型与 Bean 创建时序

以 VenueDemo 为例。图中 F 是 DefaultBeanFactory，S 是同一容器内的 SingletonScope。场地类没有生命周期注解，initialize 在此例只做空检查。带回调的真实调用由 LifecycleTest 中的 Managed 和 Journal 验证。

```mermaid
sequenceDiagram
    participant U as VenueDemo
    participant C as MiniApplicationContext
    participant F as DefaultBeanFactory
    participant S as SingletonScope
    participant L as BeanLifecycle
    participant P as ProxyFactory
    U->>C: registerBeans 调用四次 register
    C->>F: register 保存四条定义
    U->>C: start
    U->>C: getBean(VenueOperations.class)
    C->>F: 按类型选中 venueService
    F->>S: get(venueService, create)
    S->>F: 未命中，执行 create
    F->>F: 入栈，读取 VenueService 构造器
    loop 先按类型取 venueStore，再按限定名取 emailNotice
        F->>F: resolve 参数并校验候选
        F->>S: get(依赖名, create)
        S->>F: 首次创建依赖
        F->>F: 依赖入栈并构造
        F->>L: initialize 原始依赖
        F->>P: wrap 依赖
        P-->>F: 未增强，返回原对象
        F-->>S: 出栈，返回 Instance
        S-->>F: 缓存依赖，返回 exposed
    end
    F->>F: newInstance(store, sender)
    F->>L: initialize 原始服务
    F->>P: wrap 服务
    P-->>F: VenueOperations 接口代理
    F-->>S: 出栈，返回 Instance
    S-->>F: 缓存并返回代理
    F-->>C: 校验接口类型通过
    C-->>U: 返回代理
    opt 再次按名称查询同一服务
        U->>C: getBean("venueService")
        C->>F: 按名称查询
        F->>S: get 命中
        S-->>F: 同一个代理
        F-->>C: 返回代理
        C-->>U: 返回代理
    end
    U->>C: close
    C->>F: clear
    F->>S: clear
    S->>L: 依次清理服务、邮件、仓库的原始目标
```

首次查询不会实例化未选中的 campusNotice。若出现 A → B → A，最内层在入栈前报错，B 和 A 分别在 finally 中弹出。换从 B 查询会得到 B → A → B。若初始化失败，异常保留原始 cause，重试要重新构造该对象。若关闭时多个回调失败，调用者用 getSuppressed() 查看每个 Bean 名称、方法和原始原因。

## 5. 复现与验证

Windows 11，Eclipse Temurin 21.0.12，Apache Maven 3.9.16，JUnit 5.11.4。在项目根目录执行以下命令。

```powershell
mvn -v
mvn clean verify
java "-Dstdout.encoding=UTF-8" -cp "demo-venue/target/classes;minispring-core/target/classes" edu.whu.venue.VenueDemo
```

| 2026-12-14 的运行范围 | 执行 | 失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|
| 28ed78b 原始工程 | 3 | 0 | 0 | 0 |
| 28ed78b 仅加入本分支测试，对照实验 | 18 | 6 | 0 | 0 |
| feature/ioc，9 项注入、6 项生命周期、3 项场地 | 18 | 0 | 0 | 0 |
| 独立副本叠加 4 号 44d9f54 的 11 项图书测试 | 29 | 0 | 0 | 0 |

对照组失败均来自 LifecycleTest。场地演示输出登记总数 1，模拟邮件收件人为小林，外部访问 2 次且均成功。可在 minispring-tests/target/surefire-reports 查看逐项报告。联测使用 4 号的事件替身，未合并其分支。未验证未来的统计装饰器、完整拦截器链和真实通知装配。容器仅处理单线程、显式注册和构造器注入。

## 6. AI 辅助记录与个人总结草稿

Codex 协助核对仓库和任务书、实现策略与回调、编写断言并运行对照实验。初稿允许同类多个生命周期方法逐一执行。对照原任务书 4.3 的次数上限后，改为发布对象前拒绝同类重复回调，新增 rejectAmbiguousCallbacks 验证。人工复核建议重点检查 T07 重试记录、T08 的两个 suppressed 异常以及原始对象与代理的区别。尚未记录组员人工复核结论。

**个人总结草稿**　我负责 T01–T08。在已有的注册、注入和循环检测基础上，我把对象创建与作用域复用分开，补齐了初始化、逆序销毁和异常恢复验证。最值得注意的是创建完成的时机。服务先被请求，依赖却先准备好，所以只有在初始化和代理包装成功后写入缓存，才能同时得到正确的复用对象和清理顺序。用同一组断言比较基线与改动后的结果，也能区分原来就能工作的注入逻辑和本次新增的生命周期行为。

小组确认贡献比例为 20%。个人总结与人工复核记录由本人核对后交组长汇总。
