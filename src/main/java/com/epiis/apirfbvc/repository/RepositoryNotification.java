package com.epiis.apirfbvc.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.epiis.apirfbvc.entity.EntityNotification;

@Repository
public interface RepositoryNotification extends JpaRepository<EntityNotification, String> {

    boolean existsByTypeAndLot_IdLotAndReferenceDate(String type, String idLot, LocalDate referenceDate);

    boolean existsByTypeAndProduct_IdProductAndReferenceDate(String type, String idProduct, LocalDate referenceDate);

    List<EntityNotification> findAllByOrderByCreatedAtDesc();

    List<EntityNotification> findByIsReadFalse();

    long countByIsReadFalse();
}
