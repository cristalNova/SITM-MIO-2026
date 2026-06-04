# SITM-MIO 2026 - Architecture Documentation

## System Architecture

### High-Level Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                     SITM-MIO Distributed System                │
│                      (ZeroC ICE Framework)                      │
└─────────────────────────────────────────────────────────────────┘

┌──────────────────┐
│  Bus Simulator   │ (ICE Client)
│  - CSV Reader    │ ──TCP:10000──┐
│  - Data Generator│              │
└──────────────────┘              │
                                  │
                          ┌───────▼────────┐
                          │ Event Processor │ (ICE Server/Client)
                          │ - Validation    │ ──TCP:10001──┐
                          │ - Normalization │              │
                          │ - Routing       │              │
                          └────┬────────────┘              │
                               │                          │
                               │ (Callback)               │
                               │                   ┌──────▼────────┐
                               │                   │  Data Center   │ (ICE Server)
                               │                   │  - Storage     │
                               └──────┐            │  - Analytics   │
                                      │            └────────────────┘
                          ┌───────────▼────────┐
                          │ Aplication Server  │ (ICE Server)
                          │ - Visualization    │ ──TCP:10002──┐
                          │ - User Management  │              │
                          │ - Analytics API    │              │
                          └────────────────────┘              │
                                   ▲                         │
                                   │ (ICE Client)            │
                                   └─────────TCP──────────────┘
                          
                          ┌──────────────────┐
                          │ Visualizer Client │ (ICE Client)
                          │ - JavaFX GUI      │
                          │ - Real-time Map   │
                          │ - Reports         │
                          └──────────────────┘
```

## Component Responsibilities

### 1. Bus Simulator Module
**Package**: `com.sitm.mio.bus_simulator`

**Components**:
- `BusSimulatorApp`: Entry point, initializes ICE communicator
- `SimulatorEngine`: Reads CSV data and sends to Event Processor
- CSV Reader: Parses historical bus data

**Interactions**:
- **Output**: Sends `Datagram` objects to Event Processor via RPC
- **Protocol**: ICE TCP/UDP to `DatagramReceiver` on port 10000

**Key Flows**:
1. Read CSV file with bus location and speed data
2. Transform each row to `Datagram` object
3. Send in batches (default 100) to Event Processor
4. Simulate real-time with 1-second intervals between batches

### 2. Event Processor Module
**Package**: `com.sitm.mio.event_processor`

**Components**:
- `EventProcessorApp`: Entry point, creates ICE server
- `DatagramReceiverImpl`: ICE service implementation
  - Validates datagram integrity
  - Normalizes GPS coordinates (5 decimal places)
  - Classifies event criticality
  - Routes to Data Center and Visualizer

**Interfaces Implemented**:
- `DatagramReceiver`: Main service interface
  - `receiveDatagram(Datagram)`: Single datagram
  - `receiveDatagramBatch(Datagram[])`: Batch processing
  - `getStatus()`: Service status
  - `getStatistics()`: Processing statistics

**Criticality Classification**:
- Speed > 80 km/h: **HIGH**
- Speed 60-80 km/h: **MEDIUM**
- Speed < 60 km/h: **LOW**

**ICE Configuration**:
- Server port: 10000
- Service identity: `DatagramReceiver/EventProcessor`

### 3. Data Center Module
**Package**: `com.sitm.mio.data_center`

**Components**:
- `DataCenterApp`: Entry point
- `ArchiveServiceImpl`: Datagram storage
- `ReportProviderImpl`: Historical analytics
- `StorageManagerImpl`: Database management

**Interfaces Implemented**:
1. **ArchiveService**:
   - `storeDatagram(Datagram)`: Store single record
   - `storeDatagramBatch(Datagram[])`: Batch storage
   - `getRecentData(busId, limit)`: Query recent records

2. **ReportProvider**:
   - `getAverageSpeed(lineId, year, month)`: Monthly average
   - `getMonthlyStatistics(lineId, year, month)`: Full statistics
   - `getYearlyStatistics(lineId, year)`: All 12 months

3. **StorageManager**:
   - `getDatabaseSize()`: Storage consumption
   - `getRecordCount()`: Total records
   - `cleanupOldRecords(beforeTimestamp)`: Maintenance

**Current Implementation**:
- In-memory storage (for development)
- Sample statistics cache (pre-populated)

**Production Implementation**:
- PostgreSQL via Hibernate ORM
- Index on (busId, timestamp) for fast queries
- Partitioning by date for scalability

**ICE Configuration**:
- Server port: 10001
- Service identities: 
  - `ArchiveService/DataCenter`
  - `ReportProvider/DataCenter`
  - `StorageManager/DataCenter`

### 4. Aplication Server Module
**Package**: `com.sitm.mio.aplication_server`

**Components**:
- `AplicationServerApp`: Entry point
- `VisualizationServiceImpl`: Real-time location tracking
- `UserServiceImpl`: Zone management
- `AnalyticsServiceImpl`: Reporting engine

**Interfaces Implemented**:
1. **VisualizationService**:
   - `getCurrentLocation(busId)`: Get latest position
   - `getAllCurrentLocations()`: All bus positions

2. **UserService**:
   - `getAssignedZones(userId)`: User's zones
   - `getBusesInZones(userId)`: Buses in user's zones
   - `isBusInUserZone(userId, busId)`: Permission check

3. **AnalyticsService**:
   - `getLineAverageSpeed(lineId, month)`: Monthly trend
   - `estimateTripDuration(lineId, distance)`: ETA calculation
   - `getMonthlyTrend(lineId, months)`: Historical trend

**User Zone System**:
- Users have assigned zones (e.g., "norte", "sur", "centro")
- Only see buses within their zones
- Zones delimit data visibility for collaborators

**ICE Configuration**:
- Server port: 10002
- Service identities:
  - `VisualizationService/AplicationServer`
  - `UserService/AplicationServer`
  - `AnalyticsService/AplicationServer`

### 5. Visualizer Client Module
**Package**: `com.sitm.mio.visualizer_client`

**Components**:
- `VisualizerClientApp`: Entry point, connects to servers
- `VisualizerGUI`: JavaFX GUI (placeholder)

**Features** (Placeholder):
- Real-time map display
- Bus location markers
- Speed color coding
- Interactive analytics dashboard
- Monthly statistics charts

**Update Frequency**:
- Location refresh: 1 second
- Analytics cache: 5 minutes

**Connections**:
- Client to Aplication Server (ICE):
  - `VisualizationService` for locations
  - `AnalyticsService` for reports
  - `UserService` for zone validation

## ICE Communication Patterns

### Pattern 1: Unidirectional Send (Bus Simulator → Event Processor)

```
Bus Simulator (Client)
    │
    ├─ Create ICE Communicator
    ├─ Resolve proxy: "DatagramReceiver:tcp -h localhost -p 10000"
    └─ Call receiveDatagramBatch(datagrams)
            │
            ▼
