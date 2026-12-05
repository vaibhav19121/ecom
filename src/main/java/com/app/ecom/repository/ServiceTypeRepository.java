package com.app.ecom.repository;

import com.app.ecom.entity.ServiceType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServiceTypeRepository extends JpaRepository<ServiceType, String> {

    List<ServiceType> findAllByOrderByPositionAsc();
}
