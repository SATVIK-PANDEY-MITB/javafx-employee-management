# Technical Notes

## Layers

| Layer | Package | Responsibility |
|---|---|---|
| Interface | `com.ems.ui`, `com.ems.ui.controller` | Builds the screens in Java code and shows messages |
| Services | `com.ems.service` | Validates input, checks permissions, runs transactions, writes audit records |
| Models | `com.ems.model` | Plain data classes |
| Utilities | `com.ems.util` | Database, password hashing, validation, dialogs |

Services throw `ServiceException` for expected problems such as a duplicate email. Its message is written for the user, and forms show it without closing.

## Database

H2 runs inside the application and stores everything in one file. `DatabaseManager` creates or upgrades the schema at startup.

| Table | Contents |
|---|---|
| `employees` | Employee records. `department` holds the department name |
| `departments` | Name, head and description |
| `attendance` | Employee ID, date, status and remarks |
| `users` | Username, password hash, salt, role and last login |
| `audit_log` | Time, user, action and details |

- All values from users go through prepared statements.
- A change and its audit record are saved in one transaction, so neither exists without the other.
- IDs come from sequences. Version 1.0.0 used the highest ID plus one, which could give a deleted employee's ID, and their attendance, to a new person.
- The tables have no foreign keys, because databases from version 1.0.0 may contain attendance of deleted employees. The services enforce the relationships.

## Login

- Passwords are hashed with PBKDF2-HMAC-SHA256, a random 16-byte salt and 600,000 iterations, using the JDK.
- Version 1.0.0 stored one round of salted SHA-256. Those hashes are replaced at the next successful login.
- Failed logins are recorded. The text typed as an unknown username is not, because it may be a password.

## Packaging

The Maven Shade Plugin builds one JAR with all libraries. Its main class is `Launcher`, because Java does not start a class that extends `Application` from a plain JAR.
