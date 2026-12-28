# TN Police Canteen Online Ordering — Stage 1

This stage sets up the project structure, MySQL 8.0 schema via Flyway, session-cookie + CSRF authentication, approved-list first-time registration (simulated OTP), role-based access (`USER` vs `STAFF`), and a bilingual (English/Tamil) React frontend.

## 1. Required Downloads (Official Links)
- **JDK 21 (Eclipse Temurin):** https://adoptium.net/temurin/releases/?version=21
- **Node.js 22 LTS (includes npm):** https://nodejs.org/
- **MySQL 8.0 Server & Workbench:** https://dev.mysql.com/downloads/installer/
- **IntelliJ IDEA Community:** https://www.jetbrains.com/idea/download/

## 2. Selecting JDK 21 (since your terminal shows Java 25)
**In IntelliJ IDEA:**
1. Open the `canteen/backend` folder as a Maven project.
2. Go to **File → Project Structure → Project → SDK** and select **21** (if not listed, choose *Add SDK → Download JDK... → Version 21 → Eclipse Temurin*).
3. Go to **Settings → Build, Execution, Deployment → Build Tools → Maven → Runner → JRE** and select **JDK 21**.

**In Windows Terminal / Command Prompt (`JAVA_HOME`):**
1. Find your JDK 21 path (usually `C:\Program Files\Eclipse Adoptium\jdk-21.x.x-hotspot`).
2. Press Win key, search **Edit the system environment variables**, click **Environment Variables...**.
3. Under User variables, set `JAVA_HOME` to your JDK 21 path.
4. Edit `Path` and move `%JAVA_HOME%\bin` **above** any Java 25 entry.
5. Close and reopen the terminal, then run `java -version` to confirm it prints `21`.

## 3. Create the MySQL Database (1 SQL command)
Open **MySQL Workbench** (connect to your local `MySQL80` server) and run:
```sql
CREATE DATABASE tn_police_canteen CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
Flyway automatically creates all tables when Spring Boot starts.

## 4. Configure Local MySQL Credentials
1. Run `setup.bat` (this copies `application-local.yml.example` to `application-local.yml` and runs `npm install`).
2. Open `backend/src/main/resources/application-local.yml`.
3. Replace `YOUR_MYSQL_PASSWORD_HERE` with your local MySQL password.

## 5. Run the App
Double-click **`start.bat`** (or run backend from IntelliJ with Active Profiles: `demo,local` and run `npm run dev` in `frontend/`).
- Backend API: `http://localhost:8080/api/health`
- Frontend UI: `http://localhost:5173`

## 6. Demo Logins (`demo` profile only — invented data)
| Role | Govt ID | Password | Mobile | Notes |
| --- | --- | --- | --- | --- |
| STAFF | `STAFF001` | `Staff@123` | `9000000001` | Staff account |
| USER | `POL1001` | `Demo@1234` | `9000000101` | Constable |
| USER | `POL1002` | `Demo@1234` | `9000000102` | Head Constable |
| USER | `POL1003` | `Demo@1234` | `9000000103` | Inspector |
| USER | `POL1004` | *(unregistered)* | `9000000104` | Use this for first-time registration + simulated OTP |

## 7. Common Errors & Fixes
- **`Unsupported class file major version` or Java 25 error:** Confirm `java -version` shows `21` in the terminal running `start.bat`.
- **`Access denied for user 'root'@'localhost'`:** Check the password in `backend/src/main/resources/application-local.yml`.
- **`Unknown database 'tn_police_canteen'`:** Run the `CREATE DATABASE` SQL command in Step 3.
- **Port 8080 or 5173 already in use:** Close any previous backend/frontend terminal window before running `start.bat`.
- **Frontend shows network error:** Make sure the backend terminal window has finished printing `Started CanteenApplication`.