Event Processor (Server)
    ├─ Listen on port 10000
    ├─ Receive batch request
    ├─ Process each datagram
    └─ Return (void or acknowledgement)
```

### Pattern 2: Bidirectional RPC (Visualizer → Aplication Server)

```
Visualizer Client (Client)              Aplication Server (Server)
    │                                           ▲
    │ connectTo("VisualizationService")       │
    │ at localhost:10002                       │
    ├────────────────────────────────────────→ Listen :10002
    │                                           │
    │ call getAllCurrentLocations()            │
    ├────────────────────────────────────────→ processRequest()
    │                                           │
    │ ← return Location[]                      │
    │←────────────────────────────────────────
    │
    │ // Refresh every 1 second
    └─► Repeat above
```

### Pattern 3: Callback/Subscribe (Future Enhancement)

```
Event Processor (Server)            Visualizer (Subscriber/Client)
    │                                      ▲
    ├─ Maintain subscriber list            │
    ├─ Receive datagram                    │
    │                                      │
    │ foreach subscriber                   │
    └──────► onLocationUpdate(Location)    │
               │                           │
               └──────────────────────────→
                   Client-side callback
```

## Data Flow Example

### Scenario: Bus enters restricted zone

```
1. Bus Simulator reads CSV
   BUS001, 2026-06-03 12:34:56, 3.4372, -76.5188, 25.5 km/h

2. Send to Event Processor
   receiveDatagram({
     busId: "BUS001",
     timestamp: 1717408496000,
     latitude: 3.4372,
     longitude: -76.5188,
     speedKmh: 25.5,
     route: 101
   })

3. Event Processor validates & processes
   - Check lat/lon bounds ✓
   - Normalize: lat=3.43720, lon=-76.51880
   - Classify: speedKmh=25.5 → CRITICALITY.LOW
   
4. Route to Data Center
   archiveService.storeDatagram(normalizedDatagram)

5. Notify Visualizer
   vizService.updateLocation({
     busId: "BUS001",
     latitude: 3.43720,
     longitude: -76.51880,
     timestamp: 1717408496000
   })

