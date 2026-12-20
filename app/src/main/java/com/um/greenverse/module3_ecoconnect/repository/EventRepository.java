package com.um.greenverse.module3_ecoconnect.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.DocumentSnapshot;
import com.um.greenverse.module3_ecoconnect.model.Event;
import com.google.firebase.firestore.DocumentReference;

import java.util.HashMap;
import java.util.Map;

public class EventRepository {

    private final FirebaseFirestore db;
    private static final String COLLECTION = "events";

    public EventRepository() {
        db = FirebaseFirestore.getInstance();
    }

    // 1. Create a new event
    public Task<Void> saveEvent(Event event) {

        String eventId = db.collection(COLLECTION).document().getId();

        event.setEventId(eventId);

        Timestamp now = Timestamp.now();
        event.setCreatedAt(now);
        event.setUpdatedAt(now);

        return db.collection(COLLECTION)
                .document(eventId)
                .set(event);
    }

    // 2. Retrieve all published events
    public Task<QuerySnapshot> getAllEvents() {

        return db.collection(COLLECTION)
                .whereEqualTo("status", "Published")
                .orderBy("eventDate", Query.Direction.ASCENDING)
                .get();
    }

    // 3. Retrieve events by category
    public Task<QuerySnapshot> getEventsByCategory(String category) {

        return db.collection(COLLECTION)
                .whereEqualTo("status", "Published")
                .whereEqualTo("category", category)
                .orderBy("eventDate", Query.Direction.ASCENDING)
                .get();
    }

    // 4. Retrieve an event by its ID
    public Task<DocumentSnapshot> getEventById(String eventId) {

        return db.collection(COLLECTION)
                .document(eventId)
                .get();
    }

    // 5. Retrieve events created by a specific organizer
    public Task<QuerySnapshot> getEventsByOrganiser(String organiserId) {

        return db.collection(COLLECTION)
                .whereEqualTo("organiserId", organiserId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get();
    }
    // 6. Update an existing event
    public Task<Void> updateEvent(String eventId, Event event) {

        DocumentReference eventRef = db.collection(COLLECTION)
                .document(eventId);

        return db.runTransaction(transaction -> {

            DocumentSnapshot snapshot = transaction.get(eventRef);

            if (!snapshot.exists()) {
                throw new IllegalStateException("Event does not exist.");
            }

            Long registeredCount = snapshot.getLong("registeredCount");

            long currentCount = registeredCount == null
                    ? 0 : registeredCount;

            if (event.getCapacity() < currentCount) {
                throw new IllegalStateException(
                        "Capacity cannot be less than the current registered count."
                );
            }

            Map<String, Object> updates = new HashMap<>();

            updates.put("eventName", event.getEventName());
            updates.put("description", event.getDescription());
            updates.put("category", event.getCategory());
            updates.put("college", event.getCollege());
            updates.put("venue", event.getVenue());
            updates.put("eventDate", event.getEventDate());
            updates.put("startTime", event.getStartTime());
            updates.put("endTime", event.getEndTime());
            updates.put("capacity", event.getCapacity());
            updates.put("updatedAt", Timestamp.now());

            transaction.update(eventRef, updates);

            return null;
        });
    }

    // 7.Update event status
    public Task<Void> updateEventStatus(
            String eventId,
            String status) {

        return db.collection(COLLECTION)
                .document(eventId)
                .update(
                        "status", status,
                        "updatedAt", Timestamp.now()
                );
    }

    // 8. Cancel an event
    public Task<Void> cancelEvent(String eventId) {

        Map<String, Object> updates = new HashMap<>();

        updates.put("status", "Cancelled");
        updates.put("updatedAt", Timestamp.now());

        return db.collection(COLLECTION)
                .document(eventId)
                .update(updates);
    }
}
