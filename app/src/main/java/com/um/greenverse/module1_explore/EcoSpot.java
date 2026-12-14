package com.um.greenverse.module1_explore;

public class EcoSpot {
    private String spotId;
    private String spotName;
    private String description;
    private double latitude;
    private double longitude;
    private double radius;
    private String imageUrl;
    private Boolean isActive;

    // Required empty constructor for Firebase Firestore deserialization
    public EcoSpot() {}

    public EcoSpot(String spotId, String spotName, String description,
                   double latitude, double longitude, double radius,
                   String imageUrl, Boolean isActive) {
        this.spotId = spotId;
        this.spotName = spotName;
        this.description = description;
        this.latitude = latitude;
        this.longitude = longitude;
        this.radius = radius;
        this.imageUrl = imageUrl;
        this.isActive = isActive;
    }

    public String getSpotId() { return spotId; }
    public void setSpotId(String spotId) { this.spotId = spotId; }

    public String getSpotName() { return spotName; }
    public void setSpotName(String spotName) { this.spotName = spotName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public double getRadius() { return radius; }
    public void setRadius(double radius) { this.radius = radius; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
}