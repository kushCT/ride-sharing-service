package ridesharingservice.entities;

import ridesharingservice.enums.DriverStatus;
import ridesharingservice.enums.TripStatus;

public class Driver extends User {
    private Location currentLocation;
    private DriverStatus status;

    public Driver(String name, String contact, Location initialLocation) {
        super(name, contact);
        this.currentLocation = initialLocation;
        this.status = DriverStatus.OFFLINE; // Default status
    }

    public DriverStatus getStatus() {
        return status;
    }

    public void setStatus(DriverStatus status) {
        this.status = status;
        System.out.println("Driver " + getName() + " is now " + status);
    }

    public Location getCurrentLocation() {
        return currentLocation;
    }

    public void setCurrentLocation(Location currentLocation) {
        this.currentLocation = currentLocation;
    }

}
