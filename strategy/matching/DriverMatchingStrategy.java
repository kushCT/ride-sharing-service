package ridesharingservice.strategy.matching;

import java.util.List;

import ridesharingservice.entities.Driver;
import ridesharingservice.entities.Location;

public interface DriverMatchingStrategy {
    List<Driver> findDrivers(List<Driver> allDrivers, Location pickupLocation);
}