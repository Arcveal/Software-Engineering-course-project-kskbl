package edu.whu.venue;

import edu.whu.minispring.annotation.Monitored;
import edu.whu.minispring.annotation.Qualifier;

public final class VenueService implements VenueOperations {
    private final VenueStore store;
    private final NoticeSender sender;

    public VenueService(VenueStore store, @Qualifier("emailNotice") NoticeSender sender) {
        this.store = store;
        this.sender = sender;
    }

    @Override
    @Monitored
    public String reserve(String activityId, String room, String leader) {
        String record = activityId + ":" + room;
        store.save(record);
        String receipt = "场地已登记:" + record;
        sender.send(leader, receipt);
        return receipt;
    }

    @Override
    public int getRegisteredCount() {
        return store.count();
    }
}
