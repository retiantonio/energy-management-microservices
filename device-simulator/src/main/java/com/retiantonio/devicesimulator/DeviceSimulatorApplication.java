package com.retiantonio.devicesimulator;

import com.rabbitmq.client.ShutdownSignalException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class DeviceSimulatorApplication {
    private static final int DEFAULT_INTERVAL_SECONDS = 600;
    private static final int READINGS_PER_HOUR = 6;
    private final boolean demoMode = Boolean.getBoolean("simulator.demo");

    private final JFrame frame = new JFrame("Smart Meter Simulator");
    private final JTextField deviceId = new JTextField(System.getenv().getOrDefault("DEVICE_ID", ""), 36);
    private final JTextField interval = new JTextField(Integer.toString(DEFAULT_INTERVAL_SECONDS));
    private final JTextField host = new JTextField(System.getenv().getOrDefault("RABBITMQ_HOST", "localhost"));
    private final JTextField port = new JTextField(System.getenv().getOrDefault("RABBITMQ_PORT", "5672"));
    private final JTextField username = new JTextField(System.getenv().getOrDefault("RABBITMQ_USER", "energy"));
    private final JPasswordField password = new JPasswordField(System.getenv().getOrDefault("RABBITMQ_PASSWORD", "energy_dev"));
    private final JButton start = new JButton("Start");
    private final JButton stop = new JButton("Stop");
    private final JLabel status = new JLabel("Ready");
    private final JTextArea log = new JTextArea(8, 44);
    private Simulation simulation;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new DeviceSimulatorApplication().show());
    }

    private void show() {
        JPanel settings = new JPanel(new GridLayout(0, 2, 8, 6));
        addField(settings, "Device UUID", deviceId);
        addField(settings, "Interval (seconds)", interval);
        addField(settings, "RabbitMQ host", host);
        addField(settings, "RabbitMQ port", port);
        addField(settings, "RabbitMQ username", username);
        addField(settings, "RabbitMQ password", password);

        start.addActionListener(event -> startSimulation());
        stop.addActionListener(event -> stopSimulation());
        setRunning(false);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        buttons.add(start);
        buttons.add(stop);
        JPanel controls = new JPanel(new BorderLayout(12, 0));
        controls.add(buttons, BorderLayout.LINE_START);
        controls.add(status, BorderLayout.CENTER);

        log.setEditable(false);
        log.setLineWrap(true);
        log.setWrapStyleWord(true);
        log.getAccessibleContext().setAccessibleName("Simulation log");
        status.getAccessibleContext().setAccessibleName("Simulation status");

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        content.add(settings, BorderLayout.PAGE_START);
        content.add(new JScrollPane(log), BorderLayout.CENTER);
        content.add(controls, BorderLayout.PAGE_END);

        frame.setContentPane(content);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                stopSimulation();
            }
        });
        frame.getRootPane().setDefaultButton(start);
        frame.pack();
        frame.setLocationByPlatform(true);
        frame.setVisible(true);
    }

    private void addField(JPanel panel, String label, JTextField field) {
        JLabel heading = new JLabel(label);
        heading.setLabelFor(field);
        panel.add(heading);
        panel.add(field);
    }

    private void startSimulation() {
        try {
            UUID id = readDeviceId();
            int intervalSeconds = demoMode ? DEFAULT_INTERVAL_SECONDS
                    : readPositiveInteger(interval, "Interval", Integer.MAX_VALUE);
            int brokerPort = readPositiveInteger(port, "RabbitMQ port", 65_535);
            String brokerHost = host.getText().strip();
            String brokerUser = username.getText().strip();
            if (brokerHost.isEmpty() || brokerUser.isEmpty()) {
                throw new IllegalArgumentException("Enter a RabbitMQ host and username.");
            }

            MeasurementPublisher publisher = new MeasurementPublisher(
                    brokerHost, brokerPort, brokerUser, new String(password.getPassword()));
            simulation = new Simulation(id, intervalSeconds, publisher);
            setRunning(true);
            status.setText("Publishing first reading...");
            simulation.execute();
        } catch (IllegalArgumentException exception) {
            status.setText(exception.getMessage());
        }
    }

    private UUID readDeviceId() {
        String value = deviceId.getText().strip();
        try {
            UUID parsed = UUID.fromString(value);
            if (parsed.toString().equalsIgnoreCase(value)) {
                return parsed;
            }
        } catch (IllegalArgumentException ignored) {
            // Show the same validation message for malformed and non-canonical IDs.
        }
        throw new IllegalArgumentException("Enter the UUID of a registered device.");
    }

    private int readPositiveInteger(JTextField field, String label, int maximum) {
        try {
            int value = Integer.parseInt(field.getText().strip());
            if (value > 0 && value <= maximum) {
                return value;
            }
        } catch (NumberFormatException ignored) {
            // Invalid numbers and values outside the allowed range share a message.
        }
        throw new IllegalArgumentException(label + " must be a whole number between 1 and " + maximum + ".");
    }

    private void stopSimulation() {
        if (simulation != null) {
            Simulation current = simulation;
            simulation = null;
            current.cancel(true);
            setRunning(false);
            status.setText("Stopped");
        }
    }

    private void setRunning(boolean running) {
        for (JTextField field : List.of(deviceId, host, port, username, password)) {
            field.setEnabled(!running);
        }
        interval.setEnabled(!running && !demoMode);
        start.setEnabled(!running);
        stop.setEnabled(running);
    }

    private void appendLog(String entry) {
        log.append(entry + "\n");
        log.setCaretPosition(log.getDocument().getLength());
    }

    private BigDecimal generateReading(Instant timestamp, double baseLoad, ThreadLocalRandom random) {
        int hour = timestamp.atZone(ZoneId.systemDefault()).getHour();
        double usageFactor = switch (hour) {
            case 0, 1, 2, 3, 4, 5 -> 0.55;
            case 6, 7, 8, 9 -> 1.10;
            case 17, 18, 19, 20, 21 -> 1.55;
            default -> 0.85;
        };
        double kilowattHours = baseLoad * usageFactor * random.nextDouble(0.9, 1.1) / READINGS_PER_HOUR;
        return BigDecimal.valueOf(kilowattHours).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros();
    }

    private final class Simulation extends SwingWorker<Void, String> {
        private final UUID id;
        private final int intervalSeconds;
        private final MeasurementPublisher publisher;

        private Simulation(UUID id, int intervalSeconds, MeasurementPublisher publisher) {
            this.id = id;
            this.intervalSeconds = intervalSeconds;
            this.publisher = publisher;
        }

        @Override
        protected Void doInBackground() throws IOException, TimeoutException, InterruptedException {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            double baseLoad = random.nextDouble(0.5, 2.0);
            ZoneId zone = ZoneId.systemDefault();
            LocalDate today = LocalDate.now(zone);
            Instant demoTimestamp = today.minusDays(3).atStartOfDay(zone).toInstant();
            Instant demoEnd = today.atStartOfDay(zone).toInstant();

            try (publisher) {
                while (!isCancelled() && (!demoMode || demoTimestamp.isBefore(demoEnd))) {
                    Instant timestamp = demoMode
                            ? demoTimestamp
                            : Instant.now().truncatedTo(ChronoUnit.MILLIS);
                    BigDecimal reading = generateReading(timestamp, baseLoad, random);
                    try {
                        publisher.publish(timestamp, id, reading);
                        publish(timestamp + " Published " + reading.toPlainString() + " kWh");
                    } catch (IOException | TimeoutException | ShutdownSignalException exception) {
                        if (demoMode) {
                            throw exception;
                        }
                        publisher.close();
                        publish(timestamp + " Publish failed: " + exception);
                    }

                    if (demoMode) {
                        demoTimestamp = demoTimestamp.plus(10, ChronoUnit.MINUTES);
                        TimeUnit.MILLISECONDS.sleep(350);
                    } else {
                        TimeUnit.SECONDS.sleep(intervalSeconds);
                    }
                }
            }
            return null;
        }

        @Override
        protected void process(List<String> entries) {
            if (simulation == this) {
                entries.forEach(DeviceSimulatorApplication.this::appendLog);
                status.setText(demoMode
                        ? "Publishing demo readings…"
                        : "Next reading in " + intervalSeconds + " seconds");
            }
        }

        @Override
        protected void done() {
            if (simulation == this) {
                simulation = null;
                setRunning(false);
                if (state() == State.FAILED) {
                    status.setText("Stopped");
                    appendLog("Simulation stopped: " + exceptionNow());
                } else {
                    status.setText(demoMode ? "Demo complete" : "Stopped");
                }
            }
        }
    }
}
