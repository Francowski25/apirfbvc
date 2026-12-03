package com.epiis.apirfbvc.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.epiis.apirfbvc.entity.EntityLot;

@Repository
public interface RepositoryLot extends JpaRepository<EntityLot, String> {
    List<EntityLot> findByProduct_IdProduct(String idProduct);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from EntityLot l where l.idLot = :id")
    Optional<EntityLot> lockById(@Param("id") String id);
    
    List<EntityLot> findByExpirationDateBetween(LocalDate start, LocalDate end);
    
    List<EntityLot> findByProduct_IdProductAndCurrentStockGreaterThanOrderByExpirationDateAsc(String idProduct, int stock);
    
    @Query(value = "select 1 from pg_advisory_xact_lock(20934, 2)", nativeQuery = true)
    int lockLotNumber();

    @Query("select coalesce(sum(l.currentStock), 0) from EntityLot l where l.product.idProduct = :id")
    long sumStockByProduct(@Param("id") String id);

    boolean existsByCode(String code);

    boolean existsByCodeAndIdLotNot(String code, String idLot);

}
