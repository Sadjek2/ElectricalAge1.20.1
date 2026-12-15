package mods.eln.mqtt;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Minimal, zero-dependency MQTT v3.1.1 wire codec (CONNECT, PUBLISH QoS 0, SUBSCRIBE, PINGREQ, DISCONNECT).
 */
public final class MqttPacketCodec {
    public static final int TYPE_CONNECT = 1;
    public static final int TYPE_CONNACK = 2;
    public static final int TYPE_PUBLISH = 3;
    public static final int TYPE_SUBSCRIBE = 8;
    public static final int TYPE_PINGREQ = 12;
    public static final int TYPE_DISCONNECT = 14;

    private MqttPacketCodec() {
    }

    public static byte[] encodeConnect(String clientId, String username, String password, int keepAliveSeconds) {
        ByteArrayOutputStream payload = new ByteArrayOutputStream();
        writeUtf8(payload, "MQTT");
        payload.write(4); // Protocol Level 4 = MQTT 3.1.1

        int flags = 0x02; // Clean Session
        boolean hasUser = username != null && !username.isEmpty();
        boolean hasPass = password != null && !password.isEmpty();
        if (hasUser) {
            flags |= 0x80;
        }
        if (hasPass) {
            flags |= 0x40;
        }
        payload.write(flags);
        payload.write((keepAliveSeconds >> 8) & 0xFF);
        payload.write(keepAliveSeconds & 0xFF);

        writeUtf8(payload, clientId != null ? clientId : "eln-mc");
        if (hasUser) {
            writeUtf8(payload, username);
        }
        if (hasPass) {
            writeUtf8(payload, password);
        }

        return wrapPacket(TYPE_CONNECT << 4, payload.toByteArray());
    }

    public static byte[] encodePublish(String topic, String message, boolean retain) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeUtf8(body, topic);
        byte[] msgBytes = (message != null ? message : "").getBytes(StandardCharsets.UTF_8);
        body.write(msgBytes, 0, msgBytes.length);
        int header = (TYPE_PUBLISH << 4) | (retain ? 0x01 : 0x00);
        return wrapPacket(header, body.toByteArray());
    }

    public static byte[] encodeSubscribe(int packetId, String topicFilter) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write((packetId >> 8) & 0xFF);
        body.write(packetId & 0xFF);
        writeUtf8(body, topicFilter);
        body.write(0); // QoS 0
        return wrapPacket((TYPE_SUBSCRIBE << 4) | 0x02, body.toByteArray());
    }

    public static byte[] encodePingReq() {
        return new byte[]{(byte) (TYPE_PINGREQ << 4), 0};
    }

    public static byte[] encodeDisconnect() {
        return new byte[]{(byte) (TYPE_DISCONNECT << 4), 0};
    }

    public record InboundPublish(String topic, String payload) {
    }

    public static InboundPublish decodePublish(byte[] remainingBytes) throws IOException {
        if (remainingBytes.length < 2) {
            throw new IOException("Truncated PUBLISH packet");
        }
        int topicLen = ((remainingBytes[0] & 0xFF) << 8) | (remainingBytes[1] & 0xFF);
        if (2 + topicLen > remainingBytes.length) {
            throw new IOException("Invalid PUBLISH topic length: " + topicLen);
        }
        String topic = new String(remainingBytes, 2, topicLen, StandardCharsets.UTF_8);
        int payloadOffset = 2 + topicLen;
        String payload = new String(remainingBytes, payloadOffset, remainingBytes.length - payloadOffset, StandardCharsets.UTF_8);
        return new InboundPublish(topic, payload);
    }

    public static int readRemainingLength(DataInputStream in) throws IOException {
        int multiplier = 1;
        int value = 0;
        int encodedByte;
        int count = 0;
        do {
            encodedByte = in.readUnsignedByte();
            value += (encodedByte & 127) * multiplier;
            multiplier *= 128;
            if (++count > 4) {
                throw new IOException("Malformed Remaining Length");
            }
        } while ((encodedByte & 128) != 0);
        return value;
    }

    private static void writeUtf8(ByteArrayOutputStream out, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        out.write((bytes.length >> 8) & 0xFF);
        out.write(bytes.length & 0xFF);
        out.write(bytes, 0, bytes.length);
    }

    private static byte[] wrapPacket(int firstByte, byte[] body) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(body.length + 5);
        out.write(firstByte);
        int x = body.length;
        do {
            int encoded = x % 128;
            x /= 128;
            if (x > 0) {
                encoded |= 128;
            }
            out.write(encoded);
        } while (x > 0);
        out.write(body, 0, body.length);
        return out.toByteArray();
    }
}
