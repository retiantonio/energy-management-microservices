package com.retiantonio.devicesimulator;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.ShutdownSignalException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

final class MeasurementPublisher implements AutoCloseable {
    private static final String QUEUE = "monitoring.measurements";
    private static final AMQP.BasicProperties JSON_MESSAGE = new AMQP.BasicProperties.Builder()
            .contentType("application/json")
            .contentEncoding("UTF-8")
            .deliveryMode(2)
            .build();

    private final ConnectionFactory factory = new ConnectionFactory();
    private Connection connection;
    private Channel channel;

    MeasurementPublisher(String host, int port, String username, String password) {
        factory.setHost(host);
        factory.setPort(port);
        factory.setUsername(username);
        factory.setPassword(password);
        factory.setConnectionTimeout(5_000);
        factory.setHandshakeTimeout(5_000);
        factory.setAutomaticRecoveryEnabled(false);
    }

    void publish(Instant timestamp, UUID deviceId, BigDecimal measurement)
            throws IOException, TimeoutException, InterruptedException {
        String json = """
                {"timestamp":"%s","device_id":"%s","measurement_value":%s}
                """.formatted(timestamp, deviceId, measurement.toPlainString());
        byte[] payload = json.getBytes(StandardCharsets.UTF_8);
        try {
            send(deviceId, payload);
        } catch (IOException | TimeoutException | ShutdownSignalException exception) {
            close();
            // Reuse the timestamp so monitoring can deduplicate a reading whose confirm was lost.
            send(deviceId, payload);
        }
    }

    private void send(UUID deviceId, byte[] payload) throws IOException, TimeoutException, InterruptedException {
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException();
        }
        if (channel == null || !channel.isOpen()) {
            close();
            connection = factory.newConnection("device-simulator-" + deviceId);
            channel = connection.createChannel();
            channel.queueDeclare(QUEUE, true, false, false, null);
            channel.confirmSelect();
        }

                channel.basicPublish("", QUEUE, JSON_MESSAGE, payload);
        channel.waitForConfirmsOrDie(5_000);
    }

    @Override
    public void close() {
        if (connection != null) {
            connection.abort(1_000);
            connection = null;
            channel = null;
        }
    }
}
