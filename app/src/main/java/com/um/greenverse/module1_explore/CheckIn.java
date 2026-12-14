package com.um.greenverse.module1_explore;

import com.google.firebase.Timestamp;

public class CheckIn {
    private String checkInId;
    private String userId;
    private String spotId;
    private String spotName;
    private double latitude;
    private double longitude;
    private String sightingImageUrl;
    private String caption;
    private int ecoPointsAwarded;
    private Timestamp timestamp;

    // Required empty constructor for Firebase Firestore deserialization
    public CheckIn() {}

    public CheckIn(String checkInId, String userId, String spotId, String spotName,
                   double latitude, double longitude, String sightingImageUrl,
                   String caption, int ecoPointsAwarded, Timestamp timestamp) {
        this.checkInId = checkInId;
        this.userId = userId;
        this.spotId = spotId;
        this.spotName = spotName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.sightingImageUrl = sightingImageUrl;
        this.caption = caption;
        this.ecoPointsAwarded = ecoPointsAwarded;
        this.timestamp = timestamp;
    }

    public String getCheckInId() { return checkInId; }
    public void setCheckInId(String checkInId) { this.checkInId = checkInId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getSpotId() { return spotId; }
    public void setSpotId(String spotId) { this.spotId = spotId; }

    public String getSpotName() { return spotName; }
    public void setSpotName(String spotName) { this.spotName = spotName; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public String getSightingImageUrl() { return sightingImageUrl; }
    public void setSightingImageUrl(String sightingImageUrl) { this.sightingImageUrl = sightingImageUrl; }

    public String getCaption() { return caption; }
    public void setCaption(String caption) { this.caption = caption; }

    public int getEcoPointsAwarded() { return ecoPointsAwarded; }
    public void setEcoPointsAwarded(int ecoPointsAwarded) { this.ecoPointsAwarded = ecoPointsAwarded; }

    public Timestamp getTimestamp() { return timestamp; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }
}