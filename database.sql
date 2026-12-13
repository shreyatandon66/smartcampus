-- =====================================================================
--  Smart Campus Parking and Vehicle Finder  -  MySQL 8.x schema
--  Run:  mysql -u root -p < database.sql      (or run it in MySQL Workbench)
--  WARNING: the DROP TABLE statements make this script re-runnable but
--           erase existing data in these three tables.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS smart_parking
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE smart_parking;

DROP TABLE IF EXISTS parking_records;
DROP TABLE IF EXISTS parking_slots;
DROP TABLE IF EXISTS vehicles;

-- ---------------------------------------------------------------------
--  vehicles
-- ---------------------------------------------------------------------
CREATE TABLE vehicles (
    vehicle_id   INT                        NOT NULL AUTO_INCREMENT,
    reg_number   VARCHAR(15)                NOT NULL,
    owner_name   VARCHAR(50)                NOT NULL,
    vehicle_type ENUM('BIKE','CAR','BUS')   NOT NULL,
    contact_no   VARCHAR(10)                NOT NULL,
    created_at   TIMESTAMP                  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (vehicle_id),
    CONSTRAINT uq_vehicle_reg   UNIQUE (reg_number),
    CONSTRAINT chk_vehicle_contact CHECK (contact_no REGEXP '^[0-9]{10}$')
) ENGINE=InnoDB;

CREATE INDEX idx_vehicles_type  ON vehicles (vehicle_type);
CREATE INDEX idx_vehicles_owner ON vehicles (owner_name);

-- ---------------------------------------------------------------------
--  parking_slots  (16 pre-loaded rows: 6 bike, 8 car, 2 bus)
-- ---------------------------------------------------------------------
CREATE TABLE parking_slots (
    slot_id     INT                        NOT NULL AUTO_INCREMENT,
    slot_number VARCHAR(5)                 NOT NULL,
    slot_type   ENUM('BIKE','CAR','BUS')   NOT NULL,
    is_occupied BOOLEAN                    NOT NULL DEFAULT 0,
    PRIMARY KEY (slot_id),
    CONSTRAINT uq_slot_number UNIQUE (slot_number)
) ENGINE=InnoDB;

CREATE INDEX idx_slots_type_occupied ON parking_slots (slot_type, is_occupied);

