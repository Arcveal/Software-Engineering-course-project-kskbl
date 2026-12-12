# MiniSpring | 软件开发课程项目

本项目用 Java 21 实现轻量容器，通过场地登记与图书借阅验证设计。当前是五人协作的起始版本，场地登记可独立演示。容器已支持场地所需的构造注入、限定名称、单例和接口代理。生命周期回调、独立作用域策略、拦截器链、统计装饰器和图书业务仍待完成。

## 从仓库根目录运行

使用 JDK 21 和 Maven 3.9。先用 `mvn -v` 确认 Maven 实际使用的 Java 版本。首次构建需要下载 Maven 插件和 JUnit。

```powershell
mvn clean verify
java "-Dstdout.encoding=UTF-8" -cp "demo-venue/target/classes;minispring-core/target/classes" edu.whu.venue.VenueDemo
```

Windows 终端如出现乱码，先运行 `chcp 65001`。macOS 或 Linux 将 classpath 中的分号换成冒号。IDEA 可直接打开根 pom.xml，选择 JDK 21，运行 VenueDemo.main。

演示依次打印 log-enter、timer-start、target、timer-end（纳秒）和 log-exit，随后显示下列结果。

```text
场地已登记:A-801:教学楼 201
登记总数 1
模拟邮件 [Notice[recipient=小林, message=场地已登记:A-801:教学楼 201]]
访问统计 BeanAccessStats[totalRequests=2, successfulRequests=2, failedRequests=0]
```

两次外部查询分别获取场地服务和邮件发送器。内部构造注入不增加计数。所有数据仅保存在内存，退出后清空。

## 测试与协作

当前 3 个 JUnit 5 用例覆盖 T14、V01、V02 及保存与通知的先后顺序。结果位于 `minispring-tests/target/surefire-reports/`。测试模块仅含测试源码，打包时出现空 JAR 提示属正常情况。图书模块目前只提供协作接口。

- [TEAM.md](TEAM.md) 给出五人分工、第一天任务和合并顺序。
- [ARCHITECTURE.md](ARCHITECTURE.md) 包含模块图、接口和场地调用过程。
- [TASK.md](TASK.md) 按任务书整理验收标准和最终提交清单。
