# 借阅事件、通知与短信适配

本说明对应5号成员负责的 `feature/events` 分支。当前提交只新增事件、通知和短信适配代码及测试，不修改容器、场地登记或4号负责的借阅规则。

## 职责边界

- 4号在借阅状态已变为 `BORROWED` 且记录已追加后，调用一次 `BorrowEventPublisher.publish(...)`。
- 5号通过 `BorrowSucceededEvent.record()` 读取借阅者、图书和借期，不修改现有事件或领域记录接口。
- 电话号码和邮箱由通知侧的 `BorrowerRecipientDirectory` 按借阅者编号查找，不写入 `BorrowRequest` 或 `BorrowRecord`。
- 通知渠道统一实现 `NoticeSender`。模拟邮件直接记录通知；短信由 `SmsNoticeAdapter` 转换为对 `LegacySmsClient.pushText(...)` 的调用。

## 执行过程

```text
LibraryBorrowWorkflow
  -> SynchronousBorrowEventPublisher.publish(event)
      -> BorrowNotificationListener
          -> BorrowerRecipientDirectory.require(borrowerId)
          -> NoticeSender.send(recipient, message)
      -> BorrowAuditListener
          -> 保存 BorrowSucceededEvent
```

事件按注册顺序同步分发。若某个监听器抛出运行时异常，发布器仍会调用剩余监听器，最后再抛出最先发生的异常；后续异常保存在 suppressed 列表中。

模拟短信客户端调用一次 `pushText(phone, text)`。返回 `false` 时，`SmsNoticeAdapter` 抛出 `NotificationDeliveryException`。此异常发生在借阅成功事件发布阶段，借阅记录不回滚，符合任务书不作复杂补偿的限制。

## 通知消息

`BorrowNotificationListener.messageFor(record)` 当前生成：

```text
借阅成功:借阅者=S-001,图书=B-001,借期=14天
```

该格式不是公共接口。如果小组统一了其他格式，只需修改这一处和对应断言。

## 后续装配

4号 PR 合并后，`LibraryDemo` 应先注册借阅相关 Bean，再注册本模块 Bean。每个演示容器只注册一种 `NoticeSender`，避免按类型解析出现歧义。

邮件演示：

```java
context.register("recipientDirectory", BorrowerRecipientDirectory.class, SINGLETON);
context.register("noticeSender", RecordingNoticeSender.class, SINGLETON);
context.register("notificationListener", BorrowNotificationListener.class, SINGLETON);
context.register("auditListener", BorrowAuditListener.class, SINGLETON);
context.register("eventPublisher", SynchronousBorrowEventPublisher.class, SINGLETON);
```

短信演示将 `noticeSender` 替换为 `SmsNoticeAdapter`，并注册其依赖：

```java
context.register("smsClient", LegacySmsClient.class, SINGLETON);
context.register("noticeSender", SmsNoticeAdapter.class, SINGLETON);
```

启动容器后，在实际借阅前完成收件人配置和监听器注册：

```java
BorrowerRecipientDirectory recipients =
        context.getBean(BorrowerRecipientDirectory.class);
recipients.register("S-001", "13800000001");

SynchronousBorrowEventPublisher publisher =
        context.getBean(SynchronousBorrowEventPublisher.class);
publisher.addListener(context.getBean(BorrowNotificationListener.class));
publisher.addListener(context.getBean(BorrowAuditListener.class));
```

`SynchronousBorrowEventPublisher` 使用无参构造器和显式 `addListener(...)`，避免向容器引入当前不支持的集合注入。

## 自动化验证

测试位于 `minispring-tests/src/test/java/edu/whu/tests/events`：

| 测试 | 验证内容 |
|---|---|
| `SmsNoticeAdapterTest.t17_...` | 手机号和消息传给第三方接口，且只调用一次 |
| `SmsNoticeAdapterTest.l08_...` | 第三方返回 `false` 时抛出明确异常 |
| `BorrowEventListenerTest.t16_...` | 一次成功事件触发通知和审计各一次 |
| `BorrowEventListenerTest.t17_...` | 切换短信渠道不改变事件、监听器和审计逻辑 |
| `BorrowEventListenerTest.notificationFailure...` | 通知失败传播给调用者，同时审计仍收到事件 |
| `BorrowEventListenerTest.noEvent...` | 不发布事件时两个监听器均不触发 |

## 设计模式证据

- 观察者模式：`SynchronousBorrowEventPublisher` 管理监听器，`BorrowNotificationListener` 和 `BorrowAuditListener` 独立处理同一成功事件。
- 适配器模式：`SmsNoticeAdapter` 把 `NoticeSender.send(recipient, message)` 转换为 `LegacySmsClient.pushText(phone, text)`，无需修改第三方客户端或借阅流程。
