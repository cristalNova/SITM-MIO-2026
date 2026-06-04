# Aplication Server Module

**Role**: Communication Intermediary
**Responsibility**: Provides real-time visualization data, user management, and analytics services

## Quick Start

```bash
# Run on default port 10002
gradle runAppServer

# Run on custom port
gradle runAppServer --args="11002"
```

## Services

### 1. VisualizationService

**Real-time bus location tracking**
- `getCurrentLocation(busId)` - Get latest position of a bus
- `getAllCurrentLocations()` - Get all current bus locations

### 2. UserService

**User management and zone assignment**
- `getAssignedZones(userId)` - Get user's assigned zones
- `getBusesInZones(userId)` - Get buses within user's zones
- `isBusInUserZone(userId, busId)` - Check permission

### 3. AnalyticsService

**Analytics and reporting**
- `getLineAverageSpeed(lineId, month)` - Monthly average speed
- `estimateTripDuration(lineId, distance)` - ETA calculation
- `getMonthlyTrend(lineId, months)` - Historical trend

## User Zone System

**Concept**: Collaborators can only see buses in their assigned zones

**Sample Data**:
```
user_001 → [norte, centro]
user_002 → [sur]
user_003 → [oriente, occidente]
```

**Queries**:
```java
// Get zones for user
String[] zones = userService.getAssignedZones("user_001");
// → ["norte", "centro"]

// Get buses in those zones
String[] buses = userService.getBusesInZones("user_001");
// → ["BUS001", "BUS002", "BUS006", "BUS007", "BUS008"]

// Check permission
boolean allowed = userService.isBusInUserZone("user_001", "BUS001");
// → true
```

## Architecture

```
Aplication Server ← You are here

Provides services to:
- Visualizer Client (real-time locations)
- Aplication Server (zone queries)

Consumes from:
- Data Center (historical analytics)
- Event Processor (real-time updates via callback)

           │
           ▼
┌─────────────────────────┐
│ VisualizationService    │ (Real-time locations)
│ UserService             │ (Zone management)
│ AnalyticsService        │ (Reports)
└──────┬──────────────────┘
       │
       └─ Queries from
          - Data Center (reports)
          - Event Processor (updates)
```

## Configuration

### Logging

Edit `src/main/resources/logback.xml`:
- DEBUG: Detailed service calls
- INFO: Service lifecycle
- WARN: Zone boundary warnings

### User Zones

Add zones in `UserServiceImpl.initializeSampleUsers()`:

```java
userZones.put("user_004", new HashSet<>(
    Arrays.asList("nuevaZona", "otra")
));
```

Then add buses to those zones:

```java
private Set<String> getBusesForZone(String zone) {
    Map<String, Set<String>> zoneBuses = new HashMap<>();
    zoneBuses.put("nuevaZona", new HashSet<>(
        Arrays.asList("BUS012", "BUS013")
    ));
    return zoneBuses.getOrDefault(zone, new HashSet<>());
}
```

## Testing

```bash
# Run tests
gradle test

# Test specific service
gradle test --tests='*UserServiceImplTest'

# Run server
gradle runAppServer

# Test from another terminal (visualizer or custom client)
gradle :visualizer-client:runVisualizer
```

## Sample Operations

### Get Current Locations

```java
Location[] locations = vizService.getAllCurrentLocations();
for (Location loc : locations) {
    System.out.println(loc.busId + " at (" + loc.latitude + ", " + loc.longitude + ")");
}
```

### Calculate Trip Duration

```java
float estimatedMinutes = analyticsService.estimateTripDuration("L101", 10.5f);
// For 10.5 km route, ~16 minutes (assuming 40 km/h average)
```

### Get Monthly Trend

```java
SpeedStatistics[] trend = analyticsService.getMonthlyTrend("L101", 6);
// Returns last 6 months of statistics
```

## Performance Considerations

1. **Location Cache**: Updates every 1 second from Event Processor
2. **User Permissions**: Evaluated at query time
3. **Analytics**: Cached for 5 minutes (configurable)

## Extending the Service

### Add New Zone Type

1. Create zone structure in `UserServiceImpl`:

```java
private Map<String, Set<String>> zoneRegions = new HashMap<>(); // Geographic regions

private Set<String> getBusesInRegion(String region) {
    // Implement spatial query
}
```

2. Add query method to service interface

3. Rebuild:
```bash
gradle clean build
```

### Add Custom Analytics

1. Add method to `AnalyticsService`:

```java
public float getAverageConsumption(String lineId) {
    // Query fuel consumption data
    return 5.2f; // km per liter
}
```

2. Implement in `AnalyticsServiceImpl`

3. Rebuild and test

## Monitoring

```bash
# View logs
tail -f aplication-server/logs/aplication-server.log

# Monitor active users
grep "UserService" aplication-server/logs/aplication-server.log

# Check zone queries
grep "getBusesInZones" aplication-server/logs/aplication-server.log
```

## Troubleshooting

**Port already in use**:
```bash
lsof -ti:10002 | xargs kill -9
```

**No location updates**:
- Ensure Event Processor is sending updates
- Check network connectivity
- Verify callback registration

**Zone queries return empty**:
- Check user exists in database
- Verify user has zones assigned
- Check buses are mapped to those zones

## Files

- `src/main/java/sitm/aplication_server/AplicationServerApp.java` - Entry point
- `src/main/java/sitm/aplication_server/VisualizationServiceImpl.java` - Location service
- `src/main/java/sitm/aplication_server/UserServiceImpl.java` - User management
- `src/main/java/sitm/aplication_server/AnalyticsServiceImpl.java` - Analytics service
- `src/main/slice/AplicationServer.ice` - ICE interface definition
- `build.gradle` - Gradle configuration

## Future Enhancements

- [ ] Database persistence for users and zones
- [ ] REST API wrapper for web clients
- [ ] Real-time Websocket updates
- [ ] Advanced GIS integration for zone boundaries
- [ ] Permission-based analytics filtering
- [ ] User activity audit logging
