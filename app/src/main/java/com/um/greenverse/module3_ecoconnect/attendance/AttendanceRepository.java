
package com.um.greenverse.module3_ecoconnect.attendance;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class AttendanceRepository {

    private final FirebaseFirestore db;

    private static final String EVENTS = "events";
    private static final String REGISTRATIONS = "eventRegistrations";
    private static final String POINT_TRANSACTIONS = "pointTransactions";
    private static final String USERS = "users";

    private static final int ATTENDANCE_POINTS = 10;

    public AttendanceRepository() {
        db = FirebaseFirestore.getInstance();
    }

    // Mark attendance and award EcoPoints
    public Task<Void> markAttendance(String eventId, String userId) {

        DocumentReference eventRef =
                db.collection(EVENTS).document(eventId);

        DocumentReference registrationRef =
                db.collection(REGISTRATIONS)
                        .document(eventId + "_" + userId);

        DocumentReference userRef =
                db.collection(USERS).document(userId);

        DocumentReference pointTransactionRef =
                db.collection(POINT_TRANSACTIONS)
                        .document("attendance_" + eventId + "_" + userId);

        return db.runTransaction(transaction -> {

            // Read all required documents first
            DocumentSnapshot eventSnapshot =
                    transaction.get(eventRef);

            DocumentSnapshot registrationSnapshot =
                    transaction.get(registrationRef);

            DocumentSnapshot userSnapshot =
                    transaction.get(userRef);

            DocumentSnapshot pointSnapshot =
                    transaction.get(pointTransactionRef);

            // 1. Check event
            if (!eventSnapshot.exists()) {
                throw new IllegalStateException("Event does not exist.");
            }

            String eventStatus =
                    eventSnapshot.getString("status");

            if ("Cancelled".equalsIgnoreCase(eventStatus)) {
                throw new IllegalStateException(
                        "This event has been cancelled.");
            }

            // 2. Check registration
            if (!registrationSnapshot.exists()) {
                throw new IllegalStateException(
                        "You must register before marking attendance.");
            }

            String attendanceStatus =
                    registrationSnapshot.getString("attendanceStatus");

            if ("Attended".equalsIgnoreCase(attendanceStatus)) {
                throw new IllegalStateException(
                        "Attendance has already been marked.");
            }

            // 3. Validate event time
            Timestamp startTime =
                    eventSnapshot.getTimestamp("startTime");

            Timestamp endTime =
                    eventSnapshot.getTimestamp("endTime");

            if (startTime == null || endTime == null) {
                throw new IllegalStateException(
                        "Event time has not been configured.");
            }

            Timestamp currentTime = Timestamp.now();

            if (currentTime.compareTo(startTime) < 0) {
                throw new IllegalStateException(
                        "The event has not started yet.");
            }

            if (currentTime.compareTo(endTime) > 0) {
                throw new IllegalStateException(
                        "The event has already ended.");
            }

            // 4. Check previous point transaction
            if (pointSnapshot.exists()) {
                throw new IllegalStateException(
                        "EcoPoints have already been awarded.");
            }

            // 5. Check user account
            if (!userSnapshot.exists()) {
                throw new IllegalStateException(
                        "User account not found.");
            }

            Long currentPoints =
                    userSnapshot.getLong("ecoPoints");

            if (currentPoints == null) {
                currentPoints = 0L;
            }

            // 6. Update attendance
            transaction.update(
                    registrationRef,
                    "attendanceStatus", "Attended",
                    "attendedAt", currentTime,
                    "ecoPointAwarded", ATTENDANCE_POINTS
            );

            // 7. Update user's EcoPoints
            transaction.update(
                    userRef,
                    "ecoPoints",
                    currentPoints + ATTENDANCE_POINTS
            );

            // 8. Create point transaction record
            Map<String, Object> pointData = new HashMap<>();

            pointData.put(
                    "transactionId",
                    pointTransactionRef.getId()
            );

            pointData.put("userId", userId);
            pointData.put("activityType", "Event Attendance");
            pointData.put("referenceId", eventId);
            pointData.put("pointEarned", ATTENDANCE_POINTS);
            pointData.put(
                    "description",
                    "Attended campus sustainability event"
            );
            pointData.put("createdAt", currentTime);

            transaction.set(pointTransactionRef, pointData);

            return null;
        });
    }
}
