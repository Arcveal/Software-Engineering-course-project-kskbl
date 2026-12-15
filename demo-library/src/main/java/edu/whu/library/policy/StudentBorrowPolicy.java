package edu.whu.library.policy;

import edu.whu.library.BorrowerType;

public final class StudentBorrowPolicy implements BorrowPolicy {
    public static final int DAYS = 14;

    @Override
    public BorrowerType borrowerType() {
        return BorrowerType.STUDENT;
    }

    @Override
    public int days() {
        return DAYS;
    }
}
