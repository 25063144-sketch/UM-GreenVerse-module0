package com.um.greenverse.module3_ecoconnect;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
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
import androidx.core.content.ContextCompat;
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
    private Button btnExplore, btnMyActivities, btnCreateEvent;
    private ProgressBar progressEvents;
    private TextView textEmptyEvents;
    private LinearLayout layoutEvents;

    private boolean showingMyActivities = false;
    private String selectedCategoryFilter = "All Categories";
    private String selectedCollegeFilter = "All Colleges";

    private final List<Event> allPublishedEvents = new ArrayList<>();
    private final Map<String, String> myRegistrationStatus = new HashMap<>(); // eventId -> "Registered" / "Attended"

    private final SimpleDateFormat dateTimeFormat =
            new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
    private final SimpleDateFormat timeOnlyFormat =
            new SimpleDateFormat("HH:mm", Locale.getDefault());

    public EcoConnectFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_eco_connect, container, false);

        spinnerCategory = view.findViewById(R.id.spinner_event_category);
        spinnerCollege = view.findViewById(R.id.spinner_event_college);
        btnExplore = view.findViewById(R.id.button_explore_activities);
        btnMyActivities = view.findViewById(R.id.button_my_activities);
        btnCreateEvent = view.findViewById(R.id.button_create_event);
        progressEvents = view.findViewById(R.id.progress_events);
        textEmptyEvents = view.findViewById(R.id.text_empty_events);
        layoutEvents = view.findViewById(R.id.layout_events);

        btnCreateEvent.setOnClickListener(v -> showEventDialog(null));

        btnExplore.setOnClickListener(v -> {
            showingMyActivities = false;
            updateTabStyles();
            renderFilteredEvents();
        });

        btnMyActivities.setOnClickListener(v -> {
            if (getCurrentUserId() == null) {
                toast("Please log in to view My Activities.");
                return;
            }
            showingMyActivities = true;
            updateTabStyles();
            renderFilteredEvents();
        });

        AdapterView.OnItemSelectedListener filterListener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                if (parent == spinnerCategory && parent.getSelectedItem() != null) {
                    selectedCategoryFilter = parent.getSelectedItem().toString();
                } else if (parent == spinnerCollege && parent.getSelectedItem() != null) {
                    selectedCollegeFilter = parent.getSelectedItem().toString();
                }
                renderFilteredEvents();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };
        spinnerCategory.setOnItemSelectedListener(filterListener);
        spinnerCollege.setOnItemSelectedListener(filterListener);

        updateTabStyles();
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

    private void updateTabStyles() {
        if (!isAdded()) return;
        int green = ContextCompat.getColor(requireContext(), R.color.greenverse_green);
        int white = Color.WHITE;
        int grayBg = Color.parseColor("#E8F5E9");

        if (showingMyActivities) {
            btnMyActivities.setBackgroundTintList(ColorStateList.valueOf(green));
            btnMyActivities.setTextColor(white);
            btnExplore.setBackgroundTintList(ColorStateList.valueOf(grayBg));
            btnExplore.setTextColor(green);
        } else {
            btnExplore.setBackgroundTintList(ColorStateList.valueOf(green));
            btnExplore.setTextColor(white);
            btnMyActivities.setBackgroundTintList(ColorStateList.valueOf(grayBg));
            btnMyActivities.setTextColor(green);
        }
    }

    private String getCurrentUserId() {
        if (!isAdded()) return null;
        String uid = new SessionManager(requireContext()).getUserId();
        return (uid == null || uid.trim().isEmpty()) ? null : uid.trim();
    }

    private void loadEventsAndRegistrations() {
        setLoading(true);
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
                    toast("Unable to load activities: " + e.getLocalizedMessage());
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

        int catIndex = catItems.indexOf(selectedCategoryFilter);
        spinnerCategory.setSelection(Math.max(0, catIndex));

        int colIndex = colItems.indexOf(selectedCollegeFilter);
        spinnerCollege.setSelection(Math.max(0, colIndex));
    }

    private void renderFilteredEvents() {
        if (!isAdded() || layoutEvents == null) return;
        layoutEvents.removeAllViews();

        String uid = getCurrentUserId();
        Timestamp now = Timestamp.now();

        int shownCount = 0;
        for (Event event : allPublishedEvents) {
            boolean isCreator = uid != null && uid.equals(event.getOrganiserId());
            boolean isRegistered = myRegistrationStatus.containsKey(event.getEventId());
            boolean hasEnded = event.getEndTime() != null && now.compareTo(event.getEndTime()) > 0;

            if (showingMyActivities) {
                if (!isCreator && !isRegistered) {
                    continue;
                }
            } else {
                if (hasEnded) {
                    continue;
                }
            }

            if (!"All Categories".equals(selectedCategoryFilter)
                    && !selectedCategoryFilter.equalsIgnoreCase(event.getCategory())) {
                continue;
            }
            if (!"All Colleges".equals(selectedCollegeFilter)
                    && !selectedCollegeFilter.equalsIgnoreCase(event.getCollege())) {
                continue;
            }

            layoutEvents.addView(createEventCard(event));
            shownCount++;
        }

        textEmptyEvents.setText(showingMyActivities
                ? "You have not created or registered for any activities yet."
                : "No upcoming activities yet. Upload one to rally your campus!");
        textEmptyEvents.setVisibility(shownCount == 0 ? View.VISIBLE : View.GONE);
    }

    private View createEventCard(Event event) {
        View card = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_eco_event, layoutEvents, false);

        TextView tvCategory = card.findViewById(R.id.tv_event_category);
        TextView tvTitle = card.findViewById(R.id.tv_event_title);
        TextView tvDescription = card.findViewById(R.id.tv_event_description);
        TextView tvObjective = card.findViewById(R.id.tv_event_objective);
        TextView tvDateTime = card.findViewById(R.id.tv_event_datetime);
        TextView tvVenue = card.findViewById(R.id.tv_event_venue);
        TextView tvCapacity = card.findViewById(R.id.tv_event_capacity);
        TextView tvStatus = card.findViewById(R.id.tv_attendance_status);
        Button btnRegister = card.findViewById(R.id.btn_event_register);
        Button btnCheckIn = card.findViewById(R.id.btn_event_checkin);
        Button btnEdit = card.findViewById(R.id.btn_event_edit);

        String uid = getCurrentUserId();
        boolean isCreator = uid != null && uid.equals(event.getOrganiserId());

        String collegeLabel = TextUtils.isEmpty(event.getCollege()) ? "" : " • " + event.getCollege();
        String creatorBadge = isCreator ? " • Uploaded by You" : "";
        tvCategory.setText((event.getCategory() == null ? "Activity" : event.getCategory()) + collegeLabel + creatorBadge);
        tvTitle.setText(event.getEventName());
        tvDescription.setText(event.getDescription());

        if (!TextUtils.isEmpty(event.getObjectives())) {
            tvObjective.setVisibility(View.VISIBLE);
            tvObjective.setText("Objectives: " + event.getObjectives());
        } else {
            tvObjective.setVisibility(View.GONE);
        }

        String startStr = event.getStartTime() != null ? dateTimeFormat.format(event.getStartTime().toDate()) : "TBA";
        String endStr = event.getEndTime() != null ? timeOnlyFormat.format(event.getEndTime().toDate()) : "TBA";
        tvDateTime.setText("Schedule: " + startStr + " - " + endStr);
        tvVenue.setText("Venue: " + event.getVenue());
        tvCapacity.setText("Participants: " + event.getRegisteredCount() + " / " + event.getCapacity());

        String regStatus = myRegistrationStatus.get(event.getEventId());
        boolean isRegistered = regStatus != null;
        boolean isAttended = "Attended".equalsIgnoreCase(regStatus);

        Timestamp now = Timestamp.now();
        boolean hasStarted = event.getStartTime() != null && now.compareTo(event.getStartTime()) >= 0;
        boolean hasEnded = event.getEndTime() != null && now.compareTo(event.getEndTime()) > 0;
        boolean isFull = event.getRegisteredCount() >= event.getCapacity();

        int green = ContextCompat.getColor(requireContext(), R.color.greenverse_green);

        // Register button state (FR 3.2)
        if (isAttended) {
            btnRegister.setText("Registered");
            btnRegister.setEnabled(false);
            btnRegister.setAlpha(0.6f);
        } else if (isRegistered) {
            btnRegister.setText("Cancel");
            btnRegister.setEnabled(!hasEnded);
            btnRegister.setAlpha(hasEnded ? 0.6f : 1.0f);
            btnRegister.setOnClickListener(v -> cancelRegistration(event.getEventId()));
        } else {
            btnRegister.setText(isFull ? "Full (Closed)" : "Register");
            boolean canRegister = !isFull && !hasStarted && !hasEnded;
            btnRegister.setEnabled(canRegister);
            btnRegister.setAlpha(canRegister ? 1.0f : 0.6f);
            btnRegister.setOnClickListener(v -> registerActivity(event.getEventId()));
        }

        // Self-check-in button state with distinct colors (FR 3.3 & FR 3.4)
        if (isAttended) {
            tvStatus.setText("Checked in! +" + AttendanceRepository.ATTENDANCE_POINTS + " EcoPoints awarded.");
            tvStatus.setTextColor(green);
            btnCheckIn.setText("Checked In ✓");
            btnCheckIn.setEnabled(false);
            btnCheckIn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#607D8B")));
            btnCheckIn.setTextColor(Color.WHITE);
            btnCheckIn.setAlpha(0.85f);
        } else if (!isRegistered) {
            tvStatus.setText("Register first to unlock check-in");
            tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.greenverse_text_secondary));
            btnCheckIn.setText("Check In");
            btnCheckIn.setEnabled(false);
            btnCheckIn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#BDBDBD")));
            btnCheckIn.setTextColor(Color.WHITE);
            btnCheckIn.setAlpha(0.7f);
        } else if (hasEnded) {
            tvStatus.setText("Activity has ended");
            tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.greenverse_text_secondary));
            btnCheckIn.setText("Closed");
            btnCheckIn.setEnabled(false);
            btnCheckIn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#9E9E9E")));
            btnCheckIn.setTextColor(Color.WHITE);
            btnCheckIn.setAlpha(0.7f);
        } else if (!hasStarted) {
            tvStatus.setText("Check-in opens on the scheduled date & time");
            tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.greenverse_text_secondary));
            btnCheckIn.setText("Check In");
            btnCheckIn.setEnabled(false);
            btnCheckIn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#BDBDBD")));
            btnCheckIn.setTextColor(Color.WHITE);
            btnCheckIn.setAlpha(0.7f);
        } else {
            tvStatus.setText("Activity is live! Tap Check In to earn +" + AttendanceRepository.ATTENDANCE_POINTS + " EcoPoints.");
            tvStatus.setTextColor(green);
            btnCheckIn.setText("Check In");
            btnCheckIn.setEnabled(true);
            btnCheckIn.setBackgroundTintList(ColorStateList.valueOf(green));
            btnCheckIn.setTextColor(Color.WHITE);
            btnCheckIn.setAlpha(1.0f);
            btnCheckIn.setOnClickListener(v -> performSelfCheckIn(event.getEventId(), btnCheckIn));
        }

        // Organizer Edit action (FR 3.1)
        if (isCreator) {
            btnEdit.setVisibility(View.VISIBLE);
            btnEdit.setOnClickListener(v -> showEventDialog(event));
        } else {
            btnEdit.setVisibility(View.GONE);
        }

        return card;
    }

    private void registerActivity(String eventId) {
        String uid = getCurrentUserId();
        if (uid == null) {
            toast("Please log in to register.");
            return;
        }
        setLoading(true);
        registrationRepo.registerEvent(eventId, uid)
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;
                    toast("Registration confirmed!");
                    loadEventsAndRegistrations();
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    setLoading(false);
                    toast(e.getLocalizedMessage() == null ? "Registration failed." : e.getLocalizedMessage());
                });
    }

    private void cancelRegistration(String eventId) {
        String uid = getCurrentUserId();
        if (uid == null) return;
        setLoading(true);
        registrationRepo.cancelRegistration(eventId, uid)
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;
                    toast("Registration cancelled.");
                    loadEventsAndRegistrations();
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    setLoading(false);
                    toast(e.getLocalizedMessage() == null ? "Cancel failed." : e.getLocalizedMessage());
                });
    }

    private void performSelfCheckIn(String eventId, Button btnCheckIn) {
        String uid = getCurrentUserId();
        if (uid == null) {
            toast("Please log in to check in.");
            return;
        }

        btnCheckIn.setEnabled(false);
        btnCheckIn.setText("Checking...");
        setLoading(true);

        attendanceRepo.markAttendance(eventId, uid)
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;
                    btnCheckIn.setText("Checked In ✓");
                    btnCheckIn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#607D8B")));
                    btnCheckIn.setAlpha(0.85f);
                    toast("Checked in! +" + AttendanceRepository.ATTENDANCE_POINTS + " EcoPoints earned.");
                    loadEventsAndRegistrations();
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    setLoading(false);
                    btnCheckIn.setEnabled(true);
                    btnCheckIn.setText("Check In");
                    String msg = e.getLocalizedMessage() == null ? "Check-in failed." : e.getLocalizedMessage();
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Cannot Check In")
                            .setMessage(msg)
                            .setPositiveButton("OK", null)
                            .show();
                });
    }

    private void showEventDialog(@Nullable Event existingEvent) {
        String uid = getCurrentUserId();
        if (uid == null) {
            toast("Please log in to upload or edit an activity.");
            return;
        }

        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_create_event, null);

        TextView tvDialogTitle = dialogView.findViewById(R.id.tv_dialog_event_title);
        EditText etTitle = dialogView.findViewById(R.id.et_event_title);
        EditText etCategory = dialogView.findViewById(R.id.et_event_category);
        EditText etCollege = dialogView.findViewById(R.id.et_event_college);
        EditText etStartDate = dialogView.findViewById(R.id.et_event_start_date);
        EditText etEndDate = dialogView.findViewById(R.id.et_event_end_date);
        EditText etVenue = dialogView.findViewById(R.id.et_event_venue);
        EditText etCapacity = dialogView.findViewById(R.id.et_event_capacity);
        EditText etDescription = dialogView.findViewById(R.id.et_event_description);
        EditText etObjective = dialogView.findViewById(R.id.et_event_objective);
        ProgressBar progressSave = dialogView.findViewById(R.id.progress_save_event);
        Button btnSave = dialogView.findViewById(R.id.btn_save_event);

        final Calendar selectedStart = Calendar.getInstance();
        selectedStart.add(Calendar.HOUR_OF_DAY, 1);
        final Calendar selectedEnd = (Calendar) selectedStart.clone();
        selectedEnd.add(Calendar.HOUR_OF_DAY, 2);

        final boolean[] startPicked = {false};
        final boolean[] endPicked = {false};

        if (existingEvent != null) {
            tvDialogTitle.setText("Edit Sustainability Activity");
            btnSave.setText("Save Changes");
            etTitle.setText(existingEvent.getEventName());
            etCategory.setText(existingEvent.getCategory());
            etCollege.setText(existingEvent.getCollege());
            etVenue.setText(existingEvent.getVenue());
            etCapacity.setText(String.valueOf(existingEvent.getCapacity()));
            etDescription.setText(existingEvent.getDescription());
            etObjective.setText(existingEvent.getObjectives());
            if (existingEvent.getStartTime() != null) {
                selectedStart.setTime(existingEvent.getStartTime().toDate());
                etStartDate.setText(dateTimeFormat.format(selectedStart.getTime()));
                startPicked[0] = true;
            }
            if (existingEvent.getEndTime() != null) {
                selectedEnd.setTime(existingEvent.getEndTime().toDate());
                etEndDate.setText(dateTimeFormat.format(selectedEnd.getTime()));
                endPicked[0] = true;
            }
        }

        etStartDate.setOnClickListener(v -> showDateTimePicker(selectedStart, () -> {
            startPicked[0] = true;
            etStartDate.setText(dateTimeFormat.format(selectedStart.getTime()));
            if (!endPicked[0]) {
                selectedEnd.setTime(selectedStart.getTime());
                selectedEnd.add(Calendar.HOUR_OF_DAY, 2);
                etEndDate.setText(dateTimeFormat.format(selectedEnd.getTime()));
                endPicked[0] = true;
            }
        }));

        etEndDate.setOnClickListener(v -> showDateTimePicker(selectedEnd, () -> {
            endPicked[0] = true;
            etEndDate.setText(dateTimeFormat.format(selectedEnd.getTime()));
        }));

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .create();

        btnSave.setOnClickListener(v -> {
            if (!startPicked[0] || !endPicked[0]) {
                toast("Please select both start and end date/time.");
                return;
            }

            int capacity;
            try {
                capacity = Integer.parseInt(etCapacity.getText().toString().trim());
            } catch (NumberFormatException e) {
                etCapacity.setError("Enter a valid number");
                return;
            }

            Event event = existingEvent != null ? existingEvent : new Event();
            event.setEventName(etTitle.getText().toString().trim());
            event.setCategory(etCategory.getText().toString().trim());
            event.setCollege(etCollege.getText().toString().trim());
            event.setVenue(etVenue.getText().toString().trim());
            event.setDescription(etDescription.getText().toString().trim());
            event.setObjectives(etObjective.getText().toString().trim());
            event.setCapacity(capacity);
            event.setOrganiserId(uid);
            event.setEventDate(new Timestamp(selectedStart.getTime()));
            event.setStartTime(new Timestamp(selectedStart.getTime()));
            event.setEndTime(new Timestamp(selectedEnd.getTime()));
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
                            toast("Activity uploaded and published!");
                            loadEventsAndRegistrations();
                        })
                        .addOnFailureListener(e -> {
                            if (!isAdded()) return;
                            progressSave.setVisibility(View.GONE);
                            btnSave.setEnabled(true);
                            toast(e.getLocalizedMessage() == null ? "Failed to upload activity." : e.getLocalizedMessage());
                        });
            } else {
                eventService.updateEvent(existingEvent.getEventId(), event)
                        .addOnSuccessListener(unused -> {
                            if (!isAdded()) return;
                            dialog.dismiss();
                            toast("Activity updated!");
                            loadEventsAndRegistrations();
                        })
                        .addOnFailureListener(e -> {
                            if (!isAdded()) return;
                            progressSave.setVisibility(View.GONE);
                            btnSave.setEnabled(true);
                            toast(e.getLocalizedMessage() == null ? "Failed to update activity." : e.getLocalizedMessage());
                        });
            }
        });

        dialog.show();
    }

    private void showDateTimePicker(Calendar target, Runnable onPicked) {
        new DatePickerDialog(requireContext(), (dp, year, month, day) -> {
            target.set(Calendar.YEAR, year);
            target.set(Calendar.MONTH, month);
            target.set(Calendar.DAY_OF_MONTH, day);

            new TimePickerDialog(requireContext(), (tp, hour, minute) -> {
                target.set(Calendar.HOUR_OF_DAY, hour);
                target.set(Calendar.MINUTE, minute);
                target.set(Calendar.SECOND, 0);
                target.set(Calendar.MILLISECOND, 0);
                onPicked.run();
            }, target.get(Calendar.HOUR_OF_DAY), target.get(Calendar.MINUTE), true).show();

        }, target.get(Calendar.YEAR), target.get(Calendar.MONTH), target.get(Calendar.DAY_OF_MONTH)).show();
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