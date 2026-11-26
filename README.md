<h1 align="center">Energy Management Microservices</h1>

<p align="center">
  <strong>Distributed Platform for User, Device & Energy Management</strong><br>
  Built with Spring Boot, Angular, PostgreSQL, RabbitMQ, Docker, and Traefik
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Backend-Spring%20Boot-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot">
  <img src="https://img.shields.io/badge/Frontend-Angular-DD0031?style=flat-square&logo=angular&logoColor=white" alt="Angular">
  <img src="https://img.shields.io/badge/Database-PostgreSQL-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL">
  <img src="https://img.shields.io/badge/Deployment-Docker%20Compose-2496ED?style=flat-square&logo=docker&logoColor=white" alt="Docker Compose">
  <img src="https://img.shields.io/badge/Gateway-Traefik-24A1C1?style=flat-square&logo=traefikproxy&logoColor=white" alt="Traefik">
  <img src="https://img.shields.io/badge/Auth-JWT-000000?style=flat-square&logo=jsonwebtokens&logoColor=white" alt="JWT">
</p>

<hr>

A distributed system for managing **users**, their **devices**, and **hourly energy consumption**. Traefik routes the Angular website and Spring Boot APIs. RabbitMQ carries smart-meter readings from a desktop simulator and synchronizes user and device records across services.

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

## Deployment Diagram

<p align="center">
  <img src="readme/deployment-diagram2.drawio.png" alt="System deployment diagram" width="900" />
</p>

## Architecture

| Component | Port (internal) | Responsibility |
|---|---|---|
| **Traefik** (API gateway) | 80 | Serves the website at `/` and strips the `/api` prefix before forwarding API requests. Validates protected requests through JWT ForwardAuth. |
| **frontend-service** (Angular) | 80 | Registration, login, user and device management, and a client consumption chart. |
| **auth-service** | 8081 | Register, login, JWT issuing and validation. Stores credentials (`credential-db`). |
| **user-service** | 8082 | User profile CRUD (clients and admins). Stores profiles (`user-db`). |
| **device-service** | 8083 | Device CRUD and device-to-user assignment. Stores devices (`device-db`). |
| **monitoring-service** | 8084 | Logs and processes readings, stores hourly totals in `monitoring-db`, and serves consumption history. |
| **RabbitMQ** | 5672 | Routes measurements and synchronization events to durable queues. |

How the services talk to each other:

- **Browser → Traefik:** the website is served from `http://localhost`, and its API calls go to `http://localhost/api/...` on the same origin.
- **Traefik → service:** for `/api/users`, `/api/devices`, and `/api/monitoring`, Traefik first calls `auth-service` (`GET /auth/validate`) and forwards the user's ID and role as `X-User-Id` / `X-User-Role` headers.
- **auth-service → user-service:** `POST /users` when someone registers.
- **user-service → auth-service:** `POST / PUT / DELETE /credentials` when a user is created, updated or deleted.
- **device-service → user-service:** `GET /users?id=` checks a potential owner when the local user projection has no record yet.
- **monitoring-service → device-service:** `GET /devices/{id}/owner` checks the current owner before serving history. This check takes effect as soon as reassignment commits.

Internal REST endpoints use the `X-Internal-Key` header. The monitoring service is reachable from the host through Traefik.

### RabbitMQ message flow

| Queue | Producer | Consumer | Message |
|---|---|---|---|
| `monitoring.measurements` | Device simulator | Monitoring service | `timestamp`, `device_id`, `measurement_value` |
| `device.user.synchronization` | User service | Device service | `user.created` and `user.deleted` with the user ID |
| `monitoring.device.synchronization` | Device service | Monitoring service | `device.created`, `device.updated`, and `device.deleted` with the device ID and, for create and update, the device attributes |

Synchronization publishers use the dedicated `energy.synchronization` topic exchange. It routes `user.*` and `device.*` into the queues their consumers own. The outbox writes each event in the same database transaction as the source change and removes it after RabbitMQ confirms receipt. Both publishers enqueue existing records on startup to populate the projections when upgrading an Assignment 1 database. The Device service unassigns a user's devices when it processes `user.deleted` and publishes the resulting ownership changes.

