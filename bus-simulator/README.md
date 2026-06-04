# Bus Simulator Module

**Role**: Producer of events
**Responsibility**: Reads CSV historical bus data and generates datagram stream simulating real-time bus movement

## Quick Start

```bash
# Run with default settings (connects to localhost:10000)
gradle runSimulator

# Run with custom Event Processor address
gradle runSimulator --args="192.168.1.100 10000"
```

## Configuration

The simulator reads bus data from: `src/main/resources/bus_data.csv`

CSV Format:
```
bus_id,timestamp,latitude,longitude,speed_kmh,route,odometer
BUS001,1717408000000,3.4372,-76.5188,25.5,101,15420.2
```

## Implementation

- **Main Class**: `com.sitm.mio.bus_simulator.BusSimulatorApp`
- **Engine**: `com.sitm.mio.bus_simulator.SimulatorEngine`
- **Batch Size**: 100 datagrams per request
- **Send Interval**: 1 second between batches

## Architecture

```
CSV File
    │
    ├─ CSV Reader
    │
    ├─ Datagram Generator
    │
    └─ Event Processor (ICE Client)
       └─ receiveDatagramBatch()
```

## Adding Custom Data

1. Edit `src/main/resources/bus_data.csv`
2. Add rows with bus tracking data
3. Ensure columns match expected format
4. Run simulator again

## Testing

```bash
# Run tests
gradle test

# Run with debug logging
gradle runSimulator --debug

# Verify Event Processor connection
gradle :event-processor:runProcessor  # In another terminal
gradle runSimulator
```

## Troubleshooting

**Connection refused**:
- Ensure Event Processor is running on port 10000
- Try: `gradle :event-processor:runProcessor`

**Invalid CSV format**:
- Check CSV headers match expected columns
- Ensure numeric fields contain valid numbers

**Port already in use**:
- Kill process on port 10000
- Or run Event Processor on different port

## Files

- `src/main/java/sitm/bus_simulator/BusSimulatorApp.java` - Entry point
- `src/main/java/sitm/bus_simulator/SimulatorEngine.java` - CSV reader and sender
- `src/main/resources/bus_data.csv` - Sample data
- `src/main/slice/Common.ice` - Common data types
- `build.gradle` - Gradle configuration
