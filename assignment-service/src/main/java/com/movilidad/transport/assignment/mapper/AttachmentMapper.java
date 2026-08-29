package com.movilidad.transport.assignment.mapper;

import com.movilidad.transport.assignment.dto.AttachmentResponse;
import com.movilidad.transport.assignment.entity.Attachment;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(config = CentralMapperConfig.class)
public interface AttachmentMapper {

    AttachmentResponse toResponse(Attachment attachment);

    List<AttachmentResponse> toResponseList(List<Attachment> attachments);
}
