package com.um.greenverse.module3_ecoconnect.service;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import com.um.greenverse.module3_ecoconnect.model.Event;
import com.um.greenverse.module3_ecoconnect.repository.EventRepository;
import com.um.greenverse.module3_ecoconnect.validation.EventValidator;

public class EventService {

    private final EventRepository eventRepository;

    public EventService() {
        eventRepository = new EventRepository();
    }

    // 1. Create a new event
    public Task<Void> createEvent(Event event) {

        String error = EventValidator.validateEvent(event);

        if (error != null) {
            return Tasks.forException(
                    new IllegalArgumentException(error)
            );
        }
        event.setStatus("Published");
        return eventRepository.saveEvent(event);
    }

    // 2. Update an existing event
    public Task<Void> updateEvent(String eventId, Event event) {

        if (eventId == null || eventId.trim().isEmpty()) {
            return Tasks.forException(
                    new IllegalArgumentException(
                            "Event ID cannot be empty.")
            );
        }

        String error = EventValidator.validateEvent(event);

        if (error != null) {
            return Tasks.forException(
                    new IllegalArgumentException(error)
            );
        }

        event.setEventId(eventId);

        return eventRepository.updateEvent(eventId, event);
    }

    // 4. Publish an event
    public Task<Void> publishEvent(String eventId) {

        if (eventId == null || eventId.trim().isEmpty()) {
            return Tasks.forException(
                    new IllegalArgumentException(
                            "Event ID cannot be empty.")
            );
        }

        return eventRepository.updateEventStatus(
                eventId,
                "Published"
        );
    }

    // 5. Save an event as draft
    public Task<Void> saveDraft(Event event) {

        String error = EventValidator.validateEvent(event);

        if (error != null) {
            return Tasks.forException(
                    new IllegalArgumentException(error)
            );
        }

        event.setStatus("Draft");

        return eventRepository.saveEvent(event);
    }

    // 3. Cancel an event
    public Task<Void> cancelEvent(String eventId) {

        if (eventId == null || eventId.trim().isEmpty()) {
            return Tasks.forException(
                    new IllegalArgumentException(
                            "Event ID cannot be empty.")
            );
        }

        return eventRepository.cancelEvent(eventId);
    }
}
