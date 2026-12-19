package com.um.greenverse.module4_ecorank;

import android.graphics.Color;
import android.os.Bundle;

import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.um.greenverse.R;

import java.text.SimpleDateFormat;
import java.util.Locale;

/**
 * A simple {@link Fragment} subclass.
 * Use the {@link EcoRankFragment#newInstance} factory method to
 * create an instance of this fragment.
 */
public class EcoRankFragment extends Fragment {
    private final FirebaseAuth auth= FirebaseAuth.getInstance();
    private final FirebaseFirestore db=FirebaseFirestore.getInstance();

    private TextView tvTotalPoints, tvLevelBadge, tvMotivationalMsg, tvMyRank, tvProgressLabel, tvActivityCount;
    private ProgressBar progressLevel;
    private LinearLayout leaderboardContainer, pointLogsContainer;

    private ListenerRegistration userListener;
    private ListenerRegistration pointLogsListener;
    private ListenerRegistration leaderboardListener;

    // TODO: Rename parameter arguments, choose names that match
    // the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
    private static final String ARG_PARAM1 = "param1";
    private static final String ARG_PARAM2 = "param2";

    // TODO: Rename and change types of parameters
    private String mParam1;
    private String mParam2;

    public EcoRankFragment() {
        // Required empty public constructor
    }

