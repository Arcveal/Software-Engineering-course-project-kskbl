package edu.whu.library;

public record BorrowRequest(String borrowerId, BorrowerType type, String bookId) {}
