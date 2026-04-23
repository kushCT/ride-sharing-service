package ridesharingservice;

import ridesharingservice.entities.Driver;
import ridesharingservice.entities.Location;
import ridesharingservice.entities.Rider;
import ridesharingservice.entities.Trip;
import ridesharingservice.enums.DriverStatus;
import ridesharingservice.strategy.matching.NearestDriverMatchingStrategy;

public class RideSharingServiceDemo {
    public static void main(String[] args) {
        // 1. Start the system using singleton instance
        RideSharingService service = RideSharingService.getInstance();
        service.setDriverMatchingStrategy(new NearestDriverMatchingStrategy());

        // 2. Register riders and drivers
        Rider alice = service.registerRider("Alice", "123-456-7890");

        Driver bob = service.registerDriver("Bob", "243-987-2860", new Location(1.0, 1.0));
        Driver charlie = service.registerDriver("Charlie", "313-486-2691", new Location(2.0, 2.0));
        Driver david = service.registerDriver("David", "613-586-3241", new Location(1.2, 1.2));

        // 3. Drivers go online
        bob.setStatus(DriverStatus.ONLINE);
        charlie.setStatus(DriverStatus.ONLINE);
        david.setStatus(DriverStatus.ONLINE);

        // David is online but will be too far for the first request
        david.setCurrentLocation(new Location(10.0, 10.0));

        // 4. Alice requests a ride
        Location pickupLocation = new Location(0.0, 0.0);
        Location dropoffLocation = new Location(5.0, 5.0);

        Trip trip1 = service.requestRide(alice.getId(), pickupLocation, dropoffLocation);

        if (trip1 != null) {
            service.acceptRide(bob.getId(), trip1.getId());
            service.startTrip(trip1.getId());
            service.endTrip(trip1.getId());
        }

        System.out.println("\n--- Checking Trip History ---");
        System.out.println("Alice's trip history: " + alice.getTripHistory());
        System.out.println("Bob's trip history: " + bob.getTripHistory());

        // --- Second ride request ---
        System.out.println("\n=============================================");
        Rider harry = service.registerRider("Harry", "167-342-7834");

        Trip trip2 = service.requestRide(harry.getId(), new Location(2.5, 2.5), new Location(8.0, 8.0));

        if (trip2 != null) {
            service.acceptRide(charlie.getId(), trip2.getId());
            service.startTrip(trip2.getId());
            service.endTrip(trip2.getId());
        }
    }
}
