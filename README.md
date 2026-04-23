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

# Ride Sharing Service — APIs & Data Model
---

## APIs

### 1. Ride Request
`POST /rides`

**Request**
```json
{
  "rider_id": "string",
  "pickup_location": { "lat": 12.9716, "lon": 77.5946 },
  "destination": { "lat": 12.9352, "lon": 77.6245 },
  "vehicle_type": "mini | sedan | suv",
  "payment_method": "card | cash | wallet",
  "idempotency_key": "unique-key"
}
```
**Response**
```json
{ "ride_id": "uuid", "status": "SEARCHING" }
```

---

### 2. Fare Estimation
`POST /rides/fare-estimate`

**Request**
```json
{
  "pickup_location": { "lat": 12.9716, "lon": 77.5946 },
  "destination": { "lat": 12.9352, "lon": 77.6245 },
  "vehicle_type": "mini"
}
```
**Response**
```json
{
  "estimate_id": "uuid",
  "estimated_fare": 180,
  "surge_multiplier": 1.5,
  "valid_till": "timestamp"
}
```

---

### 3. Confirm Ride
`POST /rides/confirm`
> Triggers async dispatch via Kafka/queue.

**Request**
```json
{
  "rider_id": "string",
  "estimate_id": "uuid",
  "payment_method": "card",
  "idempotency_key": "unique-key"
}
```
**Response**
```json
{ "ride_id": "uuid", "status": "SEARCHING" }
```

---

### 4. Driver Accept
`POST /drivers/{driver_id}/accept`

**Request**
```json
{ "ride_id": "uuid" }
```
**Response**
```json
{ "status": "ACCEPTED" }
```

---

### 5. Driver Location Update
`POST /drivers/{driver_id}/location`
> 1–2 updates/sec. Writes to Redis (GEOADD) and optionally Kafka.

**Request**
```json
{ "lat": 12.9716, "lon": 77.5946, "timestamp": 1710000000 }
```
**Response**
```json
{ "status": "OK" }
```

---

### 6. Cancel Ride
`POST /rides/{ride_id}/cancel`

**Request**
```json
{ "cancelled_by": "rider | driver", "reason": "string" }
```
**Response**
```json
{ "status": "CANCELLED" }
```

---

### 7. Payment
`POST /payments/charge`

**Request**
```json
{ "ride_id": "uuid", "amount": 200, "payment_method": "card" }
```
**Response**
```json
{ "status": "SUCCESS", "transaction_id": "txn_123" }
```

---

## Event-Driven Flow

| Event | Payload |
|---|---|
| `RIDE_REQUESTED` | `ride_id`, `pickup_location`, `vehicle_type` |
| `DRIVER_ASSIGNED` | `ride_id`, `driver_id` |
| `RIDE_COMPLETED` | `ride_id`, `fare` |

---

## ERD

### Trip
| Field | Notes |
|---|---|
| `id` | PK |
| `rider_id` | |
| `driver_id` | |
| `status` | `SEARCHING`, `ASSIGNED`, `ONGOING`, `COMPLETED`, `CANCELLED` |
| `pickup_lat`, `pickup_lon` | |
| `drop_lat`, `drop_lon` | |
| `fare` | |
| `surge_multiplier` | |
| `created_at`, `updated_at` | |

### Driver
| Field | Notes |
|---|---|
| `id` | PK |
| `status` | `ONLINE`, `OFFLINE`, `BUSY` |
| `rating` | |
| `vehicle_type` | |
| `region` | |
| `last_lat`, `last_lon`, `last_updated_at` | |

### RideRequest
| Field | Notes |
|---|---|
| `id` | PK |
| `rider_id` | |
| `estimate_id` | |
| `status` | `INITIATED`, `SEARCHING`, `EXPIRED` |
| `created_at` | |

# Resilience Plan

## 1. Retries
- Apply to: driver notification, payment, downstream service calls
- Strategy: Exponential Backoff + Jitter — max 3–5 retries, 200–500ms timeout per attempt
- On exhausted retries → move to next driver, never block

