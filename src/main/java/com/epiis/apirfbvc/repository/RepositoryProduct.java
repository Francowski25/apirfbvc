package com.epiis.apirfbvc.repository;

import java.util.Collection;
import java.util.List;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.epiis.apirfbvc.entity.EntityProduct;

@Repository
public interface RepositoryProduct extends JpaRepository<EntityProduct, String> {
	long countByCategory_IdCategory(String idCategory);
	
	long countByLaboratory_IdLaboratory(String idLaboratory); 
	
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from EntityProduct p where p.idProduct in :ids order by p.idProduct")
    List<EntityProduct> lockByIds(@Param("ids") Collection<String> ids);

    boolean existsByName(String name);

}
