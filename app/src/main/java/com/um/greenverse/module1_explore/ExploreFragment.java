package com.um.greenverse.module1_explore;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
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
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.um.greenverse.R;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class ExploreFragment extends Fragment implements OnMapReadyCallback {

    public static final int CHECKIN_POINTS_REWARD = 20;

    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;
    private final Map<Marker, EcoSpot> markerSpotMap = new HashMap<>();

    private EcoSpot selectedSpot;
    private Location verifiedUserLocation;

    private CardView cardSpotDetails;
    private TextView tvSpotName, tvSpotPoints, tvSpotDescription, tvGeofenceStatus;
    private Button btnCheckIn;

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
                    Toast.makeText(getContext(), "Location permission is required to verify 50m check-in.", Toast.LENGTH_SHORT).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_explore, container, false);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        cardSpotDetails = view.findViewById(R.id.card_spot_details);
        tvSpotName = view.findViewById(R.id.tv_spot_name);
        tvSpotPoints = view.findViewById(R.id.tv_spot_points);
        tvSpotDescription = view.findViewById(R.id.tv_spot_description);
        tvGeofenceStatus = view.findViewById(R.id.tv_geofence_status);
        btnCheckIn = view.findViewById(R.id.btn_check_in);

        SupportMapFragment mapFragment = (SupportMapFragment) getChildFragmentManager()
                .findFragmentById(R.id.um_eco_map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        btnCheckIn.setOnClickListener(v -> {
            if (selectedSpot == null) return;
            if (verifiedUserLocation != null) {
                // Step 4 will launch the Nature Sighting Photo Upload dialog here
                Toast.makeText(getContext(), "Geofence verified! Ready for Step 4 photo log.", Toast.LENGTH_SHORT).show();
            } else {
                verifyGeofenceForSpot(selectedSpot);
            }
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

                mMap.addCircle(new CircleOptions()
                        .center(pos)
                        .radius(spot.getRadius())
                        .strokeColor(Color.parseColor("#2E7D32"))
                        .strokeWidth(3f)
                        .fillColor(Color.parseColor("#334CAF50")));
            }
        });

        mMap.setOnMarkerClickListener(marker -> {
            EcoSpot spot = markerSpotMap.get(marker);
            if (spot != null) {
                selectedSpot = spot;
                verifiedUserLocation = null;
                showSpotDetails(spot);
                verifyGeofenceForSpot(spot);
            }
            return false;
        });

        mMap.setOnMapClickListener(latLng -> cardSpotDetails.setVisibility(View.GONE));
    }

    private void showSpotDetails(EcoSpot spot) {
        cardSpotDetails.setVisibility(View.VISIBLE);
        tvSpotName.setText(spot.getSpotName());
        tvSpotPoints.setText("+" + CHECKIN_POINTS_REWARD + " pts");
        tvSpotDescription.setText(spot.getDescription());
        tvGeofenceStatus.setTextColor(Color.parseColor("#D84315"));
        tvGeofenceStatus.setText("Checking your GPS distance...");
        btnCheckIn.setText("Retry GPS Check");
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

        tvGeofenceStatus.setText("Locating your GPS coordinates...");

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    if (!isAdded() || selectedSpot == null || !selectedSpot.getSpotId().equals(spot.getSpotId())) {
                        return;
                    }

                    if (location == null) {
                        tvGeofenceStatus.setTextColor(Color.parseColor("#D84315"));
                        tvGeofenceStatus.setText("Unable to get GPS signal. Enable location and retry.");
                        btnCheckIn.setText("Retry GPS Check");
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
                        tvGeofenceStatus.setTextColor(Color.parseColor("#2E7D32"));
                        tvGeofenceStatus.setText(String.format(Locale.US,
                                "In range (%.1fm away — within %.0fm radius)", distanceMeters, allowedRadius));
                        btnCheckIn.setText("Log Nature Sighting & Check In");
                    } else {
                        verifiedUserLocation = null;
                        tvGeofenceStatus.setTextColor(Color.parseColor("#D84315"));
                        tvGeofenceStatus.setText(String.format(Locale.US,
                                "Too far: %.0fm away (must be within %.0fm)", distanceMeters, allowedRadius));
                        btnCheckIn.setText("Retry GPS Check");
                    }
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    tvGeofenceStatus.setTextColor(Color.parseColor("#D84315"));
                    tvGeofenceStatus.setText("GPS error: " + e.getMessage());
                });
    }
}