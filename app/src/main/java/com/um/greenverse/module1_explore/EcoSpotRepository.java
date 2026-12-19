package com.um.greenverse.module1_explore;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.List;

public class EcoSpotRepository {

    public interface EcoSpotsCallback {
        void onSpotsLoaded(List<EcoSpot> spots);
    }

    public static List<EcoSpot> getDefaultUMEcoSpots() {
        List<EcoSpot> spots = new ArrayList<>();
        spots.add(new EcoSpot(
                "rimba_ilmu",
                "Rimba Ilmu Botanic Garden",
                "80-hectare tropical conservatory housing over 1,600 plant species. Acts as an urban carbon sink that cools surrounding campus microclimates.",
                3.1311, 101.6578,
                50.0,
                "rimba_ilmu",
                true
        ));
        spots.add(new EcoSpot(
                "tasik_varsiti",
                "Tasik Varsiti",
                "Central campus lake supporting aquatic flora, fish, and migratory birds. Serves as a stormwater retention basin reducing flash flood risks.",
                3.119167, 101.657778,
                50.0,
                "tasik_varsiti",
                true
        ));
        spots.add(new EcoSpot(
                "sungai_pantai",
                "Sungai Pantai Fringe",
                "Riparian river corridor along southern UM. Riparian vegetation filters runoff and prevents bank erosion during monsoon rains.",
                3.11824, 101.66215,
                50.0,
                "sungai_pantai",
                true
        ));
        spots.add(new EcoSpot(
                "bukit_cinta",
                "Bukit Cinta Green Trail",
                "Elevated secondary forest trail connecting residential colleges. Preserves hillside soil stability and reduces the urban heat island effect.",
                3.1285, 101.6565,
                50.0,
                "bukit_cinta",
                true
        ));
        return spots;
    }

    public static void fetchEcoSpots(EcoSpotsCallback callback) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("ecoSpots")
                .whereEqualTo("isActive", true)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (querySnapshot.isEmpty()) {
                        List<EcoSpot> defaults = getDefaultUMEcoSpots();
                        for (EcoSpot spot : defaults) {
                            db.collection("ecoSpots").document(spot.getSpotId()).set(spot);
                        }
                        callback.onSpotsLoaded(defaults);
                    } else {
                        List<EcoSpot> loadedSpots = new ArrayList<>();
                        for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                            EcoSpot spot = doc.toObject(EcoSpot.class);
                            if (spot != null) loadedSpots.add(spot);
                        }
                        callback.onSpotsLoaded(loadedSpots);
                    }
                })
                .addOnFailureListener(e -> callback.onSpotsLoaded(getDefaultUMEcoSpots()));
    }
}