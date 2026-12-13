# Smart Campus Parking and Vehicle Finder - Project Documentation

## 1. Introduction
Campus parking is usually run on paper registers and the guard's memory. This project replaces that with a Java
console application backed by MySQL (through JDBC) that registers vehicles, allocates a free slot by vehicle type,
records entry and exit, calculates the fee, locates any vehicle by registration number and reports occupancy,
history and revenue.

## 2. Objectives
- Register vehicles and allocate slots automatically by type.
- Record entry/exit time; calculate duration and fee.
- Search any parked vehicle by registration number (or owner / type).
- Keep parking history and produce occupancy, revenue, daily and type reports.
- Store all data in MySQL using JDBC with transactions.
- Apply OOP (encapsulation, inheritance, polymorphism, abstraction), collections, generics, streams and exception handling.

## 3. Problem Statement
Manual management is slow and error-prone; drivers cannot see free slots; parked vehicles are hard to find;
times and fees written by hand cause disputes; and there are no statistics to plan capacity.

## 4. Requirements
### 4.1 Functional
| ID | Requirement |
|----|-------------|
| F1 | Park a vehicle (new vehicles are registered first) with automatic or manual slot choice |
| F2 | Search, update and delete vehicles |
| F3 | View slots: all, available, occupied, waiting list |
| F4 | Exit a vehicle, compute duration and fee, free the slot, print the bill |
| F5 | View parking history sorted by vehicle number, entry time, exit time, charges or duration |
| F6 | Occupancy, available-slot, occupied-slot, daily, vehicle-type and revenue reports |
| F7 | Export history and revenue to CSV; import vehicles from CSV |
| F8 | Waiting list when no slot of the type is free |

### 4.2 Non-functional
Reliability (transactions + rollback), security (prepared statements, input validation), usability (clear messages,
validation), maintainability (layered packages, DAO pattern), portability (Java 17, Maven, any OS), performance
(indexes on search columns).

## 5. System Architecture
```mermaid
flowchart LR
    UI[ui.Main<br/>console menu] --> S[service<br/>ParkingService, ReportService]
    S --> D[dao<br/>VehicleDAO, ParkingSlotDAO,<br/>ParkingRecordDAO]
    D --> C[config.DatabaseConnection]
    C --> DB[(MySQL<br/>smart_parking)]
    S --> U[util<br/>InputValidator, CSVExporter,<br/>CSVImporter, RecordComparators]
    S --> M[model]
    D --> M
```

## 6. Database Design
Tables: `vehicles`, `parking_slots`, `parking_records` (third normal form: every non-key column depends only
on the key; vehicle and slot data are stored once and referenced by foreign keys).

### ER diagram
```mermaid
erDiagram
    VEHICLES ||--o{ PARKING_RECORDS : "has many visits"
    PARKING_SLOTS ||--o{ PARKING_RECORDS : "used in"
    VEHICLES {
        int vehicle_id PK
        varchar reg_number UK
        varchar owner_name
        enum vehicle_type
        varchar contact_no
        timestamp created_at
    }
    PARKING_SLOTS {
        int slot_id PK
        varchar slot_number UK
        enum slot_type
        boolean is_occupied
    }
    PARKING_RECORDS {
        int record_id PK
        int vehicle_id FK
        int slot_id FK
        datetime entry_time
        datetime exit_time "NULL while parked"
        decimal fee
    }
```
Constraints: unique registration and slot numbers; `CHECK` on phone format, `fee >= 0`, `exit_time >= entry_time`;
`ON DELETE CASCADE` from vehicle to its records; `ON DELETE RESTRICT` from slot to records.
Indexes: `(slot_type,is_occupied)`, `(vehicle_id,exit_time)`, `(slot_id,exit_time)`, `entry_time`, vehicle type/owner.

## 7. Class Diagram
```mermaid
classDiagram
    class Chargeable {
        <<interface>>
        +calculateFee(long hours) double
        +getRatePerHour() double
    }
    class Vehicle {
        <<abstract>>
        -int vehicleId
        -String regNumber
        -String ownerName
        -String contactNo
        -static int objectsCreated
        +getType() VehicleType
        +calculateFee(long) double
        +compareTo(Vehicle) int
        +create(...)$ Vehicle
    }
    class Bike { +RATE_PER_HOUR = 10 }
    class Car  { +RATE_PER_HOUR = 20 }
    class Bus  { +RATE_PER_HOUR = 50 }
    class ParkingSlot { -slotNumber -slotType -occupied }
    class ParkingRecord {
        -entryTime
        -exitTime
        -fee
        +getBillableHours() long
    }
    class CrudDAO~T,ID~ { <<interface>> }
    class VehicleDAO
    class ParkingSlotDAO
    class ParkingRecordDAO
    class ParkingService
    class ReportService
    Chargeable <|.. Vehicle
    Vehicle <|-- Bike
    Vehicle <|-- Car
    Vehicle <|-- Bus
    ParkingRecord *-- Vehicle : composition
    ParkingRecord o-- ParkingSlot : association
    CrudDAO <|.. VehicleDAO
    ParkingService --> VehicleDAO
    ParkingService --> ParkingSlotDAO
    ParkingService --> ParkingRecordDAO
    ReportService --> ParkingRecordDAO
```

