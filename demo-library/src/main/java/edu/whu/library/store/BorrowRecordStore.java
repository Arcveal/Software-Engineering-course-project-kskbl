package edu.whu.library.store;

import edu.whu.library.BorrowRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 内存借阅记录。只有成功借阅才会追加，失败路径不得调用 append。 */
public final class BorrowRecordStore {
    private final List<BorrowRecord> records = new ArrayList<>();

    public BorrowRecord append(BorrowRecord record) {
        records.add(Objects.requireNonNull(record, "借阅记录不能为空"));
        return record;
    }

    public List<BorrowRecord> records() {
        return List.copyOf(records);
    }

    public int count() {
        return records.size();
    }
}