## 2. Backpressure
- Ride requests → Kafka queue → Dispatch consumes at safe rate
- Rate limit at API Gateway (per user/IP)
- Load shed under overload: return `SYSTEM_OVERLOADED` with `retry_after`
- Adaptive dispatch: reduce search radius and retry count under stress

## 3. Circuit Breakers
Apply to: Payment, Notification, external APIs.

| State | Behavior |
|---|---|
| CLOSED | Normal operation |
| OPEN | Fail fast, skip calls |
| HALF-OPEN | Test if dependency recovered |

On payment circuit open → mark ride `PAYMENT_PENDING`, retry async later.

## 4. Failure Modes

**Driver accept race condition** — two drivers accept same ride
```sql
UPDATE trip SET driver_id = ? WHERE id = ? AND driver_id IS NULL;
```
Only one write wins.

**Driver not responding** — wait 5s, timeout, move to next driver

**Redis down** — fall back to DB region-based driver lookup, or return `NO_DRIVERS_AVAILABLE`

**Payment failure** — mark `PAYMENT_PENDING`, retry via queue, notify user

**Dispatch service down** — Kafka retains events, auto-recovers on restart

**Network partition** — driver marked offline after no heartbeat (10–15s), use Redis TTL

## 5. Idempotency
Store `idempotency_key` with a unique constraint to prevent duplicate rides and payments.
```sql
UNIQUE (rider_id, idempotency_key)
```

## 6. Timeouts

| Call | Timeout |
|---|---|
| Driver notify | 200–300ms |
| Payment | 500–800ms |
| Redis query | < 50ms |

## 7. Graceful Degradation
Under high load: disable surge recalculation, serve cached fare, reduce driver search radius, surface "High demand" message to user.

## 8. Observability
- **Metrics**: ride request latency, driver match time, retry count, failure rate
- **Alerts**: high dispatch latency, payment failure spike
- **Tools**: Prometheus + Grafana, Jaeger (distributed tracing)


# Bonus Feature

## Multi-Hop Ride Pooling

**Problem** — Current pooling only matches riders at request time, causing low match rates and high detours.

**Idea** — A single trip picks up and drops multiple riders in an optimized order, dynamically adjusting route in real-time.
```
A → C → B → D
```

---

### APIs

**Create Pool Ride** `POST /rides/pool`
```json
{
  "rider_id": "r1",
  "pickup": { "lat": 12.97, "lon": 77.59 },
  "destination": { "lat": 12.93, "lon": 77.62 },
  "max_detour_minutes": 5
}
```

**Join Existing Pool** `POST /rides/{ride_id}/join`
```json
{ "rider_id": "r2", "pickup": {}, "destination": {} }
```

**Get Route Plan** `GET /rides/{ride_id}/route`
```json
{
  "stops": [
    { "type": "pickup", "rider_id": "r1" },
    { "type": "pickup", "rider_id": "r2" },
    { "type": "drop",   "rider_id": "r1" },
    { "type": "drop",   "rider_id": "r2" }
  ],
  "estimated_time": 25
}
```

---

### Data Model

**PoolTrip** — `id`, `driver_id`, `status`, `current_route_json`, `capacity`, `available_seats`, `created_at`

**PoolRider** — `id`, `trip_id`, `rider_id`, `pickup_lat`, `pickup_lon`, `drop_lat`, `drop_lon`, `status`

---

### Matching Algorithm

1. **Candidate Selection** — find active pool trips within 3–5 km via Redis
2. **Feasibility Check** — simulate inserting new rider at all positions in existing route
3. **Cost Function** — minimize `α·DetourTime + β·DistanceIncrease − γ·PoolEfficiency`
4. **Accept/Reject** — if detour < threshold → join trip, else create new trip

Route optimization uses greedy insertion + 2-opt, capped at 2–4 riders (TSP approximation).

---

### Resilience

| Case | Handling |
|---|---|
| Route explosion | Cap max stops at 4–6 |
| Rider cancels | Recompute route, adjust fare split |
| Driver rejects pool | Fallback to solo ride |

---

### Pricing
```
Base Fare + Distance Share + Detour Discount
```

**Benefits** — higher driver utilization, cheaper rides, fewer vehicles on road.