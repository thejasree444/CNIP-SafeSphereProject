# SafeSphere – Disaster Management Communication System

**Tagline:** Connecting People. Coordinating Response. Saving Lives.

SafeSphere is a disaster-management communication system for coordinated operations workflows. Incidents, emergency facilities, traffic, and network measurements are simulated; it does not connect to real emergency services.

## Requirements

- Windows 11
- Java 17 (check with `java -version`)
- Apache Maven 3.8 or newer (check with `mvn -version`)
- Internet access the first time Maven downloads project dependencies

## Run in VS Code

1. Open the `cnipnew` folder in VS Code.
2. Open **Terminal → New Terminal**.
3. Run these commands from the project root:

   ```powershell
   cd backend
   mvn spring-boot:run
   ```

4. Wait until Spring Boot reports that it has started, then visit [http://localhost:8080](http://localhost:8080).
5. Leave the terminal running while using the application. Press **Ctrl+C** in that terminal to stop it.

The backend serves the separate `frontend` folder and the Java APIs from the same local address. The H2 database is stored under `backend/data/` and keeps users, incidents, network changes, and simulation history between restarts.

## Demo Administrator

- Email: `admin@safesphere.local`
- Password: `Admin@123`

The application creates this account at startup if it does not already exist. Passwords are stored using BCrypt. This shared demo credential is for local evaluation only; do not reuse it for other accounts or services. Registration offers Administrator, Operator, and User roles. Administrators can manage accounts from the Main Dashboard.

## Roles

- **User:** submit incident reports and track only reports they submitted. They can view dashboard results but cannot run routing or network simulations.
- **Operator:** review all submitted incidents, inspect routes with Dijkstra, simulate network conditions, and resolve an incident only after the backend verifies an active route to its location.
- **Administrator:** manage accounts, review every incident and recent activity, run all operational simulations, and send pending-incident notices to active Operators.

## Project folders

- `frontend/` — seven HTML pages, shared CSS, and browser JavaScript.
- `backend/` — Java 17 Spring Boot application, REST APIs, Spring Security, and H2 configuration.

## Features

- Session-based login and logout, BCrypt password hashing, and role checks in the Java backend.
- Simulated incidents and emergency network nodes/links.
- Dijkstra and Distance Vector routing, link failure/restoration, and traffic-level simulations.
- CRC error detection, Go-Back-N ARQ, and Leaky Bucket algorithms.
- Performance metrics and Chart.js comparisons based on saved simulation results.
- Saved user profiles, per-user light/dark mode preference, and a support question form reviewed through Administrator activity.
- Role-specific dashboard greetings, a persistent Operator inbox, and H2-backed notices sent by Administrators.

## Verify the backend build

From the project root:

```powershell
mvn -f backend\pom.xml test
```

This compiles the backend and runs three unit tests covering CRC calculation/corruption detection, Go-Back-N retransmission behavior, and Leaky Bucket packet accounting. Login, role access, and dashboard loading were checked manually against the local app.
