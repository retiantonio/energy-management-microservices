<h1 align="center">Energy Management Microservices</h1>

<p align="center">
  <strong>Distributed Platform for User, Device & Energy Management</strong><br>
  Built with Spring Boot, Angular, PostgreSQL, RabbitMQ, WebSockets, Docker Swarm, and Traefik
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Backend-Spring%20Boot-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot">
  <img src="https://img.shields.io/badge/Frontend-Angular-DD0031?style=flat-square&logo=angular&logoColor=white" alt="Angular">
  <img src="https://img.shields.io/badge/Database-PostgreSQL-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL">
  <img src="https://img.shields.io/badge/Messaging-RabbitMQ-FF6600?style=flat-square&logo=rabbitmq&logoColor=white" alt="RabbitMQ">
  <img src="https://img.shields.io/badge/Real--time-WebSocket-010101?style=flat-square&logo=socketdotio&logoColor=white" alt="WebSocket">
  <img src="https://img.shields.io/badge/Deployment-Docker%20Swarm-2496ED?style=flat-square&logo=docker&logoColor=white" alt="Docker Swarm">
  <img src="https://img.shields.io/badge/Gateway-Traefik-24A1C1?style=flat-square&logo=traefikproxy&logoColor=white" alt="Traefik">
  <img src="https://img.shields.io/badge/Auth-JWT-000000?style=flat-square&logo=jsonwebtokens&logoColor=white" alt="JWT">
</p>

<hr>

A distributed system for managing **users**, their **devices**, and **hourly energy consumption**. Traefik routes the Angular website and the Spring Boot APIs. A desktop simulator sends smart-meter readings over RabbitMQ, a load balancer spreads them over three monitoring replicas, and clients get **live overconsumption alerts** and a **support chat** over WebSockets.

The project was built in three stages:

| Assignment | What it adds |
|---|---|
| **1. Microservices** | Authentication with JWT, user management, device management, the Traefik gateway, and the Angular website. |
| **2. Asynchronous communication** | RabbitMQ, the device simulator, the monitoring service with hourly consumption charts, and user and device synchronization between services. |
| **3. Real time and load balancing** | WebSocket notifications for overconsumption, a customer support chat with a rule-based assistant, a load balancer for device data with consistent hashing, and a Docker Swarm deployment with 3 monitoring replicas. |

## Contents

