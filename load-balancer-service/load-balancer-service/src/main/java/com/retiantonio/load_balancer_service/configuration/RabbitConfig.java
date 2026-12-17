package com.retiantonio.load_balancer_service.configuration;

import com.retiantonio.load_balancer_service.component.ConsistentHashRing;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class RabbitConfig {

    public static final String MEASUREMENTS_QUEUE = "monitoring.measurements";
    public static final String INGEST_QUEUE_PREFIX = "monitoring.ingest.";

    @Bean
    public Declarables loadBalancerTopology(@Value("${load-balancer.replicas}") int replicas) {
        List<Declarable> queues = new ArrayList<>();
        queues.add(new Queue(MEASUREMENTS_QUEUE, true));
        for (int replica = 1; replica <= replicas; replica++) {
            queues.add(new Queue(INGEST_QUEUE_PREFIX + replica, true));
        }
        return new Declarables(queues);
    }

    @Bean
    public ConsistentHashRing hashRing(@Value("${load-balancer.replicas}") int replicas,
                                       @Value("${load-balancer.virtual-nodes}") int virtualNodes) {
        return new ConsistentHashRing(replicas, virtualNodes);
    }
}
