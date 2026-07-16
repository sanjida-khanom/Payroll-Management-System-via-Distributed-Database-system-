# Payroll-Management-System-via-Distributed-Database-system-


A **Java Swing desktop application** that manages employee payroll across a **distributed MySQL database architecture**. Instead of one central database, employee and payroll data is partitioned across three department-specific databases (HR, IT, Finance), with employee records replicated across all three so any node can resolve an employee lookup.

Built as a Distributed Database Systems course project to demonstrate **horizontal fragmentation**, **replication**, and **distributed query processing** in a working application rather than in theory.

## Overview

The system models a company where each department runs its own payroll database node:

| Database | Department |
|----------|------------|
| `hrpayrolldb` | Human Resources |
| `itpayrolldb` | IT |
| `financepayrolldb` | Finance |

**The distributed design works on two principles:**

- **Fragmentation (payroll data)** — a payroll record is written *only* to the database belonging to that employee's department. Finance payroll never touches the IT node. This is horizontal fragmentation keyed on department.
- **Replication (employee data)** — the `employees` table is replicated across *all three* databases. When an employee is added or updated, `replicateEmployee()` writes the same record to every node using `REPLACE INTO`, so lookups work from any department. Deletes cascade to all three nodes to prevent orphaned records.
- **Distributed query** — when searching for a payroll record by employee ID, the app queries each node in sequence and returns the first match, since it doesn't know in advance which fragment holds the record.

## Features

The UI is a tabbed Swing interface with four panels:

### 1. Submit Payroll
Enter employee ID, name, department, basic salary, bonus, and deductions. The system:
- Routes to the correct department database based on the selected department
- Verifies the employee **exists** (`employeeExists`) before accepting payroll
- Verifies the ID and name **match** (`employeeCredentialsMatch`) to prevent mismatched entries
- Resolves `department_id` via a lookup on `departments`
- Computes `total_salary = basic + bonus − deductions` and inserts the record into that node's `payroll` table

### 2. Query Payroll
Search by employee ID. Performs a distributed search across all three nodes, running a three-table `JOIN` (`payroll` × `employees` × `departments`) and displaying the full salary breakdown from whichever node holds the record.

### 3. Manage Employees
Add, update, or delete employees. Add/update calls `replicateEmployee()` to push the record to all three databases; delete calls `deleteEmployee()` to remove it from all three — keeping replicas consistent.

### 4. Employee List
Refreshes a `JTable` with all employees gathered from every node, using a `HashSet` on `id-name-deptId` to de-duplicate the replicated rows so each employee appears once.

## Tech stack

- **Java** (Swing for GUI, JDBC for database access)
- **MySQL** — three separate database instances/schemas
- **MySQL Connector/J** — JDBC driver

## Project structure

```
Payroll-Management-System/
│
├── src/
│   ├── Main.java              # Application entry point, Swing UI, DBUtil helper class
│   └── TestDBConnection.java  # Standalone connection sanity check
└── README.md
```

`Main.java` also contains the `DBUtil` class, which holds all the distributed logic: `getConnection()`, `getDepartmentId()`, `replicateEmployee()`, `deleteEmployee()`, `employeeExists()`, and `employeeCredentialsMatch()`.

## Prerequisites

