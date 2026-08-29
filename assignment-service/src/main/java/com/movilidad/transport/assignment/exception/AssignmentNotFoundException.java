package com.movilidad.transport.assignment.exception;

import org.springframework.http.HttpStatus;

import java.util.UUID;

public class AssignmentNotFoundException extends ApiException {

    public AssignmentNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "ASSIGNMENT_NOT_FOUND",
                "No existe una asignacion con el id %s".formatted(id));
    }
}
