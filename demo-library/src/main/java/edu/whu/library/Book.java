package edu.whu.library;

import edu.whu.library.state.AvailableState;
import edu.whu.library.state.BookState;
import java.util.Objects;

/**
 * 图书领域对象：身份、标题和当前状态。状态相关行为全部委托给 BookState，
 * 只有状态对象返回新状态时 Book 才改变。
 */
public final class Book {
    private final String id;
    private final String title;
    private BookState state = AvailableState.INSTANCE;

    public Book(String id, String title) {
        this.id = Objects.requireNonNull(id, "图书编号不能为空");
        this.title = Objects.requireNonNull(title, "图书标题不能为空");
        if (id.isBlank()) {
            throw new IllegalArgumentException("图书编号不能为空");
        }
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public String stateName() {
        return state.name();
    }

    public boolean isAvailable() {
        return state.canBorrow();
    }

    public boolean isBorrowed() {
        return state.canReturn();
    }

    public void checkout() {
        state = state.checkout();
    }

    public void restore() {
        state = state.restore();
    }

    public void markMaintenance() {
        state = state.maintain();
    }

    @Override
    public String toString() {
        return "Book[" + id + ", " + state.name() + "]";
    }
}