- **JDK 17 or later** (the code uses arrow-form `switch` expressions and text blocks)
- **MySQL Server** (XAMPP, WAMP, or a standalone install)
- **MySQL Connector/J** JAR — [download here](https://dev.mysql.com/downloads/connector/j/)

## Database setup

Create all three databases with identical schemas. Run this in MySQL Workbench, phpMyAdmin, or the MySQL CLI:

```sql
-- Repeat for each of the three databases
CREATE DATABASE hrpayrolldb;
CREATE DATABASE itpayrolldb;
CREATE DATABASE financepayrolldb;

USE hrpayrolldb;   -- then repeat the block below for itpayrolldb and financepayrolldb

CREATE TABLE departments (
    department_id   INT PRIMARY KEY AUTO_INCREMENT,
    department_name VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE employees (
    employee_id   INT PRIMARY KEY,
    employee_name VARCHAR(100) NOT NULL,
    department_id INT,
    FOREIGN KEY (department_id) REFERENCES departments(department_id)
);

CREATE TABLE payroll (
    payroll_id    INT PRIMARY KEY AUTO_INCREMENT,
    employee_id   INT,
    department_id INT,
    basic_salary  DOUBLE,
    bonus         DOUBLE,
    deductions    DOUBLE,
    total_salary  DOUBLE,
    FOREIGN KEY (employee_id)   REFERENCES employees(employee_id),
    FOREIGN KEY (department_id) REFERENCES departments(department_id)
);

-- Seed the department rows (required — the app looks these up by name)
INSERT INTO departments (department_name) VALUES ('hr'), ('it'), ('finance');
```

> **Important:** the `departments` table must contain the rows `hr`, `it`, and `finance` in **all three** databases, since `getDepartmentId()` resolves the department by name before any insert.

## Configuration

The connection settings are in the `DBUtil.getConnection()` method in `Main.java`:

```java
String url  = "jdbc:mysql://localhost:3306/" + dbName;
String user = "root";
String pass = "";
```

Update `user` and `pass` to match your MySQL credentials.

## How to run

### Option A — Command line

```bash
# 1. Compile (adjust the connector path/version to yours)
javac -cp ".:mysql-connector-j-8.0.33.jar" -d out src/Main.java

# 2. Run
java -cp "out:mysql-connector-j-8.0.33.jar" Main
```

On **Windows**, use `;` instead of `:` as the classpath separator:

```cmd
javac -cp ".;mysql-connector-j-8.0.33.jar" -d out src\Main.java
java -cp "out;mysql-connector-j-8.0.33.jar" Main
```

### Option B — IntelliJ IDEA / Eclipse / NetBeans

1. Open the project.
2. Add `mysql-connector-j-x.x.x.jar` to the project libraries:
   - **IntelliJ:** File → Project Structure → Libraries → `+` → Java → select the JAR
   - **Eclipse:** Right-click project → Build Path → Configure Build Path → Libraries → Add External JARs
3. Make sure MySQL is running.
4. Run `Main.java`.

### Verify the connection first

Before launching the full app, run the connection test:

```bash
java -cp "out:mysql-connector-j-8.0.33.jar" TestDBConnection
```

Expected output:
```
Connection successful!
```

If this fails, the main app will too — fix the credentials or confirm MySQL is running before going further.

## Usage walkthrough

1. Start MySQL and launch the app — the **Payroll Management System** window opens.
2. Go to **Manage Employees**, add an employee (e.g. ID `101`, name `Rahim`, department `hr`). This replicates to all three databases.
3. Go to **Employee List** → **Refresh** to confirm the employee appears exactly once.
4. Go to **Submit Payroll**, enter the same ID and name, pick `hr`, and enter salary figures. The total is computed and stored in `hrpayrolldb` only.
5. Go to **Query Payroll**, search `101` — the app searches all nodes and returns the record with the full breakdown.

## Distributed concepts demonstrated

| Concept | Where it appears |
|---------|------------------|
| Horizontal fragmentation | Payroll records partitioned by department across nodes |
| Full replication | `employees` table copied to all three nodes via `replicateEmployee()` |
| Replication consistency | `REPLACE INTO` for upserts; deletes cascade to every node |
| Distributed query processing | `Query Payroll` searches nodes sequentially until a match is found |
| Duplicate elimination | `HashSet` de-duplicates replicated rows in the Employee List view |
| Referential integrity | `department_id` resolved via lookup before any insert |

## Known limitations & future improvements

These are honest gaps worth noting — and good next steps if the project is extended:

- **No transaction coordination.** `replicateEmployee()` writes to nodes in a loop; if node 2 fails after node 1 succeeds, the replicas diverge. A real system would use **two-phase commit (2PC)**.
- **Credentials are hardcoded** in `DBUtil`. These should move to a `config.properties` file or environment variables.
- **All nodes are on the same `localhost` MySQL instance**, so this simulates distribution logically rather than across physical machines. Pointing each database at a different host/port would make it genuinely distributed.
- **No connection pooling** — each operation opens and closes its own connection. HikariCP would fix this.
- **No password field on employees** and no login/role separation.