-- ---------------------------------------------------------------------
--  parking_records  (exit_time stays NULL while the vehicle is parked)
-- ---------------------------------------------------------------------
CREATE TABLE parking_records (
    record_id  INT           NOT NULL AUTO_INCREMENT,
    vehicle_id INT           NOT NULL,
    slot_id    INT           NOT NULL,
    entry_time DATETIME      NOT NULL,
    exit_time  DATETIME      NULL,
    fee        DECIMAL(8,2)  NOT NULL DEFAULT 0.00,
    PRIMARY KEY (record_id),
    CONSTRAINT fk_record_vehicle FOREIGN KEY (vehicle_id)
        REFERENCES vehicles (vehicle_id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_record_slot FOREIGN KEY (slot_id)
        REFERENCES parking_slots (slot_id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_record_fee  CHECK (fee >= 0),
    CONSTRAINT chk_record_time CHECK (exit_time IS NULL OR exit_time >= entry_time)
) ENGINE=InnoDB;

CREATE INDEX idx_records_vehicle ON parking_records (vehicle_id, exit_time);
CREATE INDEX idx_records_slot    ON parking_records (slot_id, exit_time);
CREATE INDEX idx_records_entry   ON parking_records (entry_time);

-- =====================================================================
--  SAMPLE DATA
-- =====================================================================

-- Slots: ids 1-6 bike, 7-14 car, 15-16 bus
INSERT INTO parking_slots (slot_number, slot_type) VALUES
('B1','BIKE'),('B2','BIKE'),('B3','BIKE'),('B4','BIKE'),('B5','BIKE'),('B6','BIKE'),
('C1','CAR'),('C2','CAR'),('C3','CAR'),('C4','CAR'),('C5','CAR'),('C6','CAR'),('C7','CAR'),('C8','CAR'),
('U1','BUS'),('U2','BUS');

INSERT INTO vehicles (reg_number, owner_name, vehicle_type, contact_no) VALUES
('PB10AB1234', 'Rahul Sharma',       'BIKE', '9876543210'),  -- id 1
('PB65CD5678', 'Ananya Setia',       'CAR',  '9812345678'),  -- id 2
('CH01EF9012', 'Gurasees Singh',     'CAR',  '9988776655'),  -- id 3
('PB11GH3456', 'Shreya Verma',       'BIKE', '9123456789'),  -- id 4
('HR26JK7890', 'Bhaskar Rao',        'CAR',  '9876501234'),  -- id 5
('PB65UB1111', 'Chitkara Transport', 'BUS',  '9815001111'),  -- id 6
('PB03MN2468', 'Neha Gupta',         'BIKE', '9877712345'),  -- id 7
('DL8CAF5031', 'Vikram Anand',       'CAR',  '9871234567'),  -- id 8 (never parked)
('PB12XY7777', 'Karan Mehta',        'CAR',  '9855512345'),  -- id 9
('PB65BS2222', 'Chitkara Transport', 'BUS',  '9815002222');  -- id 10

-- Completed visits (fee = ceil(hours) x rate: bike 10, car 20, bus 50)
INSERT INTO parking_records (vehicle_id, slot_id, entry_time, exit_time, fee) VALUES
(1,  1,  DATE_SUB(NOW(), INTERVAL 4320 MINUTE), DATE_SUB(NOW(), INTERVAL 4190 MINUTE),  30.00),
(2,  7,  DATE_SUB(NOW(), INTERVAL 4300 MINUTE), DATE_SUB(NOW(), INTERVAL 4150 MINUTE),  60.00),
(3,  8,  DATE_SUB(NOW(), INTERVAL 2900 MINUTE), DATE_SUB(NOW(), INTERVAL 2855 MINUTE),  20.00),
(6,  15, DATE_SUB(NOW(), INTERVAL 2800 MINUTE), DATE_SUB(NOW(), INTERVAL 2560 MINUTE), 200.00),
(4,  2,  DATE_SUB(NOW(), INTERVAL 1500 MINUTE), DATE_SUB(NOW(), INTERVAL 1439 MINUTE),  20.00),
(5,  9,  DATE_SUB(NOW(), INTERVAL 1450 MINUTE), DATE_SUB(NOW(), INTERVAL 1150 MINUTE), 100.00),
(7,  3,  DATE_SUB(NOW(), INTERVAL 700 MINUTE),  DATE_SUB(NOW(), INTERVAL 610 MINUTE),   20.00),
(2,  7,  DATE_SUB(NOW(), INTERVAL 600 MINUTE),  DATE_SUB(NOW(), INTERVAL 475 MINUTE),   60.00),
(10, 16, DATE_SUB(NOW(), INTERVAL 500 MINUTE),  DATE_SUB(NOW(), INTERVAL 320 MINUTE),  150.00),
(9,  10, DATE_SUB(NOW(), INTERVAL 300 MINUTE),  DATE_SUB(NOW(), INTERVAL 265 MINUTE),   20.00);

-- Vehicles that are parked right now (exit_time NULL) + matching occupied slots
INSERT INTO parking_records (vehicle_id, slot_id, entry_time, exit_time, fee) VALUES
(1, 1,  DATE_SUB(NOW(), INTERVAL 95 MINUTE), NULL, 0.00),
(3, 8,  DATE_SUB(NOW(), INTERVAL 40 MINUTE), NULL, 0.00),
(6, 15, DATE_SUB(NOW(), INTERVAL 20 MINUTE), NULL, 0.00);

UPDATE parking_slots SET is_occupied = 1 WHERE slot_id IN (1, 8, 15);

-- Quick check
SELECT slot_type, COUNT(*) AS total, SUM(is_occupied) AS occupied FROM parking_slots GROUP BY slot_type;
