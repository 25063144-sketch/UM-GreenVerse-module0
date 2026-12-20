package com.um.greenverse.module3_ecoconnect.validation;

import com.google.firebase.Timestamp;
import com.um.greenverse.module3_ecoconnect.model.Event;

public class EventValidator {

    public static String validateEvent(Event event) {
        if (event == null) {
            return "Activity information cannot be empty.";
        }
        if (isBlank(event.getEventName())) {
            return "Please enter an activity title.";
        }
        if (isBlank(event.getDescription())) {
            return "Please enter an activity description.";
        }
        if (isBlank(event.getObjectives())) {
            return "Please enter activity objectives.";
        }
        if (isBlank(event.getCategory())) {
            return "Please enter an activity category.";
        }
        if (isBlank(event.getOrganiserId())) {
            return "Organiser information is missing.";
        }
        if (isBlank(event.getVenue())) {
            return "Please enter an activity venue.";
        }
        if (event.getEventDate() == null) {
            return "Please select an activity date.";
        }

        Timestamp startTime = event.getStartTime();
        Timestamp endTime = event.getEndTime();
        if (startTime == null) {
            return "Please select the start time.";
        }
        if (endTime == null) {
            return "Please select the end time.";
        }
        if (startTime.compareTo(endTime) >= 0) {
            return "End time must be later than start time.";
        }

        if (event.getCapacity() <= 0) {
            return "Maximum participants must be greater than zero.";
        }
        if (event.getRegisteredCount() < 0) {
            return "Registered count cannot be negative.";
        }
        if (event.getRegisteredCount() > event.getCapacity()) {
            return "Registered count cannot exceed capacity.";
        }

        return null;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}