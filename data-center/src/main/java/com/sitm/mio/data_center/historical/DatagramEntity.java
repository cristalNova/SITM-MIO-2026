package com.sitm.mio.data_center.historical;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Entidad JPA que mapea el datagrama MIO completo a la tabla PostgreSQL `datagram`.
 * Todos los campos originales del sensor embebido se persisten sin pérdida.
 */
@Entity
@Table(name = "datagram")
public class DatagramEntity {

    private static final DateTimeFormatter DATE_FMT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ── Campos originales del sensor ──────────────────────────────
    @Column(name = "event_type", nullable = false)
    private int eventType;

    @Column(name = "register_date", length = 20)
    private String registerDate;

    @Column(name = "stop_id", nullable = false)
    private int stopId;

    @Column(name = "odometer", nullable = false)
    private int odometer;

    @Column(name = "latitude_raw", nullable = false)
    private int latitudeRaw;

    @Column(name = "longitude_raw", nullable = false)
    private int longitudeRaw;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Column(name = "task_id", nullable = false)
    private int taskId;

    @Column(name = "line_id", nullable = false)
    private int lineId;

    @Column(name = "trip_id", nullable = false)
    private int tripId;

    @Column(nullable = false)
    private long unknown1;

    @Column(name = "datagram_date", nullable = false)
    private LocalDateTime datagramDate;

    @Column(name = "bus_id", nullable = false)
    private int busId;

    // ── Metadato de recepción ─────────────────────────────────────
    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    protected DatagramEntity() {}

    /** Convierte el struct ICE a entidad persistible. */
    public static DatagramEntity fromSlice(sitm.mio.common.Datagram d) {
        DatagramEntity e = new DatagramEntity();
        e.eventType    = d.eventType;
        e.registerDate = d.registerDate;
        e.stopId       = d.stopId;
        e.odometer     = d.odometer;
        e.latitudeRaw  = d.latitudeRaw;
        e.longitudeRaw = d.longitudeRaw;
        e.latitude     = d.latitude;
        e.longitude    = d.longitude;
        e.taskId       = d.taskId;
        e.lineId       = d.lineId;
        e.tripId       = d.tripId;
        e.unknown1     = d.unknown1;
        e.datagramDate = parseDate(d.datagramDate);
        e.busId        = d.busId;
        e.receivedAt   = Instant.now();
        return e;
    }

    private static LocalDateTime parseDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return LocalDateTime.now();
        try {
            return LocalDateTime.parse(dateStr.trim(), DATE_FMT);
        } catch (java.lang.Exception ex) {
            return LocalDateTime.now();
        }
    }

    // ── Getters ───────────────────────────────────────────────────
    public Long          getId()           { return id; }
    public int           getEventType()    { return eventType; }
    public String        getRegisterDate() { return registerDate; }
    public int           getStopId()       { return stopId; }
    public int           getOdometer()     { return odometer; }
    public int           getLatitudeRaw()  { return latitudeRaw; }
    public int           getLongitudeRaw() { return longitudeRaw; }
    public double        getLatitude()     { return latitude; }
    public double        getLongitude()    { return longitude; }
    public int           getTaskId()       { return taskId; }
    public int           getLineId()       { return lineId; }
    public int           getTripId()       { return tripId; }
    public long          getUnknown1()     { return unknown1; }
    public LocalDateTime getDatagramDate() { return datagramDate; }
    public int           getBusId()        { return busId; }
    public Instant       getReceivedAt()   { return receivedAt; }
}
