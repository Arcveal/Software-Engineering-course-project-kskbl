package edu.whu.library.policy;

import edu.whu.library.BorrowerType;

/** 借期策略：不同身份对应不同的借阅天数。 */
public interface BorrowPolicy {
    BorrowerType borrowerType();

    int days();
}
