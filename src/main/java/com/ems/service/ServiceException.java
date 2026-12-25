package com.ems.service;

/**
 * An expected failure (invalid input, duplicate, missing permission) whose message
 * is written for the user and can be shown in the interface as it is.
 */
public class ServiceException extends RuntimeException {
    public ServiceException(String message) {
        super(message);
    }
}
