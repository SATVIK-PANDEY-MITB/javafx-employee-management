#!/bin/sh
# Builds, tests and starts the Employee Management System on macOS or Linux.
set -e
cd "$(dirname "$0")"

if ! command -v java >/dev/null 2>&1; then
    echo "Java was not found. Install JDK 11 or newer, for example from https://adoptium.net" >&2
    exit 1
fi

sh ./mvnw clean package
exec java -jar target/EmployeeManagementSystem-1.0.0.jar
