package com.movilidad.transport.driver.exception;

/**
 * El numero de licencia identifica al conductor ante la autoridad, asi que no puede repetirse
 * entre dos registros.
 */
public class DuplicateLicenseNumberException extends BusinessRuleException {

    public DuplicateLicenseNumberException(String licenseNumber) {
        super("DUPLICATE_LICENSE_NUMBER",
                "Ya existe un conductor registrado con la licencia %s".formatted(licenseNumber));
    }
}