- [Screenshots](#screenshots)
- [Deployment diagram](#deployment-diagram)
- [Architecture](#architecture)
- [Real-time features and load balancing](#real-time-features-and-load-balancing)
- [Prerequisites](#prerequisites)
- [User manual](#user-manual)
- [Troubleshooting](#troubleshooting)
- [Project structure](#project-structure)

## Screenshots

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="readme/login.png" alt="Login page" width="420" />
        <br />
        <strong>Login</strong>
      </td>
      <td align="center">
        <img src="readme/dashboard.png" alt="Dashboard" width="420" />
        <br />
        <strong>Dashboard</strong>
      </td>
    </tr>
    <tr>
      <td align="center">
        <img src="readme/users.png" alt="Users management page" width="420" />
        <br />
        <strong>Users</strong>
      </td>
      <td align="center">
        <img src="readme/devices.png" alt="Devices management page" width="420" />
        <br />
        <strong>Devices</strong>
      </td>
    </tr>
  </table>
</div>

## Deployment diagram

<p align="center">
  <a href="readme/deployment-diagram-dark.png">
    <img src="readme/deployment-diagram-dark.png" alt="UML deployment diagram of the Docker Swarm deployment" width="900" />
  </a>
</p>

The diagram shows the Docker Swarm deployment. The editable sources are [`readme/deployment-diagram-dark.drawio`](readme/deployment-diagram-dark.drawio) (dark, shown above) and [`readme/deployment-diagram.drawio`](readme/deployment-diagram.drawio) (light), which you can open in [diagrams.net](https://app.diagrams.net).

## Architecture

| Component | Port (internal) | Responsibility |
|---|---|---|
| **Traefik** (API gateway) | 80 | Serves the website at `/` and strips the `/api` prefix before forwarding API requests. Validates protected requests through JWT ForwardAuth. In Swarm it also spreads HTTP requests over the monitoring replicas. |
| **frontend-service** (Angular) | 80 | Registration, login, user and device management, a client consumption chart, live overconsumption alerts, and the support chat. |
| **auth-service** | 8081 | Register, login, JWT issuing and validation. Stores credentials (`credential-db`). |
| **user-service** | 8082 | User profile CRUD (clients and admins). Stores profiles (`user-db`). |
| **device-service** | 8083 | Device CRUD and device-to-user assignment. Stores devices (`device-db`). |
| **monitoring-service** (3 replicas in Swarm) | 8084 | Logs and processes readings from its own ingest queue, stores hourly totals in `monitoring-db`, sends overconsumption alerts, and serves consumption history. |
| **load-balancer-service** | – | The only consumer of the device data queue. Sends each reading to one monitoring replica's ingest queue (consistent hashing on `device_id`). |
| **customer-support-service** | 8085 | Client-to-admin chat with a rule-based assistant (14 rules). Unanswered questions go to the admins. |
| **websocket-service** | 8086 | Keeps the browsers' WebSocket connections and pushes overconsumption alerts and chat messages to them in real time. |
| **RabbitMQ** | 5672, 15672 | Routes measurements, synchronization events and notifications to durable queues. 15672 is the management UI. |

### How the services talk to each other

- **Browser → Traefik:** the website is served from `http://localhost`, and its API calls go to `http://localhost/api/...` on the same origin.
- **Traefik → service:** for `/api/users`, `/api/devices`, `/api/monitoring` and `/api/support`, Traefik first calls `auth-service` (`GET /auth/validate`) and forwards the user's ID and role as `X-User-Id` / `X-User-Role` headers.
- **Browser ↔ websocket-service:** one WebSocket (`ws://localhost/ws`) per logged-in user. The browser sends its JWT as the first message (`{"type":"auth","token":"…"}`), because browsers cannot add an `Authorization` header to a WebSocket. The service checks the token with the shared `JWT_SECRET`. It closes connections that don't send a valid token within 10 seconds, and connections from another website (`Origin` check).
- **auth-service → user-service:** `POST /users` when someone registers.
- **user-service → auth-service:** `POST / PUT / DELETE /credentials` when a user is created, updated or deleted.
- **device-service → user-service:** `GET /users?id=` checks a potential owner when the local user projection has no record yet.
- **monitoring-service → device-service:** `GET /devices/{id}/owner` checks the current owner before serving history. This check takes effect as soon as a reassignment commits.

Internal REST endpoints use the `X-Internal-Key` header.

### RabbitMQ message flow

| Queue | Producer | Consumer | Message |
|---|---|---|---|
| `monitoring.measurements` | Device simulator | Load balancer service | `timestamp`, `device_id`, `measurement_value` |
| `monitoring.ingest.1` … `monitoring.ingest.N` | Load balancer service | Monitoring replica 1 … N | the same measurement, unchanged |
| `websocket.events` | Monitoring service, customer support service (through the `energy.notifications` exchange) | WebSocket service | `notification.overconsumption` alerts and `chat.message` chat messages |
| `device.user.synchronization` | User service | Device service | `user.created` and `user.deleted` with the user ID |
| `monitoring.device.synchronization` | Device service | Monitoring service | `device.created`, `device.updated`, and `device.deleted` with the device ID and, for create and update, the device attributes |

Synchronization publishers use the `energy.synchronization` topic exchange. It routes `user.*` and `device.*` into the queues their consumers own. The outbox writes each event in the same database transaction as the source change and removes it after RabbitMQ confirms receipt. Both publishers enqueue existing records on startup to fill the projections when upgrading an Assignment 1 database. The device service unassigns a user's devices when it processes `user.deleted`, and publishes the resulting ownership changes.

Monitoring stores each measurement once per device and timestamp and adds its kWh value to the matching UTC hour. The daily API groups values by the requested local clock hour. It returns 24 values, uses zero for hours with no readings, and combines both occurrences of a repeated hour when clocks go back.

## Real-time features and load balancing

### Overconsumption notifications

Each device has a maximum hourly consumption (`maxEnergyConsumption`, in kWh). When a reading takes a device's total for the current UTC hour over that limit, the monitoring replica publishes a `notification.overconsumption` event to the `energy.notifications` exchange. The WebSocket service delivers it to the device owner's open browser tabs, where it appears as an alert in the corner of the page.

- There is **one alert per device and hour**: the alert is sent when the total goes over the limit, not again for later readings in the same hour.
- Only the **device's owner** gets the alert, and only while they have the website open.
- The device must be **assigned to a user**. Unassigned devices are monitored but never alert.

### Customer support chat

Clients open **Support** in the menu and write to the administrators. The customer support service first checks a set of keyword rules (whole words, accents ignored):

| Rule | Example question |
|---|---|
| talk to a person | "Can I talk to a real person?" (answers and forwards to admins) |
| password | "I forgot my password" |
| register | "How do I sign up?" |
| delete account | "Please delete my account" |
| add device | "Can you add a device for me?" |
| devices | "Where are my devices?" |
| consumption | "How can I see my consumption?" |
| overconsumption | "Why did I get an alert?" |
| simulator | "How often are readings sent?" |
| time zone | "Which time zone is used?" |
| price | "How much is my bill?" |
| greeting | "Hello" |
| thanks | "Thank you" |
| bye | "Bye" |

If a rule matches, the assistant answers right away. Otherwise the message is forwarded to the administrators and marked **Needs answer**. Every message (client, assistant, admin) is published as a `chat.message` event, and the WebSocket service pushes it live to the client and to all connected admins. Admins see all conversations on the same Support page and answer there.

Conversations are kept in the customer support service's memory: they survive page reloads but not a restart of the service.

### Load balancing of device data

```
device simulators ──► monitoring.measurements ──► load-balancer-service ──┬─► monitoring.ingest.1 ──► monitoring replica 1
                                                  (consistent hashing)     ├─► monitoring.ingest.2 ──► monitoring replica 2
                                                                           └─► monitoring.ingest.3 ──► monitoring replica 3
```

The device simulators publish to the single `monitoring.measurements` queue, which only the load balancer service reads. It picks the monitoring replica with **consistent hashing**: every replica owns 100 points on a hash ring, and a device belongs to the first replica point after the hash of its `device_id`. As a result:

- all readings of a device always go to the same replica, so one device's hourly total is never updated by two replicas at once;
- devices are spread roughly evenly over the replicas;
- adding a replica only moves the devices that land on the new replica's points.

The message is forwarded unchanged to `monitoring.ingest.<N>`. Each monitoring replica reads only its own queue: in Docker Swarm, replica *N* gets `REPLICA_ID = N` from the task slot (`{{.Task.Slot}}`). If a replica crashes, Swarm restarts it in the same slot, so it continues reading the same queue.

`MONITORING_REPLICAS` of the load balancer **must equal** the number of monitoring replicas: 3 in `docker-stack.yml`, 1 in `docker-compose.yml`. If it is higher, readings for some devices go to ingest queues that nobody reads.

## Prerequisites

- Docker Desktop (or Docker Engine) with Docker Compose. Swarm mode is built in.
- Java 25 and Maven to build and run the desktop simulator.

## User manual

### 1. Clone the repository

```bash
git clone <your-repo-url>
cd <repo-folder>
```

### 2. Create the `.env` file

In the repository root (next to `docker-compose.yml`), create a file named `.env` with the following values:

```env
JWT_SECRET=replace-with-a-long-random-string-at-least-32-characters
INTERNAL_API_KEY=replace-with-another-random-string
RABBITMQ_USER=energy
RABBITMQ_PASSWORD=energy_dev
```

- `JWT_SECRET` signs the JWT tokens (use at least 32 characters).
- `INTERNAL_API_KEY` authenticates service-to-service calls. All services read the same value.
- `RABBITMQ_USER` and `RABBITMQ_PASSWORD` are local broker credentials. The values above are the defaults. Use the same credentials in the simulator.

`.env` is git-ignored, so your secrets are never committed.

### 3. Start the application

There are two ways to run the project. **Docker Swarm** is the full Assignment 3 setup with 3 monitoring replicas. **Docker Compose** is simpler and runs one monitoring instance. Both use the same data volumes, so users, devices and readings are the same in both.

> Never run both at the same time. They use the same ports (80, 8080, 5672, 15672) and the same database volumes. Stop one before starting the other.

#### Option A: Docker Compose (one monitoring instance)

```bash
docker compose up -d --build
docker compose ps
```

This builds the frontend and the Spring Boot services and starts their databases, RabbitMQ, and Traefik. Stop it with `docker compose down` (data is kept).

#### Option B: Docker Swarm (Assignment 3, 3 monitoring replicas)

The stack reuses the Compose data volumes, so they must exist first. On a fresh machine, start and stop Compose once to create them:

```bash
docker compose up -d --build     # first time only: builds the ems/* images and creates the volumes
docker compose down
```

Then deploy the stack:

```bash
docker swarm init                                # once per machine
docker compose build                             # rebuild the ems/* images after code changes
docker stack deploy -c docker-stack.yml ems
docker service ls                                # wait until every service shows n/n replicas
```

`ems_monitoring-service` should show `3/3`. Swarm starts all services at once, so some of them restart a few times until their database and RabbitMQ are ready. This takes about a minute. Stop the stack with `docker stack rm ems` (data is kept).

To check that every ingest queue has its own monitoring replica, open **Queues** in the RabbitMQ UI (http://localhost:15672). `monitoring.ingest.1`, `.2` and `.3` should each have 1 consumer.

### 4. Use the application

Open **http://localhost** in your browser. Register a client account or log in. Admins manage users and devices. Clients see their own profile, devices, consumption history and support chat.

The first admin account is created by the database seed script. Log in with that admin's username and password to create other users and devices.

The API behind the website is available at **http://localhost/api**, for example:

- `POST http://localhost/api/auth/register`: create a client account
- `POST http://localhost/api/auth/login`: get a JWT
- `GET http://localhost/api/users` and `GET http://localhost/api/devices`: send `Authorization: Bearer <token>`
- `GET http://localhost/api/monitoring/devices/{deviceId}/consumption?date=2026-11-23&zone=Europe%2FBucharest`: use the assigned client's token to get hourly kWh for a day. The time zone defaults to UTC when omitted.
- `POST http://localhost/api/support/messages`: send a support message as a client

The Traefik dashboard (development only) is at http://localhost:8080.

### 5. Simulate a device and view its energy history

1. As an admin, create a device and assign it to a client. Copy the device UUID from the device list or the `GET /api/devices` response. Use the **device's** UUID, not its owner's user ID.
2. Build and open the simulator from the repository root:

   ```bash
   cd device-simulator
   mvn clean package
   java -jar target/device-simulator-0.0.1-SNAPSHOT.jar
   ```

3. Enter the device UUID and broker connection details (`localhost:5672` with the credentials from `.env`), then select **Start**. The app sends one reading immediately and then one every 600 seconds by default. Shorten the interval to see several messages during a demo. Each value is the energy used over a ten-minute interval.
4. Watch the readings being routed and processed:

   ```bash
   # Swarm
   docker service logs -f ems_load-balancer-service    # "Routed measurement deviceId=… -> monitoring.ingest.N"
   docker service logs -f ems_monitoring-service       # "Received from monitoring.ingest.N …", with the replica name
   # Compose
   docker compose logs -f load-balancer-service monitoring-service
   ```

   Start simulators for several devices to see them spread over `ingest.1`, `.2` and `.3`. A device always goes to the same queue.
5. Log in as the assigned client and open **Consumption**. Select the device and date. The chart shows energy in kWh per hour in the browser's local time zone.

### 6. Try the support chat

1. Log in as a client and open **Support**. The **Live** label shows that the WebSocket is connected. Ask "How can I see my consumption?" for a rule answer, or any other question to forward it to an administrator.
2. In another browser (or a private window), log in as an admin and open **Support**. The conversation appears with **Needs answer**. Select it and reply. The client sees the reply instantly.

### 7. Trigger an overconsumption alert

The simulator sends at most a few kWh per hour, so with realistic limits an alert never fires on its own. First, log in as the **owner** of the device you will use and keep the page open. Then use one of these methods:

**With the simulator (best for a demo).** As an admin, set the device's **Max energy consumption** to a small value such as `0.5`. Run the simulator for that device with an interval of `10` seconds. The alert appears after a few readings.

**With one manual reading.** Publish a reading larger than the device's limit to `monitoring.measurements`. It goes through the load balancer like a real reading. In the RabbitMQ UI (http://localhost:15672):

1. Open **Queues and Streams → `monitoring.measurements` → Publish message**.
2. Add the property `content_type` = `application/json`.
3. Paste a payload with the device's UUID, a value above its limit, and the **current time in UTC**:

   ```json
   {"timestamp":"2026-12-16T21:10:00Z","device_id":"<device-uuid>","measurement_value":2500}
   ```

4. Click **Publish message**.

Or do the same from a terminal (Git Bash), which fills in the current UTC time:

```bash
curl -u energy:energy_dev -H "content-type: application/json" -X POST "http://localhost:15672/api/exchanges/%2F/amq.default/publish" -d "{\"properties\":{\"content_type\":\"application/json\"},\"routing_key\":\"monitoring.measurements\",\"payload\":\"{\\\"timestamp\\\":\\\"$(date -u +%Y-%m-%dT%H:%M:%SZ)\\\",\\\"device_id\\\":\\\"<device-uuid>\\\",\\\"measurement_value\\\":2500}\",\"payload_encoding\":\"string\"}"
```

To confirm the alert was sent:

```bash
docker service logs --since 5m ems_monitoring-service 2>&1 | grep "Sent overconsumption alert"
```

A manual reading is stored like any other, so it shows as a spike in the device's consumption chart.

### 8. Explore the endpoints with Swagger (Compose only)

With Docker Compose, the original three services expose Swagger UI on their loopback ports for local testing:

| Service | Swagger UI |
|---|---|
| auth-service | http://localhost:8081/swagger-ui/index.html |
| user-service | http://localhost:8082/swagger-ui/index.html |
| device-service | http://localhost:8083/swagger-ui/index.html |

Calls from Swagger bypass Traefik, so a JWT is not used there. Click **Authorize** and fill in `X-User-Id` and `X-User-Role` (for example `ADMIN`) to simulate what the gateway normally injects.

> For a real deployment, remove the `ports:` entries of the services and databases in `docker-compose.yml`. Anyone who could reach those ports could skip the gateway's JWT check. The Swarm stack only publishes Traefik and RabbitMQ.

### 9. Stop the application

```bash
docker stack rm ems           # Swarm: stop the stack, keep the data
docker compose down           # Compose: stop the containers, keep the data
docker compose down -v        # Compose: stop the containers and delete all data volumes
```

### Database SQL

Fresh databases are initialized from the SQL files in [`db/`](db/). These scripts provide the schemas and the original seed data. The [monitoring schema dump](db/monitoring-db/init.sql) starts with empty readings and hourly totals. On an existing Assignment 1 database, the user and device services create their outbox and projection tables automatically when they start.

## Troubleshooting

| Problem | Cause and fix |
|---|---|
| "This site can't be reached" at `localhost` | Use `http://localhost/`, not `https://` (nothing listens on port 443). Right after a Swarm deploy, wait about a minute for Traefik and the services to start. Make sure Compose and Swarm are not both running. |
| Databases or RabbitMQ stay at `0/1` in Swarm, and `docker service ps --no-trunc ems_device-db` shows a volume or mount error | The Compose volumes don't exist yet. Run `docker compose up -d` once, then `docker compose down`, then deploy again. |
| Readings for some devices never appear in the chart | An ingest queue has no consumer. Check the RabbitMQ **Queues** page: every `monitoring.ingest.N` must have 1 consumer. Make `MONITORING_REPLICAS` equal to the number of monitoring replicas. |
| No overconsumption alert | Check that the payload uses the **device** UUID, the timestamp is new and in UTC, the device has an owner, you are logged in as that owner, and the device hasn't already alerted in the same hour. |
| Old devices are missing in Swarm | The stack must use the Compose volumes (see the `volumes:` section of `docker-stack.yml`). |

## Project structure

```
.
├── authentication-service/   # auth-service (Spring Boot)
├── user-service/             # user-service (Spring Boot)
├── device-service/           # device-service (Spring Boot)
├── monitoring-service/       # monitoring-service (Spring Boot)
├── load-balancer-service/    # load-balancer-service (Spring Boot, consistent hashing)
├── customer-support-service/ # customer-support-service (Spring Boot, chat rules)
├── websocket-service/        # websocket-service (Spring Boot, WebSocket)
├── device-simulator/         # standalone Swing desktop app
├── frontend-service/         # Angular website
├── db/                       # database images and seed scripts
├── readme/                   # screenshots and deployment diagrams
├── docker-compose.yml        # Docker Compose deployment (1 monitoring instance)
├── docker-stack.yml          # Docker Swarm deployment (3 monitoring replicas)
├── .env                      # not committed
└── README.md
```