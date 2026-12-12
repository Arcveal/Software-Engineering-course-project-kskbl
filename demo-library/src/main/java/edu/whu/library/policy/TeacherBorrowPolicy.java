package edu.whu.library.policy;

import edu.whu.library.BorrowerType;

public final class TeacherBorrowPolicy implements BorrowPolicy {
    public static final int DAYS = 30;

    @Override
    public BorrowerType borrowerType() {
        return BorrowerType.TEACHER;
    }

    @Override
    public int days() {
        return DAYS;
    }
}