6. Visualizer queries Analytics
   analyticsService.getLineAverageSpeed("L101", month=6)
   → 42.5 km/h

7. Update GUI map marker
   - Color: Green (normal speed)
   - Position: (3.43720, -76.51880)
   - Label: "BUS001 - 25 km/h"
```

## Package Structure

### Package Naming Convention

```
com.sitm.mio.{module_name}.{component_type}
```

Examples:
- `com.sitm.mio.bus_simulator.BusSimulatorApp`
- `com.sitm.mio.event_processor.DatagramReceiverImpl`
- `com.sitm.mio.data_center.ArchiveServiceImpl`
- `com.sitm.mio.aplication_server.AnalyticsServiceImpl`

### Sub-packages (Optional)

```
com.sitm.mio.{module_name}.
├── service/    - Service implementations
├── model/      - Data models
├── util/       - Utility classes
├── config/     - Configuration classes
└── client/     - ICE client proxies
```

## Build and Compilation

### Gradle Tasks

```bash
# Slice compilation (automatic)
gradle compileSlice

# Java compilation with generated classes
gradle compileJava

# Full build
gradle build

# Run specific service
gradle :event-processor:runProcessor

# Generate IDE configuration
gradle idea
```

### Generated Files

Source `.ice` files:
```
event-processor/src/main/slice/Common.ice
event-processor/src/main/slice/EventProcessor.ice
data-center/src/main/slice/DataCenter.ice
aplication-server/src/main/slice/AplicationServer.ice
```

Generate to:
```
{module}/src/generated/java/sitm/mio/{module}/*.java
```

Example generated files:
- `sitm.mio.common.Datagram.java`
- `sitm.mio.event_processor.DatagramReceiver.java`
- `sitm.mio.event_processor.DatagramReceiverPrx.java` (client proxy)
- `sitm.mio.event_processor.DatagramReceiverHelper.java`

## Testing Strategy

### Unit Testing

```java
// Example: Test Datagram validation
@Test
public void testInvalidCoordinates() {
    Datagram dg = new Datagram();
    dg.latitude = 95.0; // Invalid
    
    assertThrows(DataProcessingException.class, 
                 () -> processor.validateDatagram(dg));
}
```

### Integration Testing

```java
// Example: Test Event Processor → Data Center flow
@Test
public void testDatagramFlow() {
    // Start servers
    eventProcessor.start(10000);
    dataCenter.start(10001);
    
    // Send datagram
    client.receiveDatagram(createSampleDatagram());
    
    // Verify storage
    assertEquals(1, dataCenter.getRecordCount());
}
```

## Deployment

### Development (Single Machine)

```bash
# Terminal 1: Data Center
gradle :data-center:runDataCenter

# Terminal 2: Event Processor
gradle :event-processor:runProcessor

# Terminal 3: Aplication Server
gradle :aplication-server:runAppServer

# Terminal 4: Bus Simulator
gradle :bus-simulator:runSimulator

# Terminal 5: Visualizer
gradle :visualizer-client:runVisualizer
```

### Production (Multi-Machine)

Services can be deployed on different servers:
- **data-center-server.company.com:10001**
- **event-processor-server.company.com:10000**
- **app-server.company.com:10002**
- **visualizer clients**: Any machine on network

Update proxy addresses in client code:
```java
String proxy = "DatagramReceiver:tcp -h data-center-server.company.com -p 10000";
```

## Performance Considerations

1. **Batch Processing**: Event Processor sends datagrams in batches (100 per request)
2. **Threading**: ICE ThreadPool configured with SizeMax=50-100
3. **Caching**: Aplication Server caches recent locations
4. **Database**: Data Center uses HikariCP connection pooling (20 connections)

## Security Considerations (Future)

- [ ] ICE SSL/TLS encryption
- [ ] Authentication tokens
- [ ] Authorization by zone
- [ ] Audit logging
- [ ] Input validation and sanitization

## Monitoring and Diagnostics

Services expose status endpoints:
- `eventProcessor.getStatus()`: Uptime, processed count
- `eventProcessor.getStatistics()`: Per-bus statistics
- `dataCenter.getDatabaseSize()`: Storage usage
- Logback configuration for structured logging

## References

- ZeroC ICE Documentation: https://zeroc.com/downloads/ice
- Gradle Documentation: https://docs.gradle.org
- Java 21 Documentation: https://docs.oracle.com/en/java/javase/21/
