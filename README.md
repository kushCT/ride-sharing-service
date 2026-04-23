# Ride Sharing Service

# HLD
![img.png](img.png)

# LLD
## LLD for Nearest driver searching and complete trip flow.
- **Rider** — requests and takes rides
- **Driver** — goes online and accepts ride requests
- **RideSharingService** — the central singleton coordinating everything

---

## 1. System Setup
The service is initialized once via the Singleton pattern.

```
RideSharingService.getInstance()
    └── setDriverMatchingStrategy(new NearestDriverMatchingStrategy())
```

---

## 2. Registration

### Rider Registration
```
Rider calls: service.registerRider(name, contact)
    └── A Rider object is created with a unique ID
    └── Stored in the riders map
    └── Returns the Rider instance
```

### Driver Registration
```
Driver calls: service.registerDriver(name, contact, initialLocation)
    └── A Driver object is created with a unique ID
    └── Default status is OFFLINE
    └── Stored in the drivers map
    └── Returns the Driver instance
```

---

## 3. Driver Goes Online
```
driver.setStatus(DriverStatus.ONLINE)
    └── Driver is now discoverable for ride matching
```

---

## 4. Rider Requests a Ride
```
service.requestRide(riderId, pickupLocation, dropoffLocation)
    │
    ├── Rider is looked up by ID
    │
    ├── NearestDriverMatchingStrategy.findDrivers()
    │       ├── Filters drivers: status == ONLINE
    │       ├── Filters drivers: distance to pickup <= 5.0 units
    │       └── Sorts by distance (nearest first)
    │
    ├── If no drivers found → prints message, returns null
    │
    ├── Fare is calculated (flat ₹250.0)
    │
    ├── Trip is built via TripBuilder
    │       ├── withRider(rider)
    │       ├── withPickupLocation(pickup)
    │       ├── withDropoffLocation(dropoff)
    │       └── withFare(fare)
    │           └── Trip created with status: REQUESTED
    │               and state: RequestedState
    │
    ├── Trip stored in trips map
    │
    └── Nearby drivers are notified (printed to console)
```

---

## 5. Driver Accepts the Ride
```
service.acceptRide(driverId, tripId)
    │
    ├── Driver status → IN_TRIP
    │
    └── trip.assignDriver(driver)
            └── RequestedState.assign()
                    ├── trip.setDriver(driver)
                    ├── trip.setStatus(ASSIGNED)
                    └── trip.setState(new AssignedState())
```

---

## 6. Trip Starts
```
service.startTrip(tripId)
    └── trip.startTrip()
            └── AssignedState.start()
                    ├── trip.setStatus(IN_PROGRESS)
                    └── trip.setState(new InProgressState())
```

---

## 7. Trip Ends
```
service.endTrip(tripId)
    │
    ├── trip.endTrip()
    │       └── InProgressState.end()
    │               ├── trip.setStatus(COMPLETED)
    │               └── trip.setState(new CompletedState())
    │
    ├── driver.setStatus(ONLINE)            ← Driver available again
    ├── driver.setCurrentLocation(dropoff)  ← Driver location updated
    ├── driver.addTripToHistory(trip)
    └── rider.addTripToHistory(trip)
```

---

## 8. Trip State Machine

```
REQUESTED ──→ ASSIGNED ──→ IN_PROGRESS ──→ COMPLETED
    │              │              │
    │         (assign)        (start)        (end)
    │
    └── Invalid transitions print an error message and do nothing
```

### Valid Transitions

| Current State | assign() | start()  | end()    |
|---------------|----------|----------|----------|
| REQUESTED     | ✅ → ASSIGNED | ❌ | ❌ |
| ASSIGNED      | ❌ | ✅ → IN_PROGRESS | ❌ |
| IN_PROGRESS   | ❌ | ❌ | ✅ → COMPLETED |
| COMPLETED     | ❌ | ❌ | ❌ |

---

## 9. Full Happy Path (end-to-end)

```
1. service.getInstance()
2. service.setDriverMatchingStrategy(...)
3. service.registerRider("Alice", ...)          → alice
4. service.registerDriver("Bob", ..., location) → bob
5. bob.setStatus(ONLINE)
6. trip = service.requestRide(alice.getId(), pickup, dropoff)
7. service.acceptRide(bob.getId(), trip.getId())
8. service.startTrip(trip.getId())
9. service.endTrip(trip.getId())
10. alice.getTripHistory() → [trip]
11. bob.getTripHistory()   → [trip]
```

---

## 10. Driver Matching Logic

`NearestDriverMatchingStrategy` filters and ranks drivers as follows:

1. Driver status must be `ONLINE`
2. Driver must be within **5.0 distance units** of the pickup location
3. Distance is calculated using **Euclidean distance** between coordinates
4. Results are **sorted nearest-first**

If no drivers pass all filters, the ride request returns `null`.
