# SITM-MIO Development Guide

## Getting Started

### Prerequisites

- Java 21 JDK
- Gradle 8.x (included via wrapper: `gradle/wrapper/gradle-wrapper.jar`)
- Text editor or IDE (IntelliJ IDEA, Eclipse, VS Code)

### Initial Setup

```bash
# Clone repository
git clone https://github.com/your-org/sitm-mio-2026.git
cd sitm-mio-2026

# Initialize Gradle wrapper (if not present)
gradle wrapper --gradle-version 8.5

# Verify setup
gradle projectInfo
```

## IDE Configuration

### IntelliJ IDEA

```bash
# Generate IDE configuration
gradle idea

# Open project
open sitm-mio-2026.ipr
```

### Eclipse

```bash
# Generate IDE configuration
gradle eclipse

# Import project in Eclipse
```

### VS Code

```bash
# Install Java Extension Pack
# Install Gradle for Java

# Open folder
code .
```

## Building Modules

### Build All Modules

```bash
# Clean and build
gradle clean build

# Build with tests
gradle build --tests='*'

# Parallel build (faster)
gradle build --parallel
```

### Build Specific Module

```bash
# Build single module
gradle :bus-simulator:build

# Build with specific profile
gradle :event-processor:build -P profile=development
```

### Watch Mode (Continuous Build)

```bash
# Watch for changes and rebuild
gradle :event-processor:build --continuous
```

## Running Services

### Quick Start (All Services)

```bash
# Terminal 1: Start Data Center
gradle :data-center:runDataCenter

# Terminal 2: Start Event Processor  
gradle :event-processor:runProcessor

# Terminal 3: Start Aplication Server
gradle :aplication-server:runAppServer

# Terminal 4: Run Bus Simulator (sends data)
gradle :bus-simulator:runSimulator

# Terminal 5: Start Visualizer
gradle :visualizer-client:runVisualizer
```

### Manual Running with Custom Ports

```bash
# Event Processor on port 11000
java -cp event-processor/build/libs/* \
  com.sitm.mio.event_processor.EventProcessorApp 11000

# Data Center on port 11001
java -cp data-center/build/libs/* \
  com.sitm.mio.data_center.DataCenterApp 11001
```

### Running Tests

```bash
# Run all tests
gradle test

# Run specific module tests
gradle :bus-simulator:test

# Run specific test class
gradle :event-processor:test --tests='*DatagramReceiverImplTest'

# Run with coverage
gradle test jacocoTestReport
```

## Developing New Services

### Step 1: Define ICE Interface

Create `.ice` file in `src/main/slice/`:

```slice
// MyModule/src/main/slice/MyService.ice
module sitm {
    module mio {
        module my_module {
            
            struct MyData {
                string id;
                int value;
            };
            
            interface MyService {
                void processData(MyData data);
                string getStatus();
            };
        };
    };
};
```

### Step 2: Implement Service

Create Java implementation in `src/main/java/sitm/my_module/`:

```java
package com.sitm.mio.my_module;

public class MyServiceImpl extends sitm.mio.my_module.MyService {
    
    @Override
    public void processData(sitm.mio.my_module.MyData data, com.zeroc.Ice.Current current) {
        // Implementation
    }
    
    @Override
    public String getStatus(com.zeroc.Ice.Current current) {
        return "OK";
    }
}
```

### Step 3: Register in Application

```java
ObjectAdapter adapter = communicator.createObjectAdapterWithEndpoints(
    "MyModuleAdapter", "default -p 10003"
);

MyServiceImpl service = new MyServiceImpl();
adapter.add(service, new Identity("MyService", "MyModule"));

adapter.activate();
```

### Step 4: Build and Test

```bash
gradle :my-module:build
gradle :my-module:test
gradle :my-module:runService
```

## Modifying Data Models

### Adding Fields to Datagram

1. Edit `event-processor/src/main/slice/Common.ice`:

```slice
struct Datagram {
    string busId;
    // ... existing fields ...
    string driver_id;  // NEW FIELD
};
```

2. Rebuild:

```bash
gradle clean :event-processor:build
```

3. Update all code using Datagram to handle new field

### Creating New Struct

```slice
struct BusMetrics {
    string busId;
    float fuelLevel;
    float temperature;
    long maintenanceHours;
};
```

## Connecting Modules (Client-Server)

### Scenario: Event Processor → Data Center

1. **Event Processor** (Client) needs to call Data Center (Server):

```java
// In EventProcessorImpl
String dataStoreProxy = "ArchiveService:tcp -h localhost -p 10001";
ObjectPrx obj = communicator.stringToProxy(dataStoreProxy);
sitm.mio.data_center.ArchiveServicePrx archiveService = 
    sitm.mio.data_center.ArchiveServicePrx.checkedCast(obj);

// Use proxy to call remote service
archiveService.storeDatagram(datagram);
```

2. **Configuration** in `gradle.properties`:

```properties
ice.server.data_center=localhost
ice.port.data_center=10001
```

3. **Load from properties**:

```java
String host = System.getProperty("ice.server.data_center", "localhost");
int port = Integer.parseInt(System.getProperty("ice.port.data_center", "10001"));
```

## Logging

### Configure Logging Level

Edit `src/main/resources/logback.xml`:

```xml
<!-- Set DEBUG for specific package -->
<logger name="com.sitm.mio.event_processor" level="DEBUG"/>

<!-- Set different level for different modules -->
<logger name="com.zeroc.Ice" level="WARN"/>
```

