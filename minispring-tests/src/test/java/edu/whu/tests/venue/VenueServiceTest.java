package edu.whu.tests.venue;

import edu.whu.venue.VenueService;
import edu.whu.venue.VenueStore;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VenueServiceTest {
    @Test
    void recordExistsBeforeNotificationAndReceiptMatchesIt() {
        var store = new VenueStore();
        var messages = new ArrayList<String>();
        var service = new VenueService(store, (recipient, body) -> {
            assertEquals(List.of("A-801:教学楼 201"), store.records());
            assertEquals("小林", recipient);
            messages.add(body);
        });
        String result = service.reserve("A-801", "教学楼 201", "小林");
        assertEquals("场地已登记:A-801:教学楼 201", result);
        assertEquals(List.of(result), messages);
    }
}
