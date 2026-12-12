package edu.whu.library.event;

import edu.whu.library.BorrowRecord;

public record BorrowSucceededEvent(BorrowRecord record) {}
