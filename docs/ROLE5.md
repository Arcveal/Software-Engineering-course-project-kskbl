# 5号模块设计说明与验收记录

## 1. 完成范围

本模块负责借阅成功事件、通知与审计监听器、模拟邮件、短信适配器以及图书借阅演示的最终装配。本次完成内容如下：

- `BorrowSucceededListener`：统一的借阅成功监听器接口。
- `SynchronousBorrowEventPublisher`：同步维护并通知监听器，重复登记同一实例不会重复投递。
- `BorrowNotificationListener`：把事件转换成发给借阅者的通知。
- `BorrowAuditListener`：保存成功事件供审计查询。
- `BorrowerRecipientDirectory`：在通知侧按借阅者编号查找手机号或邮箱。
- `RecordingNoticeSender`：内存模拟邮件发送器。
- `LegacySmsClient`、`SmsNoticeAdapter`：短信第三方接口及适配器。
- `NotificationDeliveryException`：第三方返回 `false` 时的明确异常。
- `LibraryEventConfiguration`：真实容器中的邮件/短信装配入口。
- `LibraryDemo`：注册真实借阅业务、配置收件人、接入监听器并运行两套演示。

借阅状态、借期策略、记录存储和借阅工作流仍由4号模块负责；本模块不复制或改写这些规则。

## 2. 四模型说明

### 问题模型

借阅成功后必须同步通知借阅者并留下审计记录。借阅主流程不应依赖具体邮件、短信客户端或审计存储。第三方 `LegacySmsClient` 的 `pushText(String phone, String text)` 与系统统一的 `NoticeSender.send(String recipient, String message)` 不兼容，而且不能修改第三方类。

### 计算模型

| 输入与当前状态 | 规则 | 结果 |
|---|---|---|
| 图书为 `AVAILABLE`，身份为学生 | 状态修改和记录追加成功 | 生成14天借阅记录，发布一个成功事件 |
| 图书为 `AVAILABLE`，身份为教师 | 状态修改和记录追加成功 | 生成30天借阅记录，发布一个成功事件 |
| 图书为 `BORROWED` 或 `MAINTENANCE` | 借阅前置校验失败 | 状态、记录、通知和审计均不增加 |
| 收到一个成功事件 | 同步通知全部已登记监听器 | 通知监听器生成一条消息，审计监听器保存事件 |
| 短信客户端返回 `true` | 适配器正常返回 | 保留一条第三方调用记录 |
| 短信客户端返回 `false` | 适配器把失败映射为异常 | 抛出 `NotificationDeliveryException`，不伪造成功 |

借阅者编号到联系方式的映射属于通知侧规则，因此领域记录只保存借阅者编号、图书编号和天数。

### 执行模型

```text
LibraryDemo 注册组件并启动容器
  -> 配置 BorrowerRecipientDirectory
  -> attachEventListeners 注册通知监听器和审计监听器
  -> 从容器按 LibraryOperations 接口获取代理
  -> LibraryService.borrow
      -> LibraryBorrowWorkflow 修改状态、追加记录
      -> publisher.publish(new BorrowSucceededEvent(record))
          -> BorrowNotificationListener
              -> 查询收件人
              -> NoticeSender.send
                  -> 邮件：RecordingNoticeSender
                  -> 短信：SmsNoticeAdapter -> LegacySmsClient.pushText
          -> BorrowAuditListener 保存事件
```

事件按注册顺序同步分发。若通知监听器抛出运行时异常，发布器仍调用审计监听器，随后把最先发生的异常抛给调用者。通知发生在借阅状态和记录更新之后，任务书不要求对通知失败执行回滚。

### 结构模型

```mermaid
flowchart LR
    W[LibraryBorrowWorkflow] -->|依赖接口| P[BorrowEventPublisher]
    P -.实现.-> S[SynchronousBorrowEventPublisher]
    S --> L1[BorrowNotificationListener]
    S --> L2[BorrowAuditListener]
    L1 --> R[BorrowerRecipientDirectory]
    L1 -->|依赖接口| N[NoticeSender]
    N -.实现.-> E[RecordingNoticeSender]
    N -.实现.-> A[SmsNoticeAdapter]
    A --> X[LegacySmsClient]
```

运行时对象由 `MiniApplicationContext` 创建、缓存和注入。`LibraryOperations` 的 `borrow` 标有 `@Monitored`，因此对外调用经过 JDK 接口代理。

## 3. 设计模式应用矩阵

