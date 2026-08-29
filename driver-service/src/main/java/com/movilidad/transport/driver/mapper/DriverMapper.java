package com.movilidad.transport.driver.mapper;

import com.movilidad.transport.driver.dto.CreateDriverRequest;
import com.movilidad.transport.driver.dto.DriverResponse;
import com.movilidad.transport.driver.entity.Driver;
import org.mapstruct.Mapper;

import java.util.List;

/**
 * Conversion entre la entidad Driver y sus DTOs.
 * <p>
 * Para el alta, MapStruct usa el unico constructor publico de {@link Driver}, de modo que el
 * id, el estado inicial de actividad y las marcas de auditoria siguen siendo responsabilidad
 * del dominio y de JPA, no del mapper.
 */
@Mapper(config = CentralMapperConfig.class)
public interface DriverMapper {

    Driver toEntity(CreateDriverRequest request);

    DriverResponse toResponse(Driver driver);

    List<DriverResponse> toResponseList(List<Driver> drivers);
}
