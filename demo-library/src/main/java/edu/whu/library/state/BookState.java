package edu.whu.library.state;

/**
 * 图书状态对象。状态自己决定“当前状态允许什么操作、成功后转到哪个状态”，
 * Book 只负责调用并保存返回的新状态，避免在 Book 里写 switch。
 */
public interface BookState {
    String name();

    boolean canBorrow();

    boolean canReturn();

    /** 借出成功返回 BORROWED；状态不允许时抛出明确异常，且不改变状态。 */
    BookState checkout();

    /** 归还成功返回 AVAILABLE；状态不允许时抛出明确异常，且不改变状态。 */
    BookState restore();

    /** 置为维修状态；只有 AVAILABLE 允许。 */
    BookState maintain();
}