    /**
     * Use this factory method to create a new instance of
     * this fragment using the provided parameters.
     *
     * @param param1 Parameter 1.
     * @param param2 Parameter 2.
     * @return A new instance of fragment EcoRankFragment.
     */
    // TODO: Rename and change types and number of parameters
    public static EcoRankFragment newInstance(String param1, String param2) {
        EcoRankFragment fragment = new EcoRankFragment();
        Bundle args = new Bundle();
        args.putString(ARG_PARAM1, param1);
        args.putString(ARG_PARAM2, param2);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mParam1 = getArguments().getString(ARG_PARAM1);
            mParam2 = getArguments().getString(ARG_PARAM2);
        }
    }

   @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_eco_rank, container, false);

        tvTotalPoints = view.findViewById(R.id.tv_total_points);
        tvLevelBadge = view.findViewById(R.id.tv_level_badge);
        tvMotivationalMsg = view.findViewById(R.id.tv_motivational_msg);
        tvMyRank = view.findViewById(R.id.tv_my_rank);
        tvProgressLabel = view.findViewById(R.id.tv_progress_label);
        tvActivityCount = view.findViewById(R.id.tv_activity_count);
        progressLevel = view.findViewById(R.id.progress_level);
        leaderboardContainer = view.findViewById(R.id.leaderboard_container);
        pointLogsContainer = view.findViewById(R.id.point_logs_container);

        loadMyDashboard();
        loadPointLogs();
        loadLeaderboard();

        return view;
    }

    /** FR 4.1 & FR 4.3: Listen to current user's ecoPoints in real time. */
    private void loadMyDashboard() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            tvTotalPoints.setText("0 EcoPoints");
            tvMotivationalMsg.setText("Please log in to track your EcoPoints.");
            return;
        }

        userListener = db.collection("users").document(user.getUid())
                .addSnapshotListener((snapshot, error) -> {
                    if (!isAdded() || snapshot == null || !snapshot.exists()) return;

                    Long stored = snapshot.getLong("ecoPoints");
                    long points = stored == null ? 0L : stored;
                    tvTotalPoints.setText(points + " EcoPoints");

                    updateLevelAndMotivation(points);
                });
    }

    /** FR 4.1 & FR 4.3: Load users/{uid}/point_logs and count completed actions. */
    private void loadPointLogs() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;

        pointLogsListener = db.collection("users").document(user.getUid())
                .collection("point_logs")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(20)
                .addSnapshotListener((snapshots, error) -> {
                    if (!isAdded() || snapshots == null) return;

                    pointLogsContainer.removeAllViews();
                    int totalActivities = snapshots.size();
                    tvActivityCount.setText("Completed Eco-Actions: " + totalActivities);

                    if (snapshots.isEmpty()) {
                        TextView empty = new TextView(requireContext());
                        empty.setText("No EcoPoints history yet. Complete an eco-action to earn points!");
                        empty.setTextColor(Color.parseColor("#616161"));
                        empty.setPadding(16, 16, 16, 16);
                        pointLogsContainer.addView(empty);
                        return;
                    }

                    SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault());

                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        String module = doc.getString("module");
                        String actionTitle = doc.getString("actionTitle");
                        Long pts = doc.getLong("points");
                        Timestamp ts = doc.getTimestamp("timestamp");

                        if (module == null) module = "EcoAction";
                        if (actionTitle == null) actionTitle = "Sustainability Activity";
                        long pointVal = pts == null ? 0L : pts;
                        String dateStr = ts != null ? sdf.format(ts.toDate()) : "Just now";

                        addPointLogRow(actionTitle, module, dateStr, pointVal);
                    }
                });
    }

    /** Dynamically render a single point log entry. */
    private void addPointLogRow(String title, String module, String date, long points) {
        TextView row = new TextView(requireContext());
        row.setText("+" + points + " pts  |  " + title + "\n" + module + " • " + date);
        row.setTextSize(14f);
        row.setPadding(24, 18, 24, 18);
        row.setTextColor(Color.parseColor("#212121"));
        row.setBackgroundColor(Color.parseColor("#FFFFFF"));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, 10);
        row.setLayoutParams(params);

        pointLogsContainer.addView(row);
    }

    /** FR 4.2: Query top 20 users ordered by ecoPoints descending. */
    private void loadLeaderboard() {
        FirebaseUser currentUser = auth.getCurrentUser();
        String currentUid = currentUser != null ? currentUser.getUid() : "";

        leaderboardListener = db.collection("users")
                .orderBy("ecoPoints", Query.Direction.DESCENDING)
                .limit(20)
                .addSnapshotListener((snapshots, error) -> {
                    if (!isAdded() || snapshots == null) return;

                    leaderboardContainer.removeAllViews();
                    int rank = 1;
                    int myRank = -1;

                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        String uid = doc.getId();
                        String name = doc.getString("name");
                        String college = doc.getString("college");
                        Long stored = doc.getLong("ecoPoints");
                        long pts = stored == null ? 0L : stored;

                        if (name == null || name.isEmpty()) name = "UM Student";
                        if (college == null || college.isEmpty()) college = "UM Campus";

                        boolean isMe = uid.equals(currentUid);
                        if (isMe) myRank = rank;

                        addLeaderboardRow(rank, name, college, pts, isMe);
                        rank++;
                    }

                    if (myRank != -1) {
                        tvMyRank.setText("Your Rank: #" + myRank);
                    } else {
                        tvMyRank.setText("Your Rank: Outside Top 20");
                    }
                });
    }

    /** Dynamically render a leaderboard row and highlight the current user. */
    private void addLeaderboardRow(int rank, String name, String college, long points, boolean isMe) {
        TextView row = new TextView(requireContext());
        row.setText("#" + rank + "  " + name + " (" + college + ") — " + points + " pts");
        row.setTextSize(15f);
        row.setPadding(24, 20, 24, 20);
        row.setTextColor(Color.parseColor(isMe ? "#1B5E20" : "#212121"));
        row.setBackgroundColor(Color.parseColor(isMe ? "#E8F5E9" : "#FFFFFF"));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, 12);
        row.setLayoutParams(params);

        leaderboardContainer.addView(row);
    }
    
    /** FR 4.3: Update tier badge, progress bar, and motivational message. */
    private void updateLevelAndMotivation(long points) {
        String level;
        String message;
        int progress;
        String progressText;

        if (points < 50) {
            level = "Eco Starter";
            message = "Great start! Keep exploring UM campus to earn more points.";
            progress = (int) ((points / 50.0) * 100);
            progressText = (50 - points) + " pts to Green Explorer";
        } else if (points < 100) {
            level = "Green Explorer";
            message = "Awesome work! You're making a real difference at UM.";
            progress = (int) (((points - 50) / 50.0) * 100);
            progressText = (100 - points) + " pts to Campus Guardian";
        } else {
            level = "Campus Guardian";
            message = "Eco Champion! Thank you for leading sustainability at UM.";
            progress = 100;
            progressText = "Max tier reached!";
        }

        tvLevelBadge.setText(level);
        tvMotivationalMsg.setText(message);
        progressLevel.setProgress(progress);
        tvProgressLabel.setText(progressText);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (userListener != null) userListener.remove();
        if (pointLogsListener != null) pointLogsListener.remove();
        if(leaderboardListener!=null) leaderboardListener.remove();
    }
}
