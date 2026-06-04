# Data Center Module

**Role**: Persistent Store
**Responsibility**: Stores datagrams for historical analysis and provides reporting services

## Quick Start

```bash
# Run on default port 10001
gradle runDataCenter

# Run on custom port
gradle runDataCenter --args="11001"
```

## Services

### 1. ArchiveService

**Stores datagrams**
- `storeDatagram(Datagram)` - Single record
- `storeDatagramBatch(Datagram[])` - Batch insert
- `getRecentData(busId, limit)` - Query recent records

### 2. ReportProvider

**Historical analytics**
- `getAverageSpeed(lineId, year, month)` - Monthly average
- `getMonthlyStatistics(lineId, year, month)` - Detailed statistics
- `getYearlyStatistics(lineId, year)` - All 12 months

### 3. StorageManager

**Database maintenance**
- `getDatabaseSize()` - Storage usage
- `getRecordCount()` - Total records
- `cleanupOldRecords(beforeTimestamp)` - Delete old data

## Current Implementation

**In-Memory Storage** (Development):
- HashMap-based datagram storage
- Sample statistics cache (pre-populated)
- No persistence between restarts

## Production Implementation

For production, implement database layer:

```java
// Use PostgreSQL via Hibernate
@Entity
@Table(name = "datagrams")
public class DatagramEntity {
    @Id
    private Long id;
    private String busId;
    private Long timestamp;
    private Double latitude;
    private Double longitude;
    private Float speedKmh;
    // ...
}
```

Key indexes:
- `(bus_id, timestamp)` - Fast queries by bus
- `(timestamp)` - Time-range queries
- Partition by date for large datasets

## Architecture

```
Event Processor
    │ RPC
    ▼
┌─────────────────────┐
│ Data Center         │ ← You are here
│ - ArchiveService    │
│ - ReportProvider    │
│ - StorageManager    │
└──────┬──────────────┘
       │
       ▼
┌──────────────────┐
│ Database         │
│ (In-memory now)  │
│ (PostgreSQL prod)│
└──────────────────┘
```

## Configuration

### Logging

Edit `src/main/resources/logback.xml`:
- DEBUG: Detailed storage operations
- INFO: Service lifecycle
- WARN: Performance warnings

### Database (Production)

Create `src/main/resources/hibernate.properties`:

```properties
hibernate.dialect=org.hibernate.dialect.PostgreSQL10Dialect
hibernate.connection.driver_class=org.postgresql.Driver
hibernate.connection.url=jdbc:postgresql://localhost:5432/sitm_mio
hibernate.connection.username=sitm_user
hibernate.connection.password=secure_password
hibernate.hbm2ddl.auto=validate
hibernate.generate_statistics=true
```

## Testing

```bash
# Run tests
gradle test

# Test storage operations
gradle test --tests='*ArchiveServiceImplTest'

# Run with debug
gradle runDataCenter --debug

# Connect Event Processor to verify flow
gradle :event-processor:runProcessor  # Terminal 2
gradle runDataCenter                   # Terminal 1
gradle :bus-simulator:runSimulator    # Terminal 3
```

## Sample Data

Pre-populated sample statistics for:
- Lines: L101, L102, L103
- Year: 2024
- Months: 1-12

Query example:
```java
float avgSpeed = reportProvider.getAverageSpeed("L101", 2024, 6);
// Returns: 42.5 km/h (June average for line L101)
```

## Performance Tuning

### For Large Datasets

1. **Pagination** in queries:
```java
List<Datagram> recentData = archiveService.getRecentData("BUS001", 1000);
```

2. **Batch inserts**:
```java
archiveService.storeDatagramBatch(datagrams);  // Faster than individual inserts
```

3. **Database indexes**:
```sql
CREATE INDEX idx_bus_timestamp ON datagrams(bus_id, timestamp);
CREATE INDEX idx_timestamp ON datagrams(timestamp);
```

## Extending the Service

### Add New Query Type

1. Add method to `ReportProvider.ice`:

```slice
interface ReportProvider {
    // New method
    SpeedStatistics[] getQuarterlyStatistics(string lineId, int year, int quarter);
};
```

2. Implement in Java:

```java
@Override
public sitm.mio.common.SpeedStatistics[] getQuarterlyStatistics(...) {
    // Implementation
}
```

3. Rebuild:
```bash
gradle clean build
```

## Monitoring

```bash
# View logs
tail -f data-center/logs/data-center.log

# Monitor storage usage
# Periodically call getDatabaseSize()

# View records stored
# Call getRecordCount()
```

## Troubleshooting

**Port already in use**:
```bash
lsof -ti:10001 | xargs kill -9
```

**No data received from Event Processor**:
- Ensure Event Processor is running
- Check network connectivity
- Verify port 10001 is accessible

**Memory usage growing**:
- Implement periodic cleanup: `cleanupOldRecords(beforeTimestamp)`
- Use pagination for large queries

## Files

- `src/main/java/sitm/data_center/DataCenterApp.java` - Entry point
- `src/main/java/sitm/data_center/ArchiveServiceImpl.java` - Storage service
- `src/main/java/sitm/data_center/ReportProviderImpl.java` - Analytics service
- `src/main/java/sitm/data_center/StorageManagerImpl.java` - Maintenance service
- `src/main/slice/DataCenter.ice` - ICE interface definition
- `build.gradle` - Gradle configuration with Hibernate dependency

## Database Schema (Production)

```sql
CREATE TABLE datagrams (
    id BIGSERIAL PRIMARY KEY,
    bus_id VARCHAR(50) NOT NULL,
    timestamp BIGINT NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    speed_kmh REAL,
    route INTEGER,
    odometer REAL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_bus_timestamp ON datagrams(bus_id, timestamp);
CREATE INDEX idx_timestamp ON datagrams(timestamp);
CREATE INDEX idx_route ON datagrams(route);
```
