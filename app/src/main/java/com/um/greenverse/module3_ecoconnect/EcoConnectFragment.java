package com.um.greenverse.module3_ecoconnect;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.um.greenverse.R;
import com.um.greenverse.core.SessionManager;
import com.um.greenverse.module3_ecoconnect.attendance.AttendanceRepository;
import com.um.greenverse.module3_ecoconnect.model.Event;
import com.um.greenverse.module3_ecoconnect.registration.RegistrationRepository;
import com.um.greenverse.module3_ecoconnect.service.EventService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class EcoConnectFragment extends Fragment {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final EventService eventService = new EventService();
    private final RegistrationRepository registrationRepo = new RegistrationRepository();
    private final AttendanceRepository attendanceRepo = new AttendanceRepository();

    private Spinner spinnerCategory, spinnerCollege;
    private Button btnUpcoming, btnMyRsvps, btnCreateEvent;
    private ProgressBar progressEvents;
    private TextView textEmptyEvents;
    private LinearLayout layoutEvents;

    private boolean showingMyRsvps = false;
    private final List<Event> allPublishedEvents = new ArrayList<>();
    private final Map<String, String> myRegistrationStatus = new HashMap<>(); // eventId -> "Registered" / "Attended"

    private final SimpleDateFormat dateTimeFormat =
            new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());

    public EcoConnectFragment() {
        // Required empty public constructor
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_eco_connect, container, false);

        spinnerCategory = view.findViewById(R.id.spinner_event_category);
        spinnerCollege = view.findViewById(R.id.spinner_event_college);
        btnUpcoming = view.findViewById(R.id.button_upcoming_events);
        btnMyRsvps = view.findViewById(R.id.button_my_rsvps);
        btnCreateEvent = view.findViewById(R.id.button_create_event);
        progressEvents = view.findViewById(R.id.progress_events);
        textEmptyEvents = view.findViewById(R.id.text_empty_events);
        layoutEvents = view.findViewById(R.id.layout_events);

        btnCreateEvent.setOnClickListener(v -> showEventDialog(null));
        btnUpcoming.setOnClickListener(v -> {
            showingMyRsvps = false;
            renderFilteredEvents();
        });
        btnMyRsvps.setOnClickListener(v -> {
            if (getCurrentUserId() == null) {
                toast("Please log in to view your RSVPs.");
                return;
            }
            showingMyRsvps = true;
            renderFilteredEvents();
        });

        AdapterView.OnItemSelectedListener filterListener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                renderFilteredEvents();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        };
        spinnerCategory.setOnItemSelectedListener(filterListener);
        spinnerCollege.setOnItemSelectedListener(filterListener);

        setupFilterSpinners(new ArrayList<>(), new ArrayList<>());
        loadEventsAndRegistrations();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (layoutEvents != null) {
            loadEventsAndRegistrations();
        }
    }

    private String getCurrentUserId() {
        if (!isAdded()) return null;
        String uid = new SessionManager(requireContext()).getUserId();
        return (uid == null || uid.trim().isEmpty()) ? null : uid.trim();
    }

    private void loadEventsAndRegistrations() {
        setLoading(true);
        // Query published events without orderBy to avoid requiring a Firestore composite index
        db.collection("events")
                .whereEqualTo("status", "Published")
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!isAdded()) return;
                    allPublishedEvents.clear();
                    Set<String> categories = new HashSet<>();
                    Set<String> colleges = new HashSet<>();

                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        Event event = doc.toObject(Event.class);
                        if (event != null) {
                            event.setEventId(doc.getId());
                            allPublishedEvents.add(event);
                            if (!TextUtils.isEmpty(event.getCategory())) {
                                categories.add(event.getCategory());
                            }
                            if (!TextUtils.isEmpty(event.getCollege())) {
                                colleges.add(event.getCollege());
                            }
                        }
                    }

                    Collections.sort(allPublishedEvents, Comparator.comparing(
                            e -> e.getStartTime() != null ? e.getStartTime().toDate() : new Date(Long.MAX_VALUE)
                    ));

                    setupFilterSpinners(new ArrayList<>(categories), new ArrayList<>(colleges));

                    String uid = getCurrentUserId();
                    if (uid == null) {
                        myRegistrationStatus.clear();
                        setLoading(false);
                        renderFilteredEvents();
                    } else {
                        registrationRepo.getUserRegistrations(uid)
                                .addOnSuccessListener(regSnap -> {
                                    if (!isAdded()) return;
                                    myRegistrationStatus.clear();
                                    for (DocumentSnapshot doc : regSnap.getDocuments()) {
                                        String eventId = doc.getString("eventId");
                                        String status = doc.getString("attendanceStatus");
                                        if (eventId != null) {
                                            myRegistrationStatus.put(eventId, status == null ? "Registered" : status);
                                        }
                                    }
                                    setLoading(false);
                                    renderFilteredEvents();
                                })
                                .addOnFailureListener(e -> {
                                    if (!isAdded()) return;
                                    setLoading(false);
                                    renderFilteredEvents();
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    setLoading(false);
                    toast("Unable to load events: " + e.getLocalizedMessage());
                });
    }

    private void setupFilterSpinners(List<String> categories, List<String> colleges) {
        if (!isAdded()) return;
        Collections.sort(categories);
        Collections.sort(colleges);

        List<String> catItems = new ArrayList<>();
        catItems.add("All Categories");
        catItems.addAll(categories);

        List<String> colItems = new ArrayList<>();
        colItems.add("All Colleges");
        colItems.addAll(colleges);

        spinnerCategory.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, catItems));
        spinnerCollege.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, colItems));
    }

    private void renderFilteredEvents() {
        if (!isAdded() || layoutEvents == null) return;
        layoutEvents.removeAllViews();

        String selectedCategory = spinnerCategory.getSelectedItem() == null
                ? "All Categories" : spinnerCategory.getSelectedItem().toString();
        String selectedCollege = spinnerCollege.getSelectedItem() == null
                ? "All Colleges" : spinnerCollege.getSelectedItem().toString();

        int shownCount = 0;
        for (Event event : allPublishedEvents) {
            if (showingMyRsvps && !myRegistrationStatus.containsKey(event.getEventId())) {
                continue;
            }
            if (!"All Categories".equals(selectedCategory)
                    && !selectedCategory.equalsIgnoreCase(event.getCategory())) {
                continue;
            }
            if (!"All Colleges".equals(selectedCollege)
                    && !selectedCollege.equalsIgnoreCase(event.getCollege())) {
                continue;
            }
            layoutEvents.addView(createEventCard(event));
            shownCount++;
        }

        textEmptyEvents.setVisibility(shownCount == 0 ? View.VISIBLE : View.GONE);
    }

    private View createEventCard(Event event) {
        View card = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_eco_event, layoutEvents, false);

        TextView tvCategory = card.findViewById(R.id.tv_event_category);
        TextView tvTitle = card.findViewById(R.id.tv_event_title);
        TextView tvObjective = card.findViewById(R.id.tv_event_objective);
        TextView tvDateTime = card.findViewById(R.id.tv_event_datetime);
        TextView tvVenue = card.findViewById(R.id.tv_event_venue);
        TextView tvCapacity = card.findViewById(R.id.tv_event_capacity);
        TextView tvStatus = card.findViewById(R.id.tv_attendance_status);
        Button btnRsvp = card.findViewById(R.id.btn_event_rsvp);
        Button btnCheckIn = card.findViewById(R.id.btn_event_checkin);
        Button btnEdit = card.findViewById(R.id.btn_event_edit);

        String collegeLabel = TextUtils.isEmpty(event.getCollege()) ? "" : " • " + event.getCollege();
        tvCategory.setText((event.getCategory() == null ? "Event" : event.getCategory()) + collegeLabel);
        tvTitle.setText(event.getEventName());
        tvObjective.setText("Objective: " + event.getDescription());

        String startStr = event.getStartTime() != null ? dateTimeFormat.format(event.getStartTime().toDate()) : "TBA";
        String endStr = event.getEndTime() != null ? dateTimeFormat.format(event.getEndTime().toDate()) : "TBA";
        tvDateTime.setText("Time: " + startStr + " - " + endStr);
        tvVenue.setText("Venue: " + event.getVenue());
        tvCapacity.setText("Participants: " + event.getRegisteredCount() + " / " + event.getCapacity());

        String uid = getCurrentUserId();
        String regStatus = myRegistrationStatus.get(event.getEventId());
        boolean isRegistered = regStatus != null;
        boolean isAttended = "Attended".equalsIgnoreCase(regStatus);

        Timestamp now = Timestamp.now();
        boolean hasStarted = event.getStartTime() != null && now.compareTo(event.getStartTime()) >= 0;
        boolean hasEnded = event.getEndTime() != null && now.compareTo(event.getEndTime()) > 0;
        boolean isFull = event.getRegisteredCount() >= event.getCapacity();

        // RSVP button state (FR 3.2)
        if (isAttended) {
            btnRsvp.setText("Registered");
            btnRsvp.setEnabled(false);
        } else if (isRegistered) {
            btnRsvp.setText("Cancel RSVP");
            btnRsvp.setEnabled(!hasEnded);
            btnRsvp.setOnClickListener(v -> cancelRsvp(event.getEventId()));
        } else {
            btnRsvp.setText(isFull ? "Full" : "RSVP");
            btnRsvp.setEnabled(!isFull && !hasStarted && !hasEnded);
            btnRsvp.setOnClickListener(v -> registerRsvp(event.getEventId()));
        }

        // Self-check-in button state (FR 3.3 & FR 3.4)
        if (isAttended) {
            tvStatus.setText("Checked in! +" + AttendanceRepository.ATTENDANCE_POINTS + " EcoPoints awarded.");
            btnCheckIn.setText("Attended");
            btnCheckIn.setEnabled(false);
        } else if (!isRegistered) {
            tvStatus.setText("RSVP first to enable self-check-in");
            btnCheckIn.setText("Check In");
            btnCheckIn.setEnabled(false);
        } else if (hasEnded) {
            tvStatus.setText("Event has ended");
            btnCheckIn.setText("Closed");
            btnCheckIn.setEnabled(false);
        } else if (!hasStarted) {
            tvStatus.setText("Check-in opens when event starts");
            btnCheckIn.setText("Check In");
            btnCheckIn.setEnabled(false);
        } else {
            tvStatus.setText("Event is live! Tap Check In to earn +" + AttendanceRepository.ATTENDANCE_POINTS + " EcoPoints.");
            btnCheckIn.setText("Check In");
            btnCheckIn.setEnabled(true);
            btnCheckIn.setOnClickListener(v -> performSelfCheckIn(event.getEventId()));
        }

        // Organizer Edit action (FR 3.1)
        if (uid != null && uid.equals(event.getOrganiserId())) {
            btnEdit.setVisibility(View.VISIBLE);
            btnEdit.setOnClickListener(v -> showEventDialog(event));
        } else {
            btnEdit.setVisibility(View.GONE);
        }

        return card;
    }

    private void registerRsvp(String eventId) {
        String uid = getCurrentUserId();
        if (uid == null) {
            toast("Please log in to RSVP.");
            return;
        }
        setLoading(true);
        registrationRepo.registerEvent(eventId, uid)
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;
                    toast("RSVP confirmed!");
                    loadEventsAndRegistrations();
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    setLoading(false);
                    toast(e.getLocalizedMessage() == null ? "RSVP failed." : e.getLocalizedMessage());
                });
    }

    private void cancelRsvp(String eventId) {
        String uid = getCurrentUserId();
        if (uid == null) return;
        setLoading(true);
        registrationRepo.cancelRegistration(eventId, uid)
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;
                    toast("RSVP cancelled.");
                    loadEventsAndRegistrations();
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    setLoading(false);
                    toast(e.getLocalizedMessage() == null ? "Cancel failed." : e.getLocalizedMessage());
                });
    }

    private void performSelfCheckIn(String eventId) {
        String uid = getCurrentUserId();
        if (uid == null) {
            toast("Please log in to check in.");
            return;
        }
        setLoading(true);
        attendanceRepo.markAttendance(eventId, uid)
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;
                    toast("Attendance recorded! +" + AttendanceRepository.ATTENDANCE_POINTS + " EcoPoints earned.");
                    loadEventsAndRegistrations();
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    setLoading(false);
                    toast(e.getLocalizedMessage() == null ? "Check-in failed." : e.getLocalizedMessage());
                });
    }

    private void showEventDialog(@Nullable Event existingEvent) {
        String uid = getCurrentUserId();
        if (uid == null) {
            toast("Please log in to create or edit an event.");
            return;
        }

        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_create_event, null);

        TextView tvDialogTitle = dialogView.findViewById(R.id.tv_dialog_event_title);
        EditText etTitle = dialogView.findViewById(R.id.et_event_title);
        EditText etCategory = dialogView.findViewById(R.id.et_event_category);
        EditText etCollege = dialogView.findViewById(R.id.et_event_college);
        EditText etDate = dialogView.findViewById(R.id.et_event_date);
        EditText etVenue = dialogView.findViewById(R.id.et_event_venue);
        EditText etCapacity = dialogView.findViewById(R.id.et_event_capacity);
        EditText etObjective = dialogView.findViewById(R.id.et_event_objective);
        ProgressBar progressSave = dialogView.findViewById(R.id.progress_save_event);
        Button btnSave = dialogView.findViewById(R.id.btn_save_event);

        final Calendar selectedStart = Calendar.getInstance();
        selectedStart.add(Calendar.HOUR_OF_DAY, 1);
        final boolean[] datePicked = {false};

        if (existingEvent != null) {
            tvDialogTitle.setText("Edit Sustainability Event");
            btnSave.setText("Save Changes");
            etTitle.setText(existingEvent.getEventName());
            etCategory.setText(existingEvent.getCategory());
            etCollege.setText(existingEvent.getCollege());
            etVenue.setText(existingEvent.getVenue());
            etCapacity.setText(String.valueOf(existingEvent.getCapacity()));
            etObjective.setText(existingEvent.getDescription());
            if (existingEvent.getStartTime() != null) {
                selectedStart.setTime(existingEvent.getStartTime().toDate());
                etDate.setText(dateTimeFormat.format(selectedStart.getTime()));
                datePicked[0] = true;
            }
        }

        etDate.setOnClickListener(v -> {
            new DatePickerDialog(requireContext(), (dp, year, month, day) -> {
                selectedStart.set(Calendar.YEAR, year);
                selectedStart.set(Calendar.MONTH, month);
                selectedStart.set(Calendar.DAY_OF_MONTH, day);

                new TimePickerDialog(requireContext(), (tp, hour, minute) -> {
                    selectedStart.set(Calendar.HOUR_OF_DAY, hour);
                    selectedStart.set(Calendar.MINUTE, minute);
                    selectedStart.set(Calendar.SECOND, 0);
                    selectedStart.set(Calendar.MILLISECOND, 0);
                    datePicked[0] = true;
                    etDate.setText(dateTimeFormat.format(selectedStart.getTime()));
                }, selectedStart.get(Calendar.HOUR_OF_DAY),
                        selectedStart.get(Calendar.MINUTE), true).show();

            }, selectedStart.get(Calendar.YEAR),
                    selectedStart.get(Calendar.MONTH),
                    selectedStart.get(Calendar.DAY_OF_MONTH)).show();
        });

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .create();

        btnSave.setOnClickListener(v -> {
            if (!datePicked[0]) {
                toast("Please select the event date and start time.");
                return;
            }
            int capacity;
            try {
                capacity = Integer.parseInt(etCapacity.getText().toString().trim());
            } catch (NumberFormatException e) {
                etCapacity.setError("Enter a valid number");
                return;
            }

            Date startDate = selectedStart.getTime();
            // Default event duration: 2 hours
            Calendar endCal = (Calendar) selectedStart.clone();
            endCal.add(Calendar.HOUR_OF_DAY, 2);

            Event event = existingEvent != null ? existingEvent : new Event();
            event.setEventName(etTitle.getText().toString().trim());
            event.setCategory(etCategory.getText().toString().trim());
            event.setCollege(etCollege.getText().toString().trim());
            event.setVenue(etVenue.getText().toString().trim());
            event.setDescription(etObjective.getText().toString().trim());
            event.setCapacity(capacity);
            event.setOrganiserId(uid);
            event.setEventDate(new Timestamp(startDate));
            event.setStartTime(new Timestamp(startDate));
            event.setEndTime(new Timestamp(endCal.getTime()));
            if (existingEvent == null) {
                event.setRegisteredCount(0);
            }

            btnSave.setEnabled(false);
            progressSave.setVisibility(View.VISIBLE);

            if (existingEvent == null) {
                eventService.createEvent(event)
                        .addOnSuccessListener(unused -> {
                            if (!isAdded()) return;
                            dialog.dismiss();
                            toast("Event published!");
                            loadEventsAndRegistrations();
                        })
                        .addOnFailureListener(e -> {
                            if (!isAdded()) return;
                            progressSave.setVisibility(View.GONE);
                            btnSave.setEnabled(true);
                            toast(e.getLocalizedMessage() == null ? "Failed to create event." : e.getLocalizedMessage());
                        });
            } else {
                eventService.updateEvent(existingEvent.getEventId(), event)
                        .addOnSuccessListener(unused -> {
                            if (!isAdded()) return;
                            dialog.dismiss();
                            toast("Event updated!");
                            loadEventsAndRegistrations();
                        })
                        .addOnFailureListener(e -> {
                            if (!isAdded()) return;
                            progressSave.setVisibility(View.GONE);
                            btnSave.setEnabled(true);
                            toast(e.getLocalizedMessage() == null ? "Failed to update event." : e.getLocalizedMessage());
                        });
            }
        });

        dialog.show();
    }

    private void setLoading(boolean loading) {
        if (progressEvents != null) {
            progressEvents.setVisibility(loading ? View.VISIBLE : View.GONE);
        }
        if (layoutEvents != null) {
            layoutEvents.setAlpha(loading ? 0.55f : 1f);
        }
    }

    private void toast(String message) {
        if (isAdded()) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        }
    }
}