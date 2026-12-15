package edu.whu.library.notification;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 任务书给定的第三方短信接口的模拟实现。
 *
 * <p>类声明和 pushText(String, String) 公开签名保持不变；不连接真实网络。</p>
 */
public final class LegacySmsClient {
    public record SmsCall(String phone, String text) {}

    private final boolean simulatedSuccess;
    private final List<SmsCall> calls = new ArrayList<>();

    public LegacySmsClient() {
        this(true);
    }

    private LegacySmsClient(boolean simulatedSuccess) {
        this.simulatedSuccess = simulatedSuccess;
    }

    /** 创建使用指定模拟返回值的客户端，供失败路径验收。 */
    public static LegacySmsClient returning(boolean simulatedSuccess) {
        return new LegacySmsClient(simulatedSuccess);
    }

    public boolean pushText(String phone, String text) {
        calls.add(new SmsCall(
                Objects.requireNonNull(phone, "手机号不能为空"),
                Objects.requireNonNull(text, "短信内容不能为空")));
        return simulatedSuccess;
    }

    public List<SmsCall> calls() {
        return List.copyOf(calls);
    }
}
