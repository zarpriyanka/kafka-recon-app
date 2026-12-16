# Real-Time Trade Reconciliation App

An event-driven system that reconciles trades against settlements as they arrive, instead of waiting for an end-of-day batch.

**Stack:** Java 17, Spring Boot, Apache Kafka, Spring Security, Docker, Kubernetes (k3s), AWS EC2

This is a personal project that runs on simulated data.

## How it works

```mermaid
flowchart LR
    P[trade-producer] --> T([trades topic])
    P --> S([settlements topic])
    T --> R[recon-service]
    S --> R
    R --> B([recon-breaks topic])
    R --> A[REST API]
```

1. `trade-producer` creates a trade every 2 seconds and usually sends a matching settlement. About 10% of settlements are left out and about 10% have the wrong quantity, so there is something to find.
2. `recon-service` pairs trades and settlements by trade ID, in whichever order they arrive.
3. Anything that doesn't match becomes a **break**, which is published to its own Kafka topic and shown in the REST API.

| Break type | Meaning |
|---|---|
| `MISSING_SETTLEMENT` | No settlement arrived within the 30-second timeout |
| `ORPHAN_SETTLEMENT` | A settlement arrived but its trade never did |
| `QUANTITY_MISMATCH` | Settled quantity differs from traded quantity |
| `AMOUNT_MISMATCH` | Settled amount differs from quantity x price |

## Screenshots

![Reconciliation stats](docs/images/stats.png)

![Open breaks](docs/images/breaks1.png)

![More open breaks](docs/images/breaks2.png)

![Pods running on EC2](docs/images/pods.png)

## API and roles

| Endpoint | No login | analyst | admin |
|---|---|---|---|
| `GET /actuator/health` | yes | yes | yes |
| `GET /stats`, `GET /breaks` | 401 | yes | yes |
| `POST /breaks/{breakId}/resolve` | 401 | 403 | yes |

Any endpoint not listed is blocked by default. More detail is in [docs/security.md](docs/security.md).

## Run it with Docker Compose

You need Docker Desktop.

```bash
cp .env.example .env        # then set your own passwords in .env
docker compose up -d --build
docker compose logs -f recon-service
```

Open http://localhost:8081/stats and log in as `analyst`. Stop everything with `docker compose down`.

## Run it on Kubernetes

With a local cluster such as Docker Desktop, after building the images:

```bash
docker compose build
kubectl apply -f k8s/00-namespace.yaml
kubectl create secret generic recon-secrets --from-env-file=.env -n recon
kubectl apply -f k8s/
kubectl get pods -n recon -w
kubectl port-forward -n recon svc/recon-service 8081:8081
```

## Run it on AWS EC2

I deployed it to one Ubuntu 24.04 server (`m7i-flex.large`) running k3s. The security group allows SSH from a single IP address only, and the API is reached through an SSH tunnel, so it is never exposed to the internet.

```bash
# On the server: install k3s
curl -sfL https://get.k3s.io | sh -s - --disable traefik

# On your computer: copy the images and files across
docker save trade-producer:local recon-service:local | gzip | \
  ssh -i <key.pem> ubuntu@<server-ip> 'gunzip | sudo k3s ctr images import -'
scp -i <key.pem> -r k8s .env ubuntu@<server-ip>:~/

# On the server: start the app
sudo kubectl apply -f k8s/00-namespace.yaml
sudo kubectl create secret generic recon-secrets --from-env-file=.env -n recon
rm .env
sudo kubectl apply -f k8s/

# On your computer: open the tunnel, then go to http://localhost:8081/stats
ssh -t -i <key.pem> -L 8081:localhost:8081 ubuntu@<server-ip> \
  'sudo kubectl port-forward -n recon svc/recon-service 8081:8081'
```

## Tests

```bash
cd recon-service && mvn test
```

These check the login and role rules. They don't need Kafka.

## Design decisions

- **Either side can arrive first.** The first one waits in memory until the other arrives or the timeout passes.
- **Thread safety.** Two Kafka listeners and the timeout check share the same state, so the engine's methods are synchronized.
- **No passwords in code.** They come from environment variables locally and a Kubernetes Secret in the cluster. The service won't start without them.
- **Health probes.** Kubernetes restarts the service if it hangs and sends it traffic only when it's ready.
- **Containers run as a non-root user** with all Linux capabilities dropped.

## Known limits and next steps

- Waiting trades, stats and open breaks live in memory, so a restart loses them. Moving them to PostgreSQL fixes this and is the next step.
- `recon-service` runs as a single copy for the same reason.
- Kafka is a single broker with no persistent volume.
- Login uses HTTP Basic, so public access would need HTTPS and, ideally, JWTs from an identity provider.