## 8. Sequence Diagram - Vehicle Entry
```mermaid
sequenceDiagram
    actor User
    participant UI as Main
    participant S as ParkingService
    participant D as DAOs
    participant DB as MySQL
    User->>UI: Park Vehicle (reg no, slot?)
    UI->>S: parkVehicle(reg, slot)
    S->>DB: getConnection, setAutoCommit(false)
    S->>D: findByRegNumber / findActiveByReg
    D->>DB: SELECT ... FOR UPDATE
    alt vehicle unknown or already parked
        S-->>UI: VehicleNotFound / DuplicateVehicle (rollback)
    else slot chosen
        S->>D: findFirstFreeByType or validate manual slot
        S->>D: setOccupied(slot, true) + insert record
        S->>DB: COMMIT
        S-->>UI: ParkingRecord
    end
    UI-->>User: "Parked in slot C3"
```

## 9. Flowchart - Vehicle Exit
```mermaid
flowchart TD
    A([Start]) --> B[Enter registration number]
    B --> C{Valid format?}
    C -- No --> X[InvalidInputException] --> Z([Menu])
    C -- Yes --> D{Active record exists?}
    D -- No --> Y[VehicleNotFoundException] --> Z
    D -- Yes --> E[exit time = now]
    E --> F[hours = max 1, ceil minutes / 60]
    F --> G[fee = vehicle.calculateFee hours]
    G --> H[UPDATE record; slot.is_occupied = 0]
    H --> I{Success?}
    I -- No --> R[ROLLBACK + DataAccessException] --> Z
    I -- Yes --> J[COMMIT, print bill]
    J --> K{Someone waiting for this type?}
    K -- Yes --> L[Notify next vehicle] --> Z
    K -- No --> Z
```

## 10. Algorithms
**Slot allocation:** `SELECT ... WHERE slot_type=? AND is_occupied=0 ORDER BY slot_id LIMIT 1 FOR UPDATE` - first free slot of
the type; the row lock stops two simultaneous entries taking the same slot. If none: `ParkingFullException`.

**Fee:** `minutes = exit - entry; hours = max(1, ceil(minutes/60)); fee = hours x rate(type)` (polymorphic `calculateFee`).

**Waiting list:** a FIFO `Queue<Vehicle>` per type (`HashMap<VehicleType, Queue>`); on exit the head is polled and announced.

**Top earners:** totals per vehicle are put in a `PriorityQueue` (max-heap) and polled three times.

**Sorting:** `Comparable` gives natural order (Vehicle by number, ParkingRecord by entry time, ParkingSlot by type then
number); `RecordComparators` supplies number, entry, exit (nulls last), charges and duration.

## 11. Syllabus Coverage
| Concept | Where |
|---------|-------|
| Classes, objects, constructors, constructor chaining | `Vehicle`, `Bike`, `ParkingRecord` |
| Static members | `Vehicle.objectsCreated`, `Vehicle.create`, `InputValidator`, `DatabaseConnection` |
| Encapsulation | private fields + validated setters in `Vehicle` |
| Inheritance / polymorphism / abstraction | `Vehicle` -> `Bike`/`Car`/`Bus`; `calculateFee` |
| Interfaces | `Chargeable`, `CrudDAO`, `Comparable` |
| Composition / association | `ParkingRecord` has a `Vehicle` and a `ParkingSlot` |
| Checked / unchecked / custom / multi-catch | `ParkingException` family; `InvalidInputException`; `Main.run()` |
| try-with-resources | every DAO method, `CSVExporter`, `CSVImporter` |
| ArrayList / HashMap / Queue / PriorityQueue | `ParkingService` (waiting queues), `ReportService` |
| Generics | `CrudDAO<T,ID>`, `CSVExporter.export<T>` |
| Lambda + Stream API | `ReportService`, `ParkingService.searchVehicles` (filter, map, sorted, distinct, limit, collect) |
| Comparator | `RecordComparators` |
| StringBuilder | reports and bill |
| File handling | `FileWriter`/`BufferedWriter`, `FileReader`/`BufferedReader` |
| JDBC | `DriverManager`, `Connection`, `Statement` (`ParkingSlotDAO.findAll`), `PreparedStatement`, `ResultSet`, CRUD, transactions |

## 12. Testing
Automated checks run while building this project (compiled with JDK 21 `javac`, release 17 API):
fee for bike/car/bus, ceil-hour rule (5 min -> 1 h, 61 min -> 2 h, 130 min -> 3 h), comparator ordering incl. nulls last,
natural ordering, registration/phone validation, CSV export escaping, CSV import with
good and bad rows, graceful message when the database/driver is unavailable.

Manual test cases to run against MySQL:
| # | Action | Expected |
|---|--------|----------|
| 1 | Park `PB10AB1234` (already registered) | Slot assigned, no details asked |
| 2 | Park `ABC` | invalid format message |
| 3 | Park a new valid number | Asks owner, phone, type, then parks |
| 4 | Park with a wrong phone number | invalid contact message |
| 5 | Park `DL8CAF5031` (car) | Slot C1 assigned |
| 6 | Park a vehicle already parked (`PB65UB1111`) | "already parked in slot U1" |
| 7 | Park two buses, then a third | `ParkingFullException`, offer waiting list |
| 8 | Manual slot `B1` for a car | `InvalidSlotException` |
| 9 | Exit `PB65UB1111` | Bill, slot U1 freed |
| 10 | Delete a parked vehicle | Refused |
| 11 | Export history, open CSV | Header + one row per record |
| 12 | Import `sample_vehicles.csv` twice | 5 imported, then 5 already existed |

## 13. Future Scope
GUI/web or mobile front end, online payment, number-plate camera (ANP), multi-user roles and admin login, persistent waiting list,
reservations, SMS alerts, pass holders and monthly passes, dashboards.

## 14. Conclusion
The system delivers the complete parking workflow on a layered Core Java design with a normalised MySQL schema,
transaction-safe slot allocation and clear error handling, and it demonstrates the required Java syllabus topics
in a real application.
