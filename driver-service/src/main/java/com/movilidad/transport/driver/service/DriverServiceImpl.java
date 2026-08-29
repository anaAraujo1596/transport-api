package com.movilidad.transport.driver.service;

import com.movilidad.transport.driver.dto.CreateDriverRequest;
import com.movilidad.transport.driver.dto.DriverResponse;
import com.movilidad.transport.driver.entity.Driver;
import com.movilidad.transport.driver.exception.DriverNotFoundException;
import com.movilidad.transport.driver.exception.DuplicateLicenseNumberException;
import com.movilidad.transport.driver.mapper.DriverMapper;
import com.movilidad.transport.driver.repository.DriverRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DriverServiceImpl implements DriverService {

    private static final Logger log = LoggerFactory.getLogger(DriverServiceImpl.class);

    private final DriverRepository driverRepository;
    private final DriverMapper driverMapper;

    public DriverServiceImpl(DriverRepository driverRepository, DriverMapper driverMapper) {
        this.driverRepository = driverRepository;
        this.driverMapper = driverMapper;
    }

    @Override
    @Transactional
    public DriverResponse create(CreateDriverRequest request) {
        // La verificacion previa existe para devolver un mensaje util; la garantia real la da
        // la restriccion unica de la tabla, que cubre dos altas simultaneas.
        if (driverRepository.existsByLicenseNumber(request.licenseNumber())) {
            throw new DuplicateLicenseNumberException(request.licenseNumber());
        }

        Driver driver = driverRepository.save(driverMapper.toEntity(request));

        log.info("Conductor registrado id={} licencia={}", driver.getId(), driver.getLicenseNumber());

        return driverMapper.toResponse(driver);
    }

    @Override
    public DriverResponse findById(UUID id) {
        return driverRepository.findById(id)
                .map(driverMapper::toResponse)
                .orElseThrow(() -> new DriverNotFoundException(id));
    }

    @Override
    public List<DriverResponse> findActive() {
        List<Driver> activos = driverRepository.findByActiveTrueOrderByNameAsc();

        log.debug("Consulta de conductores activos: {} resultados", activos.size());

        return driverMapper.toResponseList(activos);
    }
}
