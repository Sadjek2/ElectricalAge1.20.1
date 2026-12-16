package mods.eln.mqtt;

import org.jetbrains.annotations.Nullable;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BiConsumer;

/**
 * Lightweight asynchronous MQTT v3.1.1 client service.
 * Never blocks the Minecraft server tick thread; queues outbound publishes and dispatches
 * inbound messages to registered topic listeners.
 */
public final class MqttClientService {
    private static final int MAX_QUEUE_SIZE = 512;

    private record OutboundMessage(String topic, String payload, boolean retain) {
    }

    private static volatile boolean enabled = false;
    private static volatile String host = "127.0.0.1";
    private static volatile int port = 1883;
    private static volatile String topicPrefix = "eln";
    private static volatile String username = "";
    private static volatile String password = "";

    private static final ConcurrentLinkedQueue<OutboundMessage> OUTBOUND = new ConcurrentLinkedQueue<>();
    private static final Map<String, BiConsumer<String, String>> LISTENERS = new ConcurrentHashMap<>();

    private static volatile boolean running = false;
    private static volatile boolean connected = false;
    private static @Nullable Thread workerThread;

    private MqttClientService() {
    }

    public static synchronized void configure(boolean isEnabled, String brokerHost, int brokerPort,
                                              String prefix, String user, String pass) {
        enabled = isEnabled;
        host = (brokerHost == null || brokerHost.isBlank()) ? "127.0.0.1" : brokerHost.trim();
        port = Math.max(1, Math.min(65535, brokerPort));
        topicPrefix = (prefix == null || prefix.isBlank()) ? "eln" : prefix.trim();
        username = user != null ? user : "";
        password = pass != null ? pass : "";

        if (enabled && !running) {
            startWorker();
        } else if (!enabled && running) {
            stopWorker();
        }
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static boolean isConnected() {
        return connected;
    }

    public static String getTopicPrefix() {
        return topicPrefix;
    }

    public static void publish(String subTopic, String payload, boolean retain) {
        if (!enabled) {
            return;
        }
        String fullTopic = topicPrefix + "/" + subTopic;
        if (OUTBOUND.size() >= MAX_QUEUE_SIZE) {
            OUTBOUND.poll();
        }
        OUTBOUND.offer(new OutboundMessage(fullTopic, payload, retain));
    }

    public static void registerListener(String id, BiConsumer<String, String> listener) {
        LISTENERS.put(id, listener);
    }

    public static void unregisterListener(String id) {
        LISTENERS.remove(id);
    }

    private static synchronized void startWorker() {
        if (running) {
            return;
        }
        running = true;
        workerThread = new Thread(MqttClientService::runLoop, "ELN-MQTT-Worker");
        workerThread.setDaemon(true);
        workerThread.start();
    }

    public static synchronized void stopWorker() {
        running = false;
        connected = false;
        OUTBOUND.clear();
        if (workerThread != null) {
            workerThread.interrupt();
            workerThread = null;
        }
    }

    private static void runLoop() {
        while (running && enabled) {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, port), 3000);
                socket.setSoTimeout(500);
                OutputStream out = socket.getOutputStream();
                DataInputStream in = new DataInputStream(socket.getInputStream());

                out.write(MqttPacketCodec.encodeConnect("eln-1.20.1", username, password, 30));
                out.write(MqttPacketCodec.encodeSubscribe(1, topicPrefix + "/#"));
                out.flush();
                connected = true;

                long lastPing = System.currentTimeMillis();
                while (running && enabled && !socket.isClosed()) {
                    OutboundMessage msg;
                    while ((msg = OUTBOUND.poll()) != null) {
                        out.write(MqttPacketCodec.encodePublish(msg.topic(), msg.payload(), msg.retain()));
                    }
                    long now = System.currentTimeMillis();
                    if (now - lastPing > 15_000) {
                        out.write(MqttPacketCodec.encodePingReq());
                        lastPing = now;
                    }
                    out.flush();

                    try {
                        int header = in.readUnsignedByte();
                        int remLen = MqttPacketCodec.readRemainingLength(in);
                        byte[] body = in.readNBytes(remLen);
                        if (((header >> 4) & 0x0F) == MqttPacketCodec.TYPE_PUBLISH) {
                            MqttPacketCodec.InboundPublish pub = MqttPacketCodec.decodePublish(body);
                            LISTENERS.values().forEach(l -> l.accept(pub.topic(), pub.payload()));
                        }
                    } catch (java.net.SocketTimeoutException ignored) {
                        // Expected poll timeout
                    }
                }
                if (socket.isConnected()) {
                    out.write(MqttPacketCodec.encodeDisconnect());
                    out.flush();
                }
            } catch (IOException | RuntimeException ignored) {
                connected = false;
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            connected = false;
        }
    }
}
