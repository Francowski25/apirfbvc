package com.epiis.apirfbvc.repository;

import java.util.Date;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.epiis.apirfbvc.entity.EntitySale;

@Repository
public interface RepositorySale extends JpaRepository<EntitySale, String>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<EntitySale> {
    java.util.Optional<EntitySale> findByIdSaleAndUser_Email(String id, String email);
    interface PaymentSummary {
        String getMethod();
        long getCountSales();
        long getCompleted();
        long getTodayCount();
        java.math.BigDecimal getAmount();
        java.math.BigDecimal getTodayAmount();
    }

    @Query("""
        select s.paymentMethod as method, count(s) as countSales,
          sum(case when s.status='Completada' then 1 else 0 end) as completed,
          sum(case when s.saleDate >= :start and s.saleDate < :end then 1 else 0 end) as todayCount,
          sum(case when s.status='Completada' then s.total else 0 end) as amount,
          sum(case when s.status='Completada' and s.saleDate >= :start and s.saleDate < :end then s.total else 0 end) as todayAmount
        from EntitySale s left join s.user u where (:owner is null or u.email=:owner)
        group by s.paymentMethod order by s.paymentMethod
        """)
    List<PaymentSummary> summarize(String owner, Date start, Date end);

    @Query(value = "select 1 from pg_advisory_xact_lock(20934, 1)", nativeQuery = true)
    int lockSaleNumber();

    List<EntitySale> findByStatusOrderBySaleDateDesc(String status);

    List<EntitySale> findBySaleDateGreaterThanEqualAndStatus(Date startDate, String status);

    List<EntitySale> findBySaleDateBetweenAndStatus(Date start, Date end, String status);

    boolean existsBySaleNumber(String saleNumber);

    List<EntitySale> findAllByUser_IdUserOrderBySaleDateDesc(String idUser);
}