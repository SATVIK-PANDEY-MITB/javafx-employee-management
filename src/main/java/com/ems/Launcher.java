package com.ems;

/**
 * Entry point of the executable JAR. Java refuses to start a main class that extends
 * Application from the class path, so this class starts it indirectly.
 */
public class Launcher {
    public static void main(String[] args) {
        EmployeeManagementApp.main(args);
    }
}
