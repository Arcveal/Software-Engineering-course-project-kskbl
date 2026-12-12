package edu.whu.library.state;

import edu.whu.library.BorrowRejectedException;
import edu.whu.library.ReturnRejectedException;

public final class MaintenanceState implements BookState {
    public static final MaintenanceState INSTANCE = new MaintenanceState();

    private MaintenanceState() {}

    @Override
    public String name() {
        return "MAINTENANCE";
    }

    @Override
    public boolean canBorrow() {
        return false;
    }

    @Override
    public boolean canReturn() {
        return false;
    }

    @Override
    public BookState checkout() {
        throw new BorrowRejectedException("维修中的图书不允许借阅，当前为 MAINTENANCE");
    }

    @Override
    public BookState restore() {
        throw new ReturnRejectedException("维修中的图书没有借阅记录，不允许归还");
    }

    @Override
    public BookState maintain() {
        return this;
    }
}
