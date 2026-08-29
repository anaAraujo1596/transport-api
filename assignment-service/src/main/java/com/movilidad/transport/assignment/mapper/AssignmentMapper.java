package com.movilidad.transport.assignment.mapper;

import com.movilidad.transport.assignment.dto.AssignmentResponse;
import com.movilidad.transport.assignment.entity.Assignment;
import org.mapstruct.Mapper;

import java.util.List;

/**
 * Conversion de la entidad Assignment a su DTO de salida. El alta no pasa por el mapper:
 * la entidad se construye en el servicio despues de validar contra los servicios remotos.
 */
@Mapper(config = CentralMapperConfig.class)
public interface AssignmentMapper {

    AssignmentResponse toResponse(Assignment assignment);

    List<AssignmentResponse> toResponseList(List<Assignment> assignments);
}
