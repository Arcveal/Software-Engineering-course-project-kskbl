# MiniSpring | 软件开发课程项目

本项目用 Java 21 实现轻量容器，通过场地登记与图书借阅验证设计。核心容器支持显式注册、构造注入、两种作用域、生命周期、接口代理、拦截器链和外部查询统计。两个应用均可独立运行。

## 从仓库根目录运行

使用 JDK 21 和 Maven 3.9。先用 `mvn -v` 确认 Maven 实际使用的 Java 版本。首次构建需要下载 Maven 插件和 JUnit。

```powershell
mvn clean verify
java "-Dstdout.encoding=UTF-8" -cp "demo-venue/target/classes;minispring-core/target/classes" edu.whu.venue.VenueDemo
java "-Dstdout.encoding=UTF-8" -cp "demo-library/target/classes;minispring-core/target/classes" edu.whu.library.LibraryDemo
```

Windows 终端如出现乱码，先运行 `chcp 65001`。macOS 或 Linux 将 classpath 中的分号换成冒号。IDEA 可直接打开根 pom.xml，选择 JDK 21，运行 VenueDemo.main 或 LibraryDemo.main。

场地演示依次打印 log-enter、timer-start、target、timer-end（纳秒）和 log-exit，随后显示下列结果。

```text
场地已登记:A-801:教学楼 201
登记总数 1
模拟邮件 [Notice[recipient=小林, message=场地已登记:A-801:教学楼 201]]
访问统计 BeanAccessStats[totalRequests=2, successfulRequests=2, failedRequests=0]
```

两次外部查询分别获取场地服务和邮件发送器。内部构造注入不增加计数。所有数据仅保存在内存，退出后清空。

图书演示为 EMAIL 和 SMS 分别建立独立容器。S-001 借阅 B-001，借期 14 天，状态为 BORROWED。每轮只通知一次、审计一次，均显示完整的五步监控轨迹。短信仅记录调用，不发往外部。

## 验收与边界

| 模块 | 测试编号 | JUnit 用例数 |
|---|---|---:|
| 注入与生命周期 | T01–T08 | 15 |
| 代理与统计 | T09–T13 | 9 |
| 场地登记 | T14、V01–V02 | 3 |
| 借阅规则及容器 | T15、L01–L05 | 11 |
| 事件、短信及联调 | T16–T18、L06–L08 | 12 |
| 补充边界 | 非运行态访问、原型注入、跨身份再借 | 3 |

- 每次显式 getBean 计一次，包括启动前、关闭后和缺失对象的失败。注册、启动、关闭、内部注入与读取快照不计数。
- 只支持单线程、单 public 构造器和显式注册。代理面向直接实现的接口，内部自调用不增强。未实现可选扫描、命令队列、并发控制和持久化。
- 业务拒绝不会发成功事件。通知失败发生在记录写入之后，异常向外传播且已写入的借阅不自动回滚。场地演示不检查时段冲突。
- [IoC](docs/IOC.md)、[AOP](docs/AOP.md)、[事件](docs/EVENTS.md) 中的分支测试结果保留为阶段证据。

## 测试与协作

全量构建应执行 53 个 JUnit 5 用例。结果位于 `minispring-tests/target/surefire-reports/`。测试模块仅含测试源码，打包时出现空 JAR 提示属正常情况。

- [TEAM.md](TEAM.md) 给出五人分工、第一天任务和合并顺序。
- [ARCHITECTURE.md](ARCHITECTURE.md) 包含模块图、接口和场地调用过程。
- [TASK.md](TASK.md) 按任务书整理验收标准和最终提交清单。
