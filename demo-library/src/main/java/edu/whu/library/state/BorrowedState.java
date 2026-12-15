package edu.whu.library.state;

import edu.whu.library.BorrowRejectedException;

public final class BorrowedState implements BookState {
    public static final BorrowedState INSTANCE = new BorrowedState();

    private BorrowedState() {}

    @Override
    public String name() {
        return "BORROWED";
    }

    @Override
    public boolean canBorrow() {
        return false;
    }

    @Override
    public boolean canReturn() {
        return true;
    }

    @Override
    public BookState checkout() {
        throw new BorrowRejectedException("仅 AVAILABLE 图书允许借阅，当前为 BORROWED");
    }

    @Override
    public BookState restore() {
        return AvailableState.INSTANCE;
    }

    @Override
    public BookState maintain() {
        throw new BorrowRejectedException("已借出的图书不能转为维修，当前为 BORROWED");
    }
}
