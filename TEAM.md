# 一周协作安排

## 第一天先跑通，再分支

组长先将工程骨架合入 main，告知大家基准提交。其他四人从更新后的 main 各自创建分支。若 main 仍只有初始 README，先等待骨架合入。以下以 1 号为例。

```bash
git clone https://github.com/Arcveal/Software-Engineering-course-project-kskbl.git
cd Software-Engineering-course-project-kskbl
git switch main
git pull --ff-only
git switch -c feature/ioc
mvn clean verify
```

| 成员与分支 | 第一天能交付的最小结果 | 本周负责范围与证据 |
|---|---|---|
| 1 号 feature/ioc | 用两个测试 Bean 跑通 T01、T04 | DefaultBeanFactory、作用域策略、生命周期与错误恢复，T01–08 和至少两个额外异常测试。提供核心类图及 Bean 创建时序图 |
| 2 号 feature/aop | 用本地测试接口验证 T09、T10 | aop 包、MetricsBeanFactory 和上下文中的统计接线，T09–13。提供 AOP 正常及异常时序图 |
| 3 号组长 feature/venue | 交付父工程、公共接口、场地演示及测试 | T14、V01–02、模块图、README、集成回归、汇总报告和打包 |
| 4 号 feature/library | 用记录事件的测试替身跑通学生借书 | 图书状态、借期策略、借还模板与服务，T15、L01–05。提供状态转换表和失败不变证明 |
| 5 号 feature/events | 构造 BorrowRecord 独立验证两监听器和短信返回值 | event、notification 包及 LibraryDemo 装配入口，T16–18、L06–08。提供通知切换和失败验证记录 |

测试统一放在 minispring-tests 的 edu.whu.tests 下，子包依次用 ioc、aop、venue、library、events。每人维护自己的测试，提交时附运行命令、实际结果、关键类和个人设计说明。

## 并行约定

- 1 号保留 DefaultBeanFactory 的现有调用入口，在 clear 内完成销毁。2 号负责 MiniApplicationContext 的统计改动。涉及双方的签名调整先在组内确认。
- 4 号通过 BorrowEventPublisher 发布事件，禁止直接调用具体监听器。5 号先对手工创建的事件测试。两人第一天约定测试图书编号和初始状态、通知收件人映射及消息格式，第三天接入真实服务。
- 组长维护根 pom 和公共契约。每个分支只提交相关源码与测试，用 git diff --check 自查，运行 mvn clean verify，推送自己的分支并向 main 提交 PR。由另一位成员核对测试记录后合并。不要提交 target、IDE 配置或本地凭证。

## 七天排期

| 时间 | 共同检查点 |
|---|---|
| 第 1 天 | 组长发布骨架，所有人复现场地演示，各分支交付首个测试 |
| 第 2 天 | 容器补作用域和循环依赖，代理补异常路径，图书补状态，事件补短信失败 |
| 第 3 天 | 合入 1 号，再合入 2 号，每次重跑场地测试。4、5 号先用测试替身独立验证，再对接 |
| 第 4 天 | 合入 4 号业务和 5 号装配，跑通借书、还书、短信切换，核对 L01–08 |
| 第 5 天 | 对照 TASK 补漏，冻结接口。每人提交图、模式说明、AI 修正证据与个人总结 |
| 第 6 天 | 组长汇总设计文档，另一名成员用全新解压目录执行构建并复核演示结果 |
| 第 7 天 | 仅修复阻塞问题，核实贡献比例和封面，解压最终包检查内容后提交 |
