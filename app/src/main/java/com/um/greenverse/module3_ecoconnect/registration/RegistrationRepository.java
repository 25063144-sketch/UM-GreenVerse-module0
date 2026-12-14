
package com.um.greenverse.module3_ecoconnect.registration;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.HashMap;
import java.util.Map;

public class RegistrationRepository {

    private final FirebaseFirestore db;

    private static final String EVENTS = "events";
    private static final String REGISTRATIONS = "eventRegistrations";

    public RegistrationRepository() {
        db = FirebaseFirestore.getInstance();
    }

    // 1. Register for an event
    public Task<Void> registerEvent(String eventId, String userId) {

        DocumentReference eventRef =
                db.collection(EVENTS).document(eventId);

        // Use a deterministic ID to prevent duplicate registration
        DocumentReference registrationRef =
                db.collection(REGISTRATIONS)
                        .document(eventId + "_" + userId);

        return db.runTransaction(transaction -> {

            DocumentSnapshot eventSnapshot =
                    transaction.get(eventRef);

            DocumentSnapshot registrationSnapshot =
                    transaction.get(registrationRef);

            // Check whether event exists
            if (!eventSnapshot.exists()) {
                throw new IllegalStateException("Event does not exist.");
            }

            // Check duplicate registration
            if (registrationSnapshot.exists()) {
                throw new IllegalStateException(
                        "You have already registered for this event.");
            }

            // Check event status
            String status = eventSnapshot.getString("status");

            if (!"Published".equalsIgnoreCase(status)) {
                throw new IllegalStateException(
                        "This event is not available for registration.");
            }

            // Check event start time
            Timestamp startTime =
                    eventSnapshot.getTimestamp("startTime");

            if (startTime == null) {
                throw new IllegalStateException(
                        "Event start time has not been configured.");
            }

            if (Timestamp.now().compareTo(startTime) >= 0) {
                throw new IllegalStateException(
                        "Registration is closed because the event has started.");
            }

            // Check capacity
            Long capacity = eventSnapshot.getLong("capacity");
            Long registeredCount =
                    eventSnapshot.getLong("registeredCount");

            long maxCapacity = capacity == null ? 0 : capacity;
            long currentCount =
                    registeredCount == null ? 0 : registeredCount;

            if (maxCapacity <= 0 || currentCount >= maxCapacity) {
                throw new IllegalStateException("This event is full.");
            }

            // Create registration data
            Map<String, Object> registration = new HashMap<>();

            registration.put("registrationId", registrationRef.getId());
            registration.put("eventId", eventId);
            registration.put("userId", userId);
            registration.put("attendanceStatus", "Registered");
            registration.put("ecoPointAwarded", 0);
            registration.put("registeredAt", Timestamp.now());
            registration.put("attendedAt", null);

            transaction.set(registrationRef, registration);

            // Increase registered count
            transaction.update(
                    eventRef,
                    "registeredCount",
                    currentCount + 1
            );

            return null;
        });
    }

    // 2. Get all registrations of a user
    public Task<QuerySnapshot> getUserRegistrations(String userId) {

        return db.collection(REGISTRATIONS)
                .whereEqualTo("userId", userId)
                .get();
    }

    // 3. Get all registrations of an event
    public Task<QuerySnapshot> getEventRegistrations(String eventId) {

        return db.collection(REGISTRATIONS)
                .whereEqualTo("eventId", eventId)
                .get();
    }

    // 4. Cancel registration
    public Task<Void> cancelRegistration(
            String eventId,
            String userId) {

        DocumentReference eventRef =
                db.collection(EVENTS).document(eventId);

        DocumentReference registrationRef =
                db.collection(REGISTRATIONS)
                        .document(eventId + "_" + userId);

        return db.runTransaction(transaction -> {

            DocumentSnapshot eventSnapshot =
                    transaction.get(eventRef);

            DocumentSnapshot registrationSnapshot =
                    transaction.get(registrationRef);

            if (!registrationSnapshot.exists()) {
                throw new IllegalStateException(
                        "Registration not found.");
            }

            String attendanceStatus =
                    registrationSnapshot.getString("attendanceStatus");

            if ("Attended".equalsIgnoreCase(attendanceStatus)) {
                throw new IllegalStateException(
                        "Cannot cancel after attendance has been marked.");
            }

            // Delete registration
            transaction.delete(registrationRef);

            // Decrease registered count
            if (eventSnapshot.exists()) {

                Long registeredCount =
                        eventSnapshot.getLong("registeredCount");

                if (registeredCount != null && registeredCount > 0) {
                    transaction.update(
                            eventRef,
                            "registeredCount",
                            registeredCount - 1
                    );
                }
            }

            return null;
        });
    }
}
