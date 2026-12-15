package edu.whu.library.store;

import edu.whu.library.Book;
import edu.whu.library.BookNotFoundException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 内存图书目录。演示与测试通过 add 铺数据，借阅流程只通过 require 读取。 */
public final class BookCatalog {
    private final Map<String, Book> books = new LinkedHashMap<>();

    public BookCatalog add(Book book) {
        Objects.requireNonNull(book, "图书不能为空");
        if (books.putIfAbsent(book.id(), book) != null) {
            throw new IllegalArgumentException("图书编号重复：" + book.id());
        }
        return this;
    }

    public Book require(String bookId) {
        Book book = books.get(bookId);
        if (book == null) {
            throw new BookNotFoundException(bookId);
        }
        return book;
    }

    public List<Book> all() {
        return List.copyOf(books.values());
    }

    public int size() {
        return books.size();
    }
}