| 模式 | 问题 | 关键类与接口 | 关键方法 | 选择理由 | 替代方案的代价 | 验证证据 |
|---|---|---|---|---|---|---|
| 观察者模式 | 借阅成功后需要分别通知借阅者和记录审计，主流程不应依赖具体监听器 | `BorrowEventPublisher`、`SynchronousBorrowEventPublisher`、`BorrowSucceededListener` | `publish`、`addListener`、`onBorrowSucceeded` | 发布者只依赖统一监听器接口，通知和审计可以独立变化 | 在借阅流程直接调用邮件和审计会使业务依赖具体渠道，新增处理者需修改主流程 | `BorrowEventListenerTest`、`LibraryFlowIntegrationTest.t16_*` |
| 适配器模式 | 短信第三方接口的方法名、返回值与系统 `NoticeSender` 协议不同 | `NoticeSender`、`SmsNoticeAdapter`、`LegacySmsClient` | `send`、`pushText` | 把变化限制在适配器内，借阅流程和监听器只认识 `NoticeSender` | 修改第三方类违反限制；让监听器直接依赖短信客户端会降低渠道可替换性 | `SmsNoticeAdapterTest`、`LibraryFlowIntegrationTest.t18_l06_l07_*` |

## 4. 设计决策记录

### 决策一：通过事件接口连接借阅流程和通知审计

借阅流程只依赖 `BorrowEventPublisher`，`LibraryDemo` 再显式注册通知和审计监听器。这样可以独立测试两种监听器，并由 `LibraryEventConfiguration` 在邮件和短信渠道之间切换。

被放弃的方案是在 `LibraryBorrowWorkflow.afterBorrow` 中直接调用邮件发送器和审计存储器。该方案初期代码更少，但会把借阅业务与通知渠道绑定，也破坏5号与4号的职责边界。

### 决策二：组合并适配不可修改的短信客户端

`SmsNoticeAdapter` 组合 `LegacySmsClient`，把手机号作为收件人、通知文本作为短信内容调用 `pushText`，并在返回 `false` 时抛出异常。没有修改第三方类来直接实现 `NoticeSender`，因此第三方返回值和接口变化被限制在适配器内。

通知失败发生在借阅已成功并写入记录之后，所以系统保留借阅结果并向调用者报告通知异常。任务书明确不要求为通知失败实现回滚或复杂补偿。

## 5. 测试结果

测试环境：Windows、OpenJDK 21、Maven 3.9.11、JUnit 5。

执行命令：

```powershell
mvn clean verify
```

2026-12-15 在合并1号、4号代码后的 `main` 上执行结果：

```text
BUILD SUCCESS
Tests run: 41, Failures: 0, Errors: 0, Skipped: 0
```

其中5号事件模块共12项测试：

- `BorrowEventListenerTest`：5项，验证事件分发、通知失败传播、无事件不触发及监听器登记幂等。
- `SmsNoticeAdapterTest`：2项，验证短信参数、调用次数和 `false` 异常映射。
- `LibraryEventConfigurationTest`：2项，验证真实容器中的邮件和短信装配。
- `LibraryFlowIntegrationTest`：3项，验证真实借阅成功、失败不变以及短信与 AOP 联合流程。

`LibraryDemo` 实际运行结果：邮件和短信两种渠道均生成 `BorrowRecord[S-001, B-001, 14天]`，图书状态变为 `BORROWED`，审计事件数为1，调用轨迹依次为 `log-enter → timer-start → target → timer-end → log-exit`。

## 6. 已知限制

- 只发布借阅成功事件，归还操作不发布本事件。
- 数据、通知、审计事件和短信调用都保存在内存中，退出程序后清空。
- 不接入真实邮件或短信网络，不保存密钥。
- 事件同步分发，不要求多线程并发控制。
- 通知发送在借阅成功后执行；发送失败不撤销状态和借阅记录。
- 短信返回 `false` 的集成风险由适配器单元测试隔离验证，不要求借阅业务补偿。

## 7. 个人身份与 AI 使用说明

AI Coding Agent 用于辅助梳理事件与适配需求、生成候选类和测试骨架，并检查公共接口是否被修改。合入前通过代码差异、真实容器测试、mvn clean verify 结果和两套演示输出进行核对；实际通过项与未执行项以测试报告为准。提交前请本人补充使用的具体工具名称和人工修正实例。

## 8. 个人总结草稿

姓名：叶祺超

学号：2024302111376

个人贡献率：待小组统一协商后填写，全组贡献率合计应为100%。

个人总结表述：

> 我负责事件通知、审计、短信适配和借阅演示装配。实现过程中重点处理了两个边界：借阅记录不携带电话号码，而由通知模块维护收件人映射；第三方短信接口不能修改，因此通过适配器转换协议并显式处理失败。联合测试让我认识到，接口正确只是第一步，还需要用真实容器、真实借阅流程和失败场景验证组件是否协作正常。后续我会继续检查通知失败后的状态语义，并确保设计说明与实际代码、测试结果一致。

该总结需由本人核对并补充真实体会。贡献率和具体 AI 工具名称由本人及小组确认后填写，本文件不代替个人确认。
