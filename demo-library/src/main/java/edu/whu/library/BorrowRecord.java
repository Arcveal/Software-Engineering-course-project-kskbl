package edu.whu.library;

public record BorrowRecord(String borrowerId, String bookId, int days) {}
