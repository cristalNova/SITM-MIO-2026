# SITM-MIO 2026 - Distributed System with ZeroC ICE

Multi-module Gradle project for SITM-MIO (Sistema Inteligente de Transporte Masivo - Monitoreo y Visualización de Información Operacional) with ZeroC ICE framework for distributed communication.

## Project Overview

This is a **5-module distributed system** designed to monitor and analyze public transportation (buses) in real-time:

```
Bus Simulator → Event Processor → Data Center
                     ↓
            Aplication Server ← Visualizer Client
```

### Modules

1. **Bus Simulator** (`bus-simulator`)
   - Role: Producer of events
   - Reads CSV historical data and generates datagram stream
   - Acts as ICE client to Event Processor

2. **Event Processor** (`event-processor`)
   - Role: Orchestrator and filter
   - Receives datagrams, validates, normalizes coordinates
   - Classifies events by criticality
   - Routes to Data Center and notifies Visualizer

3. **Data Center** (`data-center`)
   - Role: Persistent store
   - Stores datagrams for historical analysis
   - Provides reporting and analytics services

4. **Aplication Server** (`aplication-server`)
   - Role: Communication intermediary
   - Provides visualization service (real-time locations)
   - User management and zone assignment
   - Analytics and trip estimation

5. **Visualizer Client** (`visualizer-client`)
   - Role: Consumer and presentation
   - GUI showing buses on map in real-time
   - Displays speed reports and analytics

## Technology Stack

- **Java**: 21
- **Build Tool**: Gradle 8.x (Groovy DSL)
- **Distributed Framework**: ZeroC ICE 3.7.10
- **Logging**: SLF4J + Logback
- **GUI**: JavaFX 21.0.1
- **Database**: PostgreSQL (for production Data Center)
- **Other**: Apache Commons CSV, Hibernate ORM, Spring Boot

## Project Structure

```
sitm-mio-2026/
├── settings.gradle                 # Multi-project configuration
├── build.gradle                    # Root build script
├── gradle/
│   └── wrapper/                    # Gradle wrapper
├── bus-simulator/
│   ├── build.gradle
│   └── src/
│       ├── main/
│       │   ├── java/sitm/bus_simulator/
│       │   ├── resources/
│       │   └── slice/
│       └── test/
├── event-processor/
│   ├── build.gradle
│   └── src/
│       ├── main/
│       │   ├── java/sitm/event_processor/
│       │   ├── resources/
│       │   └── slice/
│       └── test/
├── data-center/
│   ├── build.gradle
│   └── src/
│       ├── main/
│       │   ├── java/sitm/data_center/
│       │   ├── resources/
│       │   └── slice/
│       └── test/
├── aplication-server/
│   ├── build.gradle
│   └── src/
│       ├── main/
│       │   ├── java/sitm/aplication_server/
│       │   ├── resources/
│       │   └── slice/
│       └── test/
└── visualizer-client/
    ├── build.gradle
    └── src/
        ├── main/
        │   ├── java/sitm/visualizer_client/
        │   ├── resources/
        │   └── slice/
        └── test/
```

## Building the Project

### Prerequisites

- Java 21 JDK
- Gradle 8.x (included via wrapper)

### Build Commands

```bash
# Clean build
gradle clean

# Build all modules
gradle build

# Build specific module
gradle :bus-simulator:build
gradle :event-processor:build
gradle :data-center:build
gradle :aplication-server:build
gradle :visualizer-client:build
```

## Running the Modules

### Start Data Center (first)

```bash
gradle :data-center:runDataCenter
```

Server will listen on port `10001`

### Start Event Processor

```bash
gradle :event-processor:runProcessor
```

Server will listen on port `10000`

### Start Aplication Server

```bash
gradle :aplication-server:runAppServer
```

Server will listen on port `10002`

### Run Bus Simulator

```bash
gradle :bus-simulator:runSimulator
```

Will connect to Event Processor and send datagrams from CSV

### Run Visualizer Client

```bash
gradle :visualizer-client:runVisualizer
```

Will connect to Aplication Server and display GUI

## ICE Interface Definitions (.ice files)

### Common Interfaces (`event-processor/src/main/slice/Common.ice`)
- Datagram structure
- EventCriticality enum
- Location, SpeedStatistics structures
- Common exceptions

### Event Processor Interface (`event-processor/src/main/slice/EventProcessor.ice`)
- `DatagramReceiver`: Receives and processes datagrams
- `MonitoringSubscriber`: Callback for real-time updates

### Data Center Interface (`data-center/src/main/slice/DataCenter.ice`)
- `ArchiveService`: Stores datagrams
- `ReportProvider`: Historical analysis queries
- `StorageManager`: Database management

### Aplication Server Interface (`aplication-server/src/main/slice/AplicationServer.ice`)
- `VisualizationService`: Real-time location updates
- `UserService`: User management and zone assignment
- `AnalyticsService`: Analytics and reporting

## ICE Service Ports

| Service | Port | Protocol |
|---------|------|----------|
| Data Center | 10001 | TCP/UDP |
| Event Processor | 10000 | TCP/UDP |
| Aplication Server | 10002 | TCP/UDP |

## Package Conventions

All Java packages follow the structure: `com.sitm.mio.<module_name>`

Example:
```
com.sitm.mio.bus_simulator.*
com.sitm.mio.event_processor.*
com.sitm.mio.data_center.*
com.sitm.mio.aplication_server.*
com.sitm.mio.visualizer_client.*
```

## Sample Data

Bus simulator reads CSV with columns:
- `bus_id`: Unique bus identifier
- `timestamp`: Unix timestamp in milliseconds
- `latitude`: GPS latitude
- `longitude`: GPS longitude
- `speed_kmh`: Current speed in km/h
- `route`: Route number
- `odometer`: Odometer reading

See `bus-simulator/src/main/resources/bus_data.csv` for sample data.

## Configuration

### Logging

All modules use Logback configured in `src/main/resources/logback.xml`

Log levels:
- `com.sitm.mio.*`: DEBUG
- `com.zeroc.Ice`: INFO

Logs are written to:
- Console (STDOUT)
- File: `logs/{module_name}.log`

## Development Notes

### Generated Code

ICE Slice files are automatically compiled to Java:
- Source: `src/main/slice/*.ice`
- Generated: `src/generated/java/`

Run `gradle build` to generate classes from .ice files.

### Adding New Services

1. Define interface in `.ice` file under `src/main/slice/`
2. Implement interface class extending generated `_ServiceImpl`
3. Register in application's ObjectAdapter
4. Update client proxies as needed

### Common Issues

**Cannot find Ice classes:**
- Run `gradle clean build` to regenerate from .ice files

**Port already in use:**
- Change port in service startup (default ports: 10000, 10001, 10002)

**Connection refused:**
- Ensure server is running before starting clients
- Check firewall settings

## Future Enhancements

- [ ] Database persistence for Data Center
- [ ] REST API layer for web clients
- [ ] Kubernetes deployment configuration
- [ ] Integration tests
- [ ] Performance monitoring and metrics
- [ ] Message queue integration (RabbitMQ, Kafka)
- [ ] Advanced map visualization with real-time tracking
- [ ] ML-based route optimization

## License

Copyright © 2026 SITM-MIO Project

## Contact

For questions or issues, contact the development team.
