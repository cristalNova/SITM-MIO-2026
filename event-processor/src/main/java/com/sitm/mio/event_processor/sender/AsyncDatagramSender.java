package com.sitm.mio.event_processor.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AsyncDatagramSender — subcomponente `datagram-sender`.
 *
 * Implementa el patrón Producer-Consumer + Asynchronous Queuing:
 *  - El Event Processor (productor) deposita datagramas en una LinkedBlockingQueue
 *    sin bloquearse en ningún momento.
 *  - Un hilo background (consumidor) drena la cola en lotes y los envía al
 *    Data Center mediante AMI (storeDatagramBatchAsync), sin esperar la respuesta.
 *
 * Capacidad de la cola: 10 000 entradas. Si se llena, el datagrama se descarta
 * con una advertencia (el protocolo GPRS puede perder paquetes por diseño).
 */
public class AsyncDatagramSender {

    private static final Logger logger = LoggerFactory.getLogger(AsyncDatagramSender.class);

    private static final int  QUEUE_CAPACITY    = 10_000;
    private static final int  MAX_BATCH_SIZE    = 100;
    private static final long POLL_TIMEOUT_MS   = 500;
    // Reliable Message: reintentos con backoff exponencial
    private static final int  MAX_RETRIES       = 3;
    private static final long RETRY_BASE_MS     = 1_000;

    private final sitm.mio.datacenter.ArchiveServicePrx proxy;
    private final LinkedBlockingQueue<sitm.mio.common.Datagram> queue;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private Thread senderThread;

    public AsyncDatagramSender(sitm.mio.datacenter.ArchiveServicePrx proxy) {
        this.proxy = proxy;
        this.queue = new LinkedBlockingQueue<>(QUEUE_CAPACITY);
    }

    /**
     * Enqueues a datagram for async forwarding to the Data Center.
     * Never blocks: if the queue is full the datagram is silently dropped.
     */
    public void enqueue(sitm.mio.common.Datagram datagram) {
        if (!queue.offer(datagram)) {
            logger.warn("DataCenter send queue full — dropping datagram for bus {}", datagram.busId);
        }
    }

    /** Starts the background sender thread. */
    public void start() {
        if (running.compareAndSet(false, true)) {
            senderThread = new Thread(this::senderLoop, "datagram-sender");
            senderThread.setDaemon(true);
            senderThread.start();
            logger.info("AsyncDatagramSender started");
        }
    }

    /** Signals the sender thread to stop and waits for it to drain the queue. */
    public void stop() {
        running.set(false);
        if (senderThread != null) {
            senderThread.interrupt();
            try {
                senderThread.join(5_000);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
        }
        logger.info("AsyncDatagramSender stopped. Remaining in queue: {}", queue.size());
    }

    // ---- Background sender loop ----

    private void senderLoop() {
        List<sitm.mio.common.Datagram> batch = new ArrayList<>(MAX_BATCH_SIZE);
        while (running.get() || !queue.isEmpty()) {
            try {
                // Block up to POLL_TIMEOUT_MS waiting for the first item
                sitm.mio.common.Datagram head = queue.poll(POLL_TIMEOUT_MS, TimeUnit.MILLISECONDS);
                if (head == null) continue; // timeout, no items yet

                batch.add(head);
                // Drain up to MAX_BATCH_SIZE additional items without blocking
                queue.drainTo(batch, MAX_BATCH_SIZE - 1);

                sendBatch(batch);
                batch.clear();

            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                // Drain remaining items before exit
                queue.drainTo(batch);
                if (!batch.isEmpty()) sendBatch(batch);
                break;
            }
        }
    }

    /**
     * Envía el batch al Data Center con reintentos (Reliable Message pattern).
     * Usa backoff exponencial: 1s → 2s → 4s entre intentos.
     * Si todos los reintentos fallan, el batch se descarta con log de error.
     */
    private void sendBatch(List<sitm.mio.common.Datagram> batch) {
        sitm.mio.common.Datagram[] arr = batch.toArray(new sitm.mio.common.Datagram[0]);
        int attempt = 0;
        while (attempt <= MAX_RETRIES) {
            try {
                // Llamada síncrona bloqueante aquí — el senderThread ya es background,
                // por lo que bloquear está permitido y garantiza la entrega ordenada.
                proxy.storeDatagramBatch(arr);
                logger.debug("DataCenter aceptó batch de {} datagramas (intento {})",
                    arr.length, attempt + 1);
                return; // éxito
            } catch (com.zeroc.Ice.LocalException ex) {
                // Fallo de transporte (Data Center no disponible, red caída, etc.)
                attempt++;
                if (attempt > MAX_RETRIES) {
                    logger.error("DataCenter no disponible tras {} intentos [{}] — descartando batch de {} datagramas",
                        MAX_RETRIES, ex.getClass().getSimpleName(), arr.length);
                    return;
                }
                long waitMs = RETRY_BASE_MS * (1L << (attempt - 1)); // 1s, 2s, 4s
                logger.warn("DataCenter no disponible [{}], reintento {}/{} en {} ms",
                    ex.getClass().getSimpleName(), attempt, MAX_RETRIES, waitMs);
                try { Thread.sleep(waitMs); } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
            } catch (sitm.mio.common.StorageException ex) {
                // El Data Center rechazó los datos (validación, DB llena, etc.) — no reintentar
                logger.error("Data Center rechazó batch de {} datagramas (StorageException: {})",
                    arr.length, ex.message);
                return;
            }
        }
    }
}
