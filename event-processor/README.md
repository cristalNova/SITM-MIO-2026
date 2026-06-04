# Event Processor Module

**Role**: Orchestrator and Filter
**Responsibility**: Receives datagrams from Bus Simulator, validates data integrity, normalizes coordinates, classifies events, and routes to Data Center and Visualizer

## Quick Start

```bash
# Run on default port 10000
gradle runProcessor

# Run on custom port
gradle runProcessor --args="11000"
```

## Services

### Main Service: DatagramReceiver

**Endpoint**: `tcp localhost:10000`

**Methods**:
- `receiveDatagram(Datagram)` - Process single datagram
- `receiveDatagramBatch(Datagram[])` - Process batch
- `getStatus()` - Service uptime and statistics
- `getStatistics()` - Per-bus processing statistics

## Processing Pipeline

```
Incoming Datagram
    │
    ├─ Validation
    │  ├─ Check busId not empty
    │  └─ Check coordinates within bounds
    │
    ├─ Normalization
    │  └─ Round coordinates to 5 decimal places
    │
    ├─ Classification
    │  └─ Determine criticality (LOW/MEDIUM/HIGH/CRITICAL)
    │
    ├─ Route to Data Center
    │  └─ archiveService.storeDatagram()
    │
    └─ Notify Visualizer
       └─ vizService.updateLocation()
```

## Event Criticality

| Speed | Criticality |
|-------|------------|
| > 80 km/h | HIGH |
| 60-80 km/h | MEDIUM |
| < 60 km/h | LOW |

## Configuration

Edit `src/main/resources/logback.xml` for logging:
- DEBUG: Detailed processing logs
- INFO: Service lifecycle events
- WARN: Validation warnings
- ERROR: Processing failures

## Implementation

- **Main Class**: `com.sitm.mio.event_processor.EventProcessorApp`
- **Service**: `com.sitm.mio.event_processor.DatagramReceiverImpl`
- **Server Port**: 10000 (configurable)
- **Threading**: Thread pool size 50 max

## Architecture

```
┌─────────────┐
│ Bus Sim     │
│ (Client)    │
└────────┬────┘
         │ ICE RPC
         ▼
┌─────────────────────┐
│ Event Processor     │ ← You are here
│ - Validation        │
│ - Normalization     │
│ - Classification    │
└────┬────────┬───────┘
     │        │
     │ RPC    │ RPC
     ▼        ▼
┌──────────┐ ┌──────────┐
│Data Ctr  │ │Visualizer│
└──────────┘ └──────────┘
```

## Testing

```bash
# Run tests
gradle test

# Test specific class
gradle test --tests='*DatagramReceiverImplTest'

# Run with debug logging
gradle runProcessor --debug

# Connect client from another terminal
gradle :bus-simulator:runSimulator
```

## Monitoring

```bash
# Get service status
# Need to implement ICE client to call getStatus()

# View logs
tail -f event-processor/logs/event-processor.log

# Monitor processing statistics
grep "Statistics" event-processor/logs/event-processor.log
```

## Extending the Service

### Add New Processing Step

1. Edit `DatagramReceiverImpl.processDatagram()`:

```java
private void processDatagram(sitm.mio.common.Datagram datagram) {
    // ... existing validation ...
    
    // NEW: Add custom processing
    customTransformation(datagram);
    
    // ... existing routing ...
}

private void customTransformation(sitm.mio.common.Datagram dg) {
    // Your logic here
}
```

2. Rebuild and test:
```bash
gradle clean build
gradle runProcessor
```

### Add New Output Destination

1. Connect to new service in `processDatagram()`:

```java
MyServicePrx service = ...; // Connect to service
service.methodName(datagram);
```

2. Register proxy creation in `EventProcessorApp.main()`

## Troubleshooting

**Port already in use**:
```bash
lsof -ti:10000 | xargs kill -9
```

**Cannot connect to Data Center**:
- Ensure Data Center is running on port 10001
- Check network connectivity

**Invalid datagram errors**:
- Verify CSV data format in Bus Simulator
- Check latitude/longitude bounds: ±90 / ±180

## Files

- `src/main/java/sitm/event_processor/EventProcessorApp.java` - Entry point
- `src/main/java/sitm/event_processor/DatagramReceiverImpl.java` - Service implementation
- `src/main/slice/EventProcessor.ice` - ICE interface definition
- `src/main/slice/Common.ice` - Shared data types
- `build.gradle` - Gradle configuration
