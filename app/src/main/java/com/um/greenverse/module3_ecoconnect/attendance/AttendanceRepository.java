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
    private static final String USERS = "users";
    private static final String POINT_LOGS = "point_logs";

    public static final int ATTENDANCE_POINTS = 10;

    public AttendanceRepository() {
        db = FirebaseFirestore.getInstance();
    }

    // FR 3.3 & FR 3.4: Validate date and time, then mark attendance & award EcoPoints atomically
    public Task<Void> markAttendance(String eventId, String userId) {

        DocumentReference eventRef = db.collection(EVENTS).document(eventId);
        DocumentReference registrationRef = db.collection(REGISTRATIONS)
                .document(eventId + "_" + userId);
        DocumentReference userRef = db.collection(USERS).document(userId);
        DocumentReference pointLogRef = userRef.collection(POINT_LOGS)
                .document("attendance_" + eventId);

        return db.runTransaction(transaction -> {

            DocumentSnapshot eventSnapshot = transaction.get(eventRef);
            DocumentSnapshot registrationSnapshot = transaction.get(registrationRef);
            DocumentSnapshot userSnapshot = transaction.get(userRef);
            DocumentSnapshot pointLogSnapshot = transaction.get(pointLogRef);

            // 1. Check activity existence & status
            if (!eventSnapshot.exists()) {
                throw new IllegalStateException("Activity does not exist.");
            }
            if ("Cancelled".equalsIgnoreCase(eventSnapshot.getString("status"))) {
                throw new IllegalStateException("This activity has been cancelled.");
            }

            // 2. Check registration
            if (!registrationSnapshot.exists()) {
                throw new IllegalStateException("You must register before checking in.");
            }
            if ("Attended".equalsIgnoreCase(registrationSnapshot.getString("attendanceStatus"))) {
                throw new IllegalStateException("You have already checked in to this activity.");
            }

            // 3. Validate scheduled date & time
            Timestamp startTime = eventSnapshot.getTimestamp("startTime");
            Timestamp endTime = eventSnapshot.getTimestamp("endTime");
            if (startTime == null || endTime == null) {
                throw new IllegalStateException("Activity time has not been configured.");
            }

            Timestamp currentTime = Timestamp.now();
            if (currentTime.compareTo(startTime) < 0) {
                throw new IllegalStateException("Check-in is not open yet. Please wait until the scheduled date and time.");
            }
            if (currentTime.compareTo(endTime) > 0) {
                throw new IllegalStateException("Check-in is closed because the activity has ended.");
            }

            // 4. Prevent duplicate EcoPoints
            if (pointLogSnapshot.exists()) {
                throw new IllegalStateException("EcoPoints have already been awarded for this activity.");
            }

            // 5. Check user account
            if (!userSnapshot.exists()) {
                throw new IllegalStateException("User account not found.");
            }

            Long currentPoints = userSnapshot.getLong("ecoPoints");
            long basePoints = currentPoints == null ? 0L : currentPoints;
            String eventName = eventSnapshot.getString("eventName");
            if (eventName == null || eventName.trim().isEmpty()) {
                eventName = "Campus sustainability activity";
            }

            // 6. Update attendance status
            transaction.update(
                    registrationRef,
                    "attendanceStatus", "Attended",
                    "attendedAt", currentTime,
                    "ecoPointAwarded", ATTENDANCE_POINTS
            );

            // 7. Update user's EcoPoints balance
            transaction.update(userRef, "ecoPoints", basePoints + ATTENDANCE_POINTS);

            // 8. Write point log
            Map<String, Object> logEntry = new HashMap<>();
            logEntry.put("module", "EcoConnect");
            logEntry.put("actionTitle", "Attended " + eventName);
            logEntry.put("points", ATTENDANCE_POINTS);
            logEntry.put("timestamp", currentTime);

            transaction.set(pointLogRef, logEntry);

            return null;
        });
    }
}