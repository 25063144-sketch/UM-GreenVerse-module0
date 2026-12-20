package com.um.greenverse.module1_explore;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.um.greenverse.R;
import com.um.greenverse.core.EcoPointManager;
import com.um.greenverse.core.SessionManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ExploreFragment extends Fragment implements OnMapReadyCallback {

    public static final int CHECKIN_POINTS_REWARD = 20;

    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;
    private final Map<Marker, EcoSpot> markerSpotMap = new HashMap<>();

    private final ExecutorService imageExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private EcoSpot selectedSpot;
    private Location verifiedUserLocation;

    private ImageView ivSpotImage;
    private TextView tvSpotName, tvSpotDescription, tvGpsStatus;
    private Button btnScanGps;

    // Dialog preview state for FR 1.3
    private ImageView activePreviewImage;
    private Bitmap capturedBitmap;
    private Uri selectedImageUri;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fineGranted = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarseGranted = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (Boolean.TRUE.equals(fineGranted) || Boolean.TRUE.equals(coarseGranted)) {
                    enableMyLocationLayer();
                    if (selectedSpot != null) {
                        verifyGeofenceForSpot(selectedSpot);
                    }
                } else {
                    Toast.makeText(getContext(), "Location permission is required for GPS check-in.", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Void> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), bitmap -> {
                if (bitmap != null && activePreviewImage != null) {
                    capturedBitmap = bitmap;
                    selectedImageUri = null;
                    activePreviewImage.setImageBitmap(bitmap);
                }
            });

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && activePreviewImage != null) {
                    selectedImageUri = uri;
                    capturedBitmap = null;
                    activePreviewImage.setImageURI(uri);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_explore, container, false);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        ivSpotImage = view.findViewById(R.id.iv_spot_image);
        tvSpotName = view.findViewById(R.id.tv_spot_name);
        tvSpotDescription = view.findViewById(R.id.tv_spot_description);
        tvGpsStatus = view.findViewById(R.id.tv_gps_status);
        btnScanGps = view.findViewById(R.id.btn_scan_gps);

        SupportMapFragment mapFragment = (SupportMapFragment) getChildFragmentManager()
                .findFragmentById(R.id.um_eco_map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        // Normal tap: run real 50m GPS check
        btnScanGps.setOnClickListener(v -> {
            if (selectedSpot == null) return;
            if (verifiedUserLocation != null) {
                openNatureSightingDialog(selectedSpot, verifiedUserLocation);
            } else {
                verifyGeofenceForSpot(selectedSpot);
            }
        });

        // Long-press: simulate being on-site when testing off-campus (demo only)
        btnScanGps.setOnLongClickListener(v -> {
            if (selectedSpot == null) return false;

            Location simulated = new Location("demo_provider");
            simulated.setLatitude(selectedSpot.getLatitude());
            simulated.setLongitude(selectedSpot.getLongitude());

            verifiedUserLocation = simulated;
            tvGpsStatus.setTextColor(Color.parseColor("#2E7D32"));
            tvGpsStatus.setText("GPS Status: Demo mode — simulated on-site (0.0m away)");
            btnScanGps.setText("Check In & Upload Sighting");
            Toast.makeText(getContext(), "Demo location set to " + selectedSpot.getSpotName(), Toast.LENGTH_SHORT).show();
            return true;
        });

        return view;
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        enableMyLocationLayer();

        LatLng umCampusCenter = new LatLng(3.1240, 101.6550);
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(umCampusCenter, 15.2f));

        EcoSpotRepository.fetchEcoSpots(spots -> {
            if (mMap == null || !isAdded()) return;
            markerSpotMap.clear();

            for (EcoSpot spot : spots) {
                LatLng pos = new LatLng(spot.getLatitude(), spot.getLongitude());
                Marker marker = mMap.addMarker(new MarkerOptions()
                        .position(pos)
                        .title(spot.getSpotName())
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));

                if (marker != null) {
                    markerSpotMap.put(marker, spot);
                }
            }
        });

        mMap.setOnMarkerClickListener(marker -> {
            EcoSpot spot = markerSpotMap.get(marker);
            if (spot != null) {
                selectedSpot = spot;
                verifiedUserLocation = null;

                tvSpotName.setText(spot.getSpotName());
                tvSpotDescription.setText(spot.getDescription());
                tvGpsStatus.setTextColor(Color.parseColor("#666666"));
                tvGpsStatus.setText("Required radius: within " + (int) spot.getRadius() + "m");
                btnScanGps.setEnabled(true);
                btnScanGps.setText("Scan GPS Location");

                String imageName = spot.getImageUrl();
                if (imageName != null && !imageName.isEmpty()) {
                    int resId = getResources().getIdentifier(
                            imageName,
                            "drawable",
                            requireContext().getPackageName()
                    );
                    if (resId != 0) {
                        ivSpotImage.setImageResource(resId);
                        ivSpotImage.setVisibility(View.VISIBLE);
                    } else {
                        ivSpotImage.setVisibility(View.GONE);
                    }
                } else {
                    ivSpotImage.setVisibility(View.GONE);
                }
            }
            return false;
        });
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    private void enableMyLocationLayer() {
        if (mMap != null && hasLocationPermission()) {
            mMap.setMyLocationEnabled(true);
        }
    }

    @SuppressLint("MissingPermission")
    private void verifyGeofenceForSpot(EcoSpot spot) {
        if (!hasLocationPermission()) {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
            return;
        }

        tvGpsStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.greenverse_text_secondary));
        tvGpsStatus.setText("GPS Status: Scanning location...");

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    if (!isAdded() || selectedSpot == null || !selectedSpot.getSpotId().equals(spot.getSpotId())) {
                        return;
                    }

                    if (location == null) {
                        tvGpsStatus.setText("GPS Status: Unable to get signal. Please try again.");
                        return;
                    }

                    float[] results = new float[1];
                    Location.distanceBetween(
                            location.getLatitude(), location.getLongitude(),
                            spot.getLatitude(), spot.getLongitude(),
                            results
                    );

                    float distanceMeters = results[0];
                    double allowedRadius = spot.getRadius();

                    if (distanceMeters <= allowedRadius) {
                        verifiedUserLocation = location;
                        tvGpsStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.greenverse_green));
                        tvGpsStatus.setText(String.format(Locale.US,
                                "GPS Status: In range (%.1fm away)", distanceMeters));
                        btnScanGps.setText("Check In & Upload Sighting");
                    } else {
                        verifiedUserLocation = null;
                        tvGpsStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.greenverse_warning));
                        tvGpsStatus.setText(String.format(Locale.US,
                                "GPS Status: Too far (%.0fm away — must be within %.0fm)",
                                distanceMeters, allowedRadius));
                        btnScanGps.setText("Scan GPS Location");
                    }
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    tvGpsStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.greenverse_warning));
                    tvGpsStatus.setText("GPS Error: " + e.getMessage());
                });
    }

    private void openNatureSightingDialog(EcoSpot spot, Location userLocation) {
        SessionManager session = new SessionManager(requireContext());
        String uid = session.getUserId();
        if (uid == null || uid.isEmpty()) {
            Toast.makeText(getContext(), "Please log in first to check in and earn EcoPoints.", Toast.LENGTH_SHORT).show();
            return;
        }

        capturedBitmap = null;
        selectedImageUri = null;

        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.fragment_dialog_nature_sighting, null);

        TextView tvTitle = dialogView.findViewById(R.id.tv_dialog_spot_title);
        activePreviewImage = dialogView.findViewById(R.id.iv_sighting_preview);
        Button btnCamera = dialogView.findViewById(R.id.btn_take_photo);
        Button btnGallery = dialogView.findViewById(R.id.btn_pick_gallery);
        EditText etCaption = dialogView.findViewById(R.id.et_sighting_caption);
        ProgressBar progressUpload = dialogView.findViewById(R.id.progress_upload);
        Button btnSubmit = dialogView.findViewById(R.id.btn_submit_checkin);

        tvTitle.setText("Check In: " + spot.getSpotName());

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .create();

        dialog.setOnDismissListener(d -> {
            activePreviewImage = null;
            capturedBitmap = null;
            selectedImageUri = null;
        });

        btnCamera.setOnClickListener(v -> cameraLauncher.launch(null));
        btnGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));

        btnSubmit.setOnClickListener(v -> {
            if (capturedBitmap == null && selectedImageUri == null) {
                Toast.makeText(getContext(), "Please capture or select a nature sighting photo first.", Toast.LENGTH_SHORT).show();
                return;
            }

            String caption = etCaption.getText().toString().trim();
            if (caption.isEmpty()) {
                caption = "Nature sighting at " + spot.getSpotName();
            }

            btnSubmit.setEnabled(false);
            progressUpload.setVisibility(View.VISIBLE);

            checkDuplicateAndSave(uid, spot, userLocation, caption, dialog, btnSubmit, progressUpload);
        });

        dialog.show();
    }

    private void checkDuplicateAndSave(String uid, EcoSpot spot, Location userLocation,
                                       String caption, AlertDialog dialog,
                                       Button btnSubmit, ProgressBar progressUpload) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String todayKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());

        db.collection("checkIns")
                .whereEqualTo("userId", uid)
                .whereEqualTo("spotId", spot.getSpotId())
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (!isAdded()) return;

                    SimpleDateFormat dayFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Timestamp ts = doc.getTimestamp("timestamp");
                        if (ts != null && todayKey.equals(dayFormat.format(ts.toDate()))) {
                            progressUpload.setVisibility(View.GONE);
                            btnSubmit.setEnabled(true);
                            Toast.makeText(getContext(),
                                    "You have already checked in at " + spot.getSpotName() + " today.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                    }

                    saveCheckInWithBase64(uid, spot, userLocation, caption, dialog, btnSubmit, progressUpload);
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    progressUpload.setVisibility(View.GONE);
                    btnSubmit.setEnabled(true);
                    Toast.makeText(getContext(), "Failed to verify check-in status: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private String encodeImageToBase64(Bitmap bitmap, Uri imageUri) {
        try {
            Bitmap source = bitmap;
            if (source == null && imageUri != null && getContext() != null) {
                InputStream inputStream = getContext().getContentResolver().openInputStream(imageUri);
                source = BitmapFactory.decodeStream(inputStream);
                if (inputStream != null) inputStream.close();
            }
            if (source == null) return "";

            int maxSize = 600;
            int width = source.getWidth();
            int height = source.getHeight();
            float scale = Math.min((float) maxSize / width, (float) maxSize / height);
            if (scale < 1f) {
                source = Bitmap.createScaledBitmap(source,
                        Math.round(width * scale),
                        Math.round(height * scale),
                        true);
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            source.compress(Bitmap.CompressFormat.JPEG, 60, baos);
            return "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    private void saveCheckInWithBase64(String uid, EcoSpot spot, Location userLocation,
                                       String caption, AlertDialog dialog,
                                       Button btnSubmit, ProgressBar progressUpload) {
        final Bitmap bitmapSnapshot = capturedBitmap;
        final Uri uriSnapshot = selectedImageUri;

        imageExecutor.execute(() -> {
            String base64Image = encodeImageToBase64(bitmapSnapshot, uriSnapshot);

            mainHandler.post(() -> {
                if (!isAdded()) return;

                if (base64Image.isEmpty()) {
                    progressUpload.setVisibility(View.GONE);
                    btnSubmit.setEnabled(true);
                    Toast.makeText(getContext(), "Failed to process image. Please try another photo.", Toast.LENGTH_SHORT).show();
                    return;
                }

                FirebaseFirestore db = FirebaseFirestore.getInstance();
                DocumentReference docRef = db.collection("checkIns").document();

                CheckIn checkIn = new CheckIn(
                        docRef.getId(),
                        uid,
                        spot.getSpotId(),
                        spot.getSpotName(),
                        userLocation.getLatitude(),
                        userLocation.getLongitude(),
                        base64Image,
                        caption,
                        CHECKIN_POINTS_REWARD,
                        Timestamp.now()
                );

                docRef.set(checkIn)
                        .addOnSuccessListener(aVoid -> {
                            EcoPointManager.awardPoints(
                                    uid,
                                    CHECKIN_POINTS_REWARD,
                                    "Explore",
                                    "Checked in at " + spot.getSpotName()
                            );

                            if (!isAdded()) return;
                            progressUpload.setVisibility(View.GONE);
                            dialog.dismiss();
                            verifiedUserLocation = null;
                            tvGpsStatus.setTextColor(Color.parseColor("#2E7D32"));
                            tvGpsStatus.setText("Checked in! +" + CHECKIN_POINTS_REWARD + " EcoPoints earned.");
                            btnScanGps.setText("Scan GPS Location");
                            Toast.makeText(getContext(),
                                    "Check-in logged! +" + CHECKIN_POINTS_REWARD + " EcoPoints earned.",
                                    Toast.LENGTH_LONG).show();
                        })
                        .addOnFailureListener(e -> {
                            if (!isAdded()) return;
                            progressUpload.setVisibility(View.GONE);
                            btnSubmit.setEnabled(true);
                            Toast.makeText(getContext(), "Failed to save check-in: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            });
        });
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        imageExecutor.shutdown();
    }
}