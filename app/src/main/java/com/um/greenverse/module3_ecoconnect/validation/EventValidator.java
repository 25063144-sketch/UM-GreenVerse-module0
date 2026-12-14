
package com.um.greenverse.module3_ecoconnect.validation;

import com.um.greenverse.module3_ecoconnect.model.Event;
import com.google.firebase.Timestamp;

public class EventValidator {

    // Validate event information before saving
    public static String validateEvent(Event event) {

        // 1. Check whether event object exists
        if (event == null) {
            return "Event information cannot be empty.";
        }

        // 2. Check event name
        if (event.getEventName() == null ||
                event.getEventName().trim().isEmpty()) {
            return "Please enter an event name.";
        }

        // 3. Check description
        if (event.getDescription() == null ||
                event.getDescription().trim().isEmpty()) {
            return "Please enter an event description.";
        }

        // 4. Check category
        if (event.getCategory() == null ||
                event.getCategory().trim().isEmpty()) {
            return "Please select an event category.";
        }

        // 5. Check organiser ID
        if (event.getOrganiserId() == null ||
                event.getOrganiserId().trim().isEmpty()) {
            return "Organiser information is missing.";
        }

        // 6. Check venue
        if (event.getVenue() == null ||
                event.getVenue().trim().isEmpty()) {
            return "Please enter an event venue.";
        }

        // 7. Check event date
        if (event.getEventDate() == null) {
            return "Please select an event date.";
        }

        // 8. Check event start time
        Timestamp startTime = event.getStartTime();

        if (startTime == null) {
            return "Please enter the event start time.";
        }

        // 9. Check event end time
        Timestamp endTime = event.getEndTime();

        if (endTime == null) {
            return "Please enter the event end time.";
        }

        // 10. Check time sequence
        if (startTime.compareTo(endTime) >= 0) {
            return "Event end time must be later than start time.";
        }

        // 11. Check event capacity
        if (event.getCapacity() <= 0) {
            return "Event capacity must be greater than zero.";
        }

        // 12. Check registered count
        if (event.getRegisteredCount() < 0) {
            return "Registered count cannot be negative.";
        }

        if (event.getRegisteredCount() > event.getCapacity()) {
            return "Registered count cannot exceed event capacity.";
        }

        // All validation checks passed
        return null;
    }
}
