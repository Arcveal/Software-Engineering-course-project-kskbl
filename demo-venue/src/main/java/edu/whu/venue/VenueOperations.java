package edu.whu.venue;

public interface VenueOperations {
    String reserve(String activityId, String room, String leader);
    int getRegisteredCount();
}
