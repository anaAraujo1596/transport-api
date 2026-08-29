package com.movilidad.transport.assignment.repository;

import com.movilidad.transport.assignment.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

    List<Attachment> findByAssignmentIdOrderByCreatedAtAsc(UUID assignmentId);
}
