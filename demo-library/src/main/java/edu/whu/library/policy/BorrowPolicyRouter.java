package edu.whu.library.policy;

import edu.whu.library.BorrowerType;
import edu.whu.minispring.annotation.Qualifier;
import java.util.Objects;

/**
 * 按每次请求的身份动态选择策略。两个实现都按 BorrowPolicy 注册，
 * 构造器参数用 @Qualifier 精确指定，避免按类型查找出现歧义。
 */
public final class BorrowPolicyRouter {
    private final BorrowPolicy studentPolicy;
    private final BorrowPolicy teacherPolicy;

    public BorrowPolicyRouter(@Qualifier("studentPolicy") BorrowPolicy studentPolicy,
                              @Qualifier("teacherPolicy") BorrowPolicy teacherPolicy) {
        this.studentPolicy = Objects.requireNonNull(studentPolicy);
        this.teacherPolicy = Objects.requireNonNull(teacherPolicy);
    }

    public BorrowPolicy select(BorrowerType type) {
        if (type == null) {
            throw new IllegalArgumentException("借阅者身份不能为空");
        }
        return type == BorrowerType.STUDENT ? studentPolicy : teacherPolicy;
    }

    public int daysFor(BorrowerType type) {
        return select(type).days();
    }
}
