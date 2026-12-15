package edu.whu.library.state;

import edu.whu.library.ReturnRejectedException;

public final class AvailableState implements BookState {
    public static final AvailableState INSTANCE = new AvailableState();

    private AvailableState() {}

    @Override
    public String name() {
        return "AVAILABLE";
    }

    @Override
    public boolean canBorrow() {
        return true;
    }

    @Override
    public boolean canReturn() {
        return false;
    }

    @Override
    public BookState checkout() {
        return BorrowedState.INSTANCE;
    }

    @Override
    public BookState restore() {
        throw new ReturnRejectedException("仅 BORROWED 图书允许归还，当前为 AVAILABLE");
    }

    @Override
    public BookState maintain() {
        return MaintenanceState.INSTANCE;
    }
}
