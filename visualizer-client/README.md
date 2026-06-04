# Visualizer Client Module

**Role**: Consumer and Presentation
**Responsibility**: GUI showing real-time bus movement on map and historical analytics reports

## Quick Start

```bash
# Run with default server (localhost:10002)
gradle runVisualizer

# Run with custom Aplication Server
gradle runVisualizer --args="192.168.1.100 10002"
```

## Features

### Real-Time Visualization

- **Bus Markers** on interactive map
- **Speed Color Coding**:
  - Green: Normal (< 40 km/h)
  - Yellow: Medium (40-60 km/h)
  - Red: High (> 60 km/h)
- **Auto-Refresh**: Updates every 1 second
- **Zoom & Pan**: Interactive map controls

### Analytics Dashboard

- **Monthly Statistics**: Average speed per line
- **Trip Estimation**: ETA calculator
- **Historical Trends**: Speed trends over months
- **Zone Filtering**: View only your assigned zones

## GUI Layout (JavaFX)

```
┌─────────────────────────────────────────┐
│  SITM-MIO Visualizer Client             │
├─────────────┬─────────────────────────────┤
│ Controls    │                             │
│ ┌─────────┐ │                             │
│ │ Filter  │ │        MAP VIEW             │
│ ├─────────┤ │     (Bus Locations)         │
│ │ Zone    │ │                             │
│ │ Selection│ │   BUS001 🚌                │
│ ├─────────┤ │         BUS002 🚌           │
│ │ Stats   │ │                             │
│ │ Panel   │ │   BUS003 🚌                 │
│ └─────────┘ │                             │
├─────────────┴─────────────────────────────┤
│  Status Bar: 12 buses online              │
└─────────────────────────────────────────────┘
```

## Architecture

```
┌──────────────────────┐
│ Visualizer Client    │ ← You are here
│ - JavaFX GUI         │
│ - Real-time refresh  │
│ - Analytics display  │
└────────┬─────────────┘
         │ ICE RPC
         │ ├─ VisualizationService
         │ ├─ AnalyticsService
         │ └─ UserService
         ▼
┌──────────────────────┐
│ Aplication Server    │
│ - Provides locations │
│ - Provides analytics │
│ - Zone filtering     │
└──────────────────────┘
```

## Implementation Details

### Current Implementation

**Placeholder GUI** - Non-interactive Java class
- Timer-based location refresh (1 second)
- Console logging of updates
- Ready for JavaFX conversion

### JavaFX Implementation (Future)

```java
public class VisualizerGUI extends Application {
    
    @Override
    public void start(Stage primaryStage) {
        // Create map canvas
        Canvas mapCanvas = new Canvas(800, 600);
        
        // Add bus markers
        Circle busMarker = new Circle(5);
        busMarker.setFill(Color.GREEN);
        
        // Add controls and analytics pane
        VBox controls = createControlPanel();
        HBox mainLayout = new HBox(controls, mapCanvas);
        
        Scene scene = new Scene(mainLayout);
        primaryStage.setScene(scene);
        primaryStage.show();
    }
}
```

## Configuration

### Logging

Edit `src/main/resources/logback.xml`:
- DEBUG: Detailed GUI events
- INFO: Service calls
- WARN: Connection issues

### Server Address

Modify in `VisualizerClientApp.main()`:

```java
String appServerHost = args.length > 0 ? args[0] : "localhost";
int appServerPort = args.length > 1 ? Integer.parseInt(args[1]) : 10002;
```

## Testing

```bash
# Run tests
gradle test

# Run visualizer (requires running Aplication Server)
gradle :aplication-server:runAppServer  # Terminal 1
gradle runVisualizer                     # Terminal 2

# Test full system
gradle :data-center:runDataCenter        # Terminal 1
gradle :event-processor:runProcessor     # Terminal 2
gradle :aplication-server:runAppServer   # Terminal 3
gradle :bus-simulator:runSimulator       # Terminal 4
gradle runVisualizer                     # Terminal 5
```

## User Interaction

### View Bus Locations

1. Application connects to Aplication Server
2. Displays all buses in user's zones
3. Updates every 1 second

### Filter by Zone

1. Select zone from dropdown
2. Display only buses in that zone
3. Disable buses outside zone

### View Analytics

1. Select line from dropdown
2. Choose month/period
3. Display speed statistics
4. Show trend chart

### Calculate ETA

1. Enter route distance
2. System calculates average speed
3. Display estimated trip time

## Sample User Interaction

```
User: Login as "user_001"
  ↓
Application: Fetch assigned zones ["norte", "centro"]
  ↓
Application: Display buses in those zones
  ↓
Map: Shows BUS001, BUS002, BUS003 (only)
  ↓
User: Select "Get statistics for line L101"
  ↓
Application: Query getLineAverageSpeed("L101", 6)
  ↓
Dashboard: Display "June 2024: 42.5 km/h average"
  ↓
User: Calculate "ETA for 15 km route"
  ↓
Application: estimateTripDuration("L101", 15.0)
  ↓
Result: "Estimated: 22 minutes"
```

## Converting to JavaFX

To complete the JavaFX implementation:

1. **Extend Application**:
```java
public class VisualizerGUI extends Application {
    @Override
    public void start(Stage stage) { }
}
```

2. **Add Map Panel**:
```java
Canvas mapCanvas = new Canvas(800, 600);
GraphicsContext gc = mapCanvas.getGraphicsContext2D();
```

3. **Draw Bus Markers**:
```java
gc.setFill(busSpeedColor(speed));
gc.fillOval(screenX - 5, screenY - 5, 10, 10);
gc.strokeText(busId, screenX + 10, screenY);
```

4. **Add Controls**:
```java
VBox controls = new VBox();
ComboBox<String> zoneSelector = new ComboBox<>();
zoneSelector.setItems(FXCollections.observableArrayList(zones));
```

5. **Add Analytics Tab**:
```java
TabPane tabPane = new TabPane();
Tab mapTab = new Tab("Map", mapCanvas);
Tab analyticsTab = new Tab("Analytics", analyticsPanel);
```

## Performance Optimization

1. **Batch Updates**: Collect multiple location updates before UI refresh
2. **Spatial Indexing**: Only draw visible buses (within map bounds)
3. **Caching**: Cache zone assignments and statistics
4. **Threading**: Use FXThread for UI updates

## Troubleshooting

**Connection refused**:
- Ensure Aplication Server is running on port 10002
- Check network connectivity

**No buses displayed**:
- Verify user has zones assigned
- Check buses are mapped to those zones
- Run Bus Simulator to generate data

**Slow updates**:
- Increase refresh interval in timer
- Reduce number of buses displayed
- Optimize database queries

## Files

- `src/main/java/sitm/visualizer_client/VisualizerClientApp.java` - Entry point
- `src/main/java/sitm/visualizer_client/VisualizerGUI.java` - GUI placeholder
- `src/main/slice/Common.ice` - Shared data types
- `src/main/resources/logback.xml` - Logging configuration
- `build.gradle` - Gradle configuration with JavaFX

## Future Enhancements

- [ ] Full JavaFX GUI implementation
- [ ] Interactive map (zoom, pan, layers)
- [ ] Custom route drawing
- [ ] Speed heatmap overlay
- [ ] Real-time notifications
- [ ] Incident reporting
- [ ] Multi-user collaboration
- [ ] Mobile client (Flutter, React Native)

## Dependencies

- JavaFX 21.0.1 (GUI framework)
- ControlsFX 11.2.1 (Enhanced controls)
- Apache HttpClient 5.3 (HTTP requests)
- ZeroC ICE 3.7.10 (RPC)
