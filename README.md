# Real-Time Trade Reconciliation App

An event-driven system that reconciles trades against settlements in real time, instead of waiting for an end-of-day batch.

A producer simulates trades and settlements and publishes them to Kafka. The recon service matches them by trade ID in whichever order they arrive, and raises a break when the quantity or amount differs, or when one side doesn't arrive within 30 seconds. Breaks are published to their own Kafka topic and served through a REST API, where analysts can view them and only admins can resolve them.

Stack: Java 17, Spring Boot, Apache Kafka, Spring Security, Docker, Kubernetes
## Architecture (target)

```
trade-producer ──► [trades topic]      ──┐
                                         ├──► recon-service ──► [recon-breaks topic] ──► /breaks API
trade-producer ──► [settlements topic] ──┘
```

| Module | Status | What it does |
|---|---|---|
| `trade-producer` | Step 1 (done) | Publishes simulated trades and settlements, including deliberate breaks |
| `recon-service` | Step 2 | Consumes both topics, matches them, publishes breaks |
| Security, Docker, Kubernetes on EC2 | Steps 3–5 | Deployment and hardening |

## Step 1: run Kafka and the producer locally

Prerequisites: Java 25+, Maven, Docker Desktop.

```bash
# 1. Start Kafka (single node, KRaft mode)
docker compose up -d

# 2. Run the producer
cd trade-producer
mvn spring-boot:run
```

You should see logs like:

```
Sent trade T-3f9a1c2b 420 ORCL @ 187.35
Simulating MISSING settlement for T-77c0e1aa
Simulating QUANTITY MISMATCH for T-1b2d9e44: 310 vs 304
```

### Watch the messages in Kafka

In another terminal:

```bash
docker exec -it kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 --topic trades --from-beginning

docker exec -it kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 --topic settlements --from-beginning
```

### Stop everything

```bash
docker compose down
```

## Design notes

- **Messages are keyed by `tradeId`.** Kafka sends every message with the same key to the same
  partition, so a trade and its settlement stay in order and can be matched by the same consumer.
- **Idempotent producer with `acks=all`.** Prevents duplicate messages if the producer retries.
- **Deliberate breaks.** About 10% of trades get no settlement and about 10% get a wrong quantity
  (configurable in `application.yml`), so the recon service has something to find.