### Programmatic Logging

```java
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MyClass {
    private static final Logger logger = LoggerFactory.getLogger(MyClass.class);
    
    public void myMethod() {
        logger.debug("Debug message: {}", variable);
        logger.info("Info message");
        logger.warn("Warning message");
        logger.error("Error message", exception);
    }
}
```

### View Logs

```bash
# Tail Data Center logs
tail -f data-center/logs/data-center.log

# Search for errors
grep ERROR */logs/*.log

# Follow all logs
tail -f */logs/*.log
```

## Debugging

### Debug Mode

```bash
# Run with debug port 5005
gradle :event-processor:runProcessor --debug-jvm
```

### IDE Debugging

**IntelliJ IDEA**:
1. Set breakpoint in code
2. Run → Debug (Shift+F9)
3. Step through code (F10)

**VS Code**:
1. Install Java Debug extension
2. Create `.vscode/launch.json`:

```json
{
    "version": "0.2.0",
    "configurations": [
        {
            "type": "java",
            "name": "Event Processor",
            "request": "launch",
            "mainClass": "com.sitm.mio.event_processor.EventProcessorApp",
            "args": ["10000"],
            "projectName": "event-processor"
        }
    ]
}
```

### Troubleshooting

**Issue**: `No main manifest attribute in jar`
```bash
# Solution: Use gradle run instead
gradle :module:run
```

**Issue**: `Port already in use`
```bash
# Kill process on port
lsof -ti:10000 | xargs kill -9

# Or use different port
gradle :event-processor:runProcessor --args="11000"
```

**Issue**: `Cannot find symbol: class DatagramReceiver`
```bash
# Solution: Rebuild Slice files
gradle clean build
```

## Version Control

### Branch Strategy

```
main (production)
  ├── dev (development)
  │   ├── feature/ice-ssl
  │   ├── feature/db-persistence
  │   └── bugfix/port-conflict
  └── release/1.0.0
```

### Commit Messages

Follow conventional commits:
```
feat(event-processor): add datagram validation
fix(data-center): handle null timestamps
docs(README): update installation steps
```

### Creating Pull Requests

```bash
# Create feature branch
git checkout -b feature/my-feature

# Make changes and commit
git add .
git commit -m "feat: describe your change"

# Push and create PR
git push origin feature/my-feature
```

## Performance Optimization

### Measure Performance

```bash
# Add timing annotations
@Timed("datagram.processing")
public void processDatagram(Datagram dg) {
    // Implementation
}

# View metrics
gradle :event-processor:metrics
```

### Profile Application

```bash
# Run with profiler
gradle :data-center:runDataCenter --profiler=async
```

### Optimize Batch Size

In `BusSimulatorEngine.java`:
```java
int batchSize = 100;  // Tune this value
// Larger = fewer network round-trips
// Smaller = lower memory usage
```

## Documentation

### Add Javadoc Comments

```java
/**
 * Processes incoming datagram and validates data integrity.
 * 
 * @param datagram the datagram to process
 * @param current ICE current context
 * @throws DataProcessingException if validation fails
 * @see Datagram
 */
public void receiveDatagram(Datagram datagram, Current current) 
        throws DataProcessingException {
    // Implementation
}
```

### Generate Javadoc

```bash
gradle javadoc
open build/docs/javadoc/index.html
```

## Deployment

### Create Distribution

```bash
# Create JAR for each module
gradle :event-processor:jar

# Create with dependencies
gradle :event-processor:shadowJar

# Create zip distribution
gradle :event-processor:distZip
```

### Docker Deployment (Future)

```dockerfile
FROM openjdk:21-jdk-slim
COPY event-processor/build/libs/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
```

## Common Tasks

### Refresh Dependencies

```bash
gradle build --refresh-dependencies
```

### Update Gradle

```bash
gradle wrapper --gradle-version 8.6
```

### Clean Cache

```bash
gradle cleanBuildCache
rm -rf ~/.gradle/caches
```

### Format Code

```bash
gradle spotlessApply
```

## Useful Gradle Commands

```bash
# List all tasks
gradle tasks

# List project dependencies
gradle :event-processor:dependencies

# Check for outdated dependencies
gradle dependencyUpdates

# Analyze build performance
gradle build --profile

# Configure IDE
gradle :event-processor:idea

# Run custom task
gradle myCustomTask
```

## Contributing

1. Fork repository
2. Create feature branch (`git checkout -b feature/X`)
3. Make changes following code style
4. Add tests
5. Commit with meaningful message
6. Push branch and create PR

## FAQ

**Q: How do I add a new module?**
A: 
1. Create directory
2. Add to `settings.gradle`
3. Create `build.gradle`
4. Follow existing module structure

**Q: Can I use Kotlin DSL instead of Groovy?**
A: Yes, rename `build.gradle` to `build.gradle.kts` and convert syntax

**Q: How to connect from remote machine?**
A: Change proxy from `localhost` to actual server IP address

**Q: What's the maximum datagram size?**
A: Default is ~1MB, configurable in ICE properties

## Resources

- [ZeroC ICE Tutorial](https://doc.zeroc.com/ice/latest/tutorials)
- [Gradle Documentation](https://docs.gradle.org)
- [Java 21 Features](https://docs.oracle.com/en/java/javase/21/lang-features.html)
- [Architecture Documentation](./ARCHITECTURE.md)
