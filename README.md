# Smart Campus Parking and Vehicle Finder

A Core Java console application (Java 17, Maven, JDBC, MySQL) that manages campus parking: it registers
vehicles, allocates a slot by vehicle type, records entry and exit, calculates the fee, finds any vehicle by
registration number and produces occupancy, revenue and history reports.

> No Spring Boot, Hibernate, JPA or JavaFX is used - only the JDK, JDBC and the MySQL driver.

## Features

| Area | What it does |
|------|--------------|
| Vehicles | Auto-register on first park, search (number / owner / type), update, delete |
| Parking | Entry with **automatic** or **manual** slot assignment, exit with bill, waiting list (queue) when full |
| Reports | Daily, history (5 sort orders), revenue, vehicle-type, occupancy, available slots, occupied slots |
| CSV | Save Data = export history / revenue, Load Data = import vehicles |
| Database | MySQL, transactions with row locks for entry/exit, `PreparedStatement` everywhere |

Fee rule: duration is rounded **up** to full hours (minimum 1 hour); Bike Rs. 10, Car Rs. 20, Bus Rs. 50 per hour.
Slots: 16 (B1-B6 bike, C1-C8 car, U1-U2 bus).

## Technologies

Java 17 | Maven 3.9+ | MySQL 8.x | MySQL Connector/J 8.4 | IntelliJ IDEA

## Folder structure

```
SmartCampusParking/
├── pom.xml
├── README.md
├── .gitignore
├── database.sql                  <- schema + sample data
├── sample_vehicles.csv           <- example file for CSV import
├── exports/                      <- CSV reports are written here
├── docs/DOCUMENTATION.md         <- report: diagrams, algorithms, testing ...
└── src/main/
    ├── java/
    │   ├── config/     DatabaseConnection
    │   ├── model/      Vehicle (abstract), Bike, Car, Bus, VehicleType, Chargeable,
    │   │               ParkingSlot, ParkingRecord
    │   ├── dao/        CrudDAO<T,ID>, VehicleDAO, ParkingSlotDAO, ParkingRecordDAO
    │   ├── service/    ParkingService, ReportService
    │   ├── exception/  ParkingException + 6 custom exceptions
    │   ├── ui/         Main
    │   └── util/       InputValidator, CSVExporter, CSVImporter, RecordComparators
    └── resources/database.properties
```

## Database setup

1. **Install MySQL 8** (https://dev.mysql.com/downloads/mysql/ - or `sudo apt install mysql-server`, `brew install mysql`).
   Remember the `root` password you choose.
2. **Import the script** (creates database `smart_parking`, tables, indexes and sample data):
   ```
   mysql -u root -p < database.sql
   ```
   or open `database.sql` in MySQL Workbench and run it. Re-running it resets the data.
3. **Configure credentials** in `src/main/resources/database.properties`:
   ```
   db.url=jdbc:mysql://localhost:3306/smart_parking?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
   db.user=root
   db.password=YOUR_PASSWORD
   ```

## Run instructions

**IntelliJ IDEA**
1. `File > Open` and choose the `SmartCampusParking` folder (the one containing `pom.xml`).
   Accept "Trust Project"; Maven downloads the dependency automatically (set Project SDK to JDK 17+).
2. Open `src/main/java/ui/Main.java` and click the green **Run** arrow.

**Command line**
```
mvn compile exec:java            # run directly
mvn package                      # builds target/SmartCampusParking-1.0.0-jar-with-dependencies.jar
java -jar target/SmartCampusParking-1.0.0-jar-with-dependencies.jar
```

**Menu:** 1 Park, 2 Exit, 3 Search (then update/delete), 4 Slots, 5 Reports, 6 History, 7 Save Data (CSV export), 8 Load Data (CSV import), 9 Exit. There is no login.

**Try it:** option 3 and press Enter lists all vehicles; `PB65UB1111` is a bus parked right now; option 2 bills it.

## Troubleshooting

| Problem | Fix |
|---------|-----|
| `Cannot connect to MySQL ... Access denied` | Wrong `db.user` / `db.password` in `database.properties` |
| `Communications link failure` | MySQL is not running (start the MySQL service) or the port is not 3306 |
| `Unknown database 'smart_parking'` | `database.sql` was not imported |
| `JDBC driver ... not found` | Maven did not download the driver: right-click `pom.xml > Maven > Reload project` |
| `release version 17 not supported` | Set Project SDK **and** Maven importer JDK to 17 or newer (`File > Project Structure`) |
| `CHECK constraint` syntax error on import | Use MySQL 8.0.16+ (older versions ignore/ reject CHECK) |
| Edited `database.properties` has no effect | Re-run (Maven copies it to `target/classes`) |
| Waiting list is empty after restart | It is deliberately in-memory only |