Monitoring stores each interval measurement once per device and timestamp and adds its kWh value to the corresponding UTC hour. The daily API groups values by the requested local clock hour. It provides 24 values, uses zero for hours with no readings, and combines both occurrences of a repeated hour when clocks go back.

## Prerequisites

- Docker and Docker Compose
- Java 25 and Maven to build and run the desktop simulator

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

### 3. Build and start everything

```bash
docker compose up -d --build
```

This builds the frontend and four Spring Boot services and starts their databases, RabbitMQ, and Traefik. Wait until the containers are up:

```bash
docker compose ps
```

### 4. Use the application

Open **http://localhost** in your browser. Register a client account or log in. Admins manage users and devices. Clients see their own profile, devices, and consumption history.

The first admin account is created by the database seed script. Log in with that admin's username and password to create other users and devices.

The API behind the website is available at **http://localhost/api**, for example:

- `POST http://localhost/api/auth/register`: create a client account
- `POST http://localhost/api/auth/login`: get a JWT
- `GET http://localhost/api/users` and `GET http://localhost/api/devices`: send `Authorization: Bearer <token>`
- `GET http://localhost/api/monitoring/devices/{deviceId}/consumption?date=2026-11-23&zone=Europe%2FBucharest`: use the assigned client's token to get hourly kWh for a day. The time zone defaults to UTC when omitted.

The Traefik dashboard (development only) is at http://localhost:8080.

### 5. Simulate a device and view its energy history

1. As an admin, create a device and assign it to a client. Copy the device UUID from the device list or the `GET /api/devices` response.
2. Build and open the simulator from the repository root.

   ```bash
   cd device-simulator
   mvn clean package
   java -jar target/device-simulator-0.0.1-SNAPSHOT.jar
   ```

3. Enter the device UUID and broker connection details (`localhost:5672` with the credentials from `.env`), then select **Start**. The desktop app sends one reading immediately and then sends a reading every 600 seconds by default. Shorten the interval to see several messages during a demo. Each value represents the energy used over a ten-minute interval.
4. From the repository root, run `docker compose logs -f monitoring-service` to see received measurements. The RabbitMQ management interface is available at **http://localhost:15672** with the same broker credentials.
5. Log in as the assigned client and open **Consumption**. Select the device and date. The chart shows energy in kWh per hour in the browser's local time zone.

### 6. Explore the endpoints with Swagger (local only)

The original three services expose Swagger UI on their loopback ports for local testing:

| Service | Swagger UI |
|---|---|
| auth-service | http://localhost:8081/swagger-ui/index.html |
| user-service | http://localhost:8082/swagger-ui/index.html |
| device-service | http://localhost:8083/swagger-ui/index.html |

Calls from Swagger bypass Traefik, so a JWT is not used there. Click **Authorize** and fill in `X-User-Id` and `X-User-Role` (for example `ADMIN`) to simulate what the gateway normally injects.

> For a real deployment, remove the `ports:` entries of the services and databases in `docker-compose.yml`. Anyone who could reach those ports could skip the gateway's JWT check.

### 7. Stop the application

```bash
docker compose down        # stop containers, keep database and broker data
docker compose down -v     # stop containers and delete their volumes
```

### Database SQL

Compose initializes fresh databases from the SQL files in [`db/`](db/). These scripts provide the schemas and the original seed data. The [Monitoring schema dump](db/monitoring-db/init.sql) starts with empty readings and hourly totals. On an existing Assignment 1 database, the User and Device services initialize their outbox and projection tables automatically when they start.

## Project structure

```
.
├── authentication-service/   # auth-service (Spring Boot)
├── user-service/             # user-service (Spring Boot)
├── device-service/           # device-service (Spring Boot)
├── monitoring-service/       # monitoring-service (Spring Boot)
├── device-simulator/         # standalone Swing desktop app
├── frontend-service/         # Angular website
├── db/                       # database images and seed scripts
├── docker-compose.yml
├── .env                      # not committed
└── README.md
```
