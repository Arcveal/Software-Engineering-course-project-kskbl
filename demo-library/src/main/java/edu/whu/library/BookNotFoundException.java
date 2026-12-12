package edu.whu.library;

/** 借阅/归还引用了目录中不存在的图书。 */
public final class BookNotFoundException extends IllegalArgumentException {
    public BookNotFoundException(String bookId) {
        super("图书目录中没有编号为 " + bookId + " 的图书");
    }
}
