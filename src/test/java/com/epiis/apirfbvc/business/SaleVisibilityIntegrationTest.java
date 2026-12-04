package com.epiis.apirfbvc.business;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.epiis.apirfbvc.controller.SaleController;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SaleVisibilityIntegrationTest {
    @Autowired JdbcTemplate sql;
    @Autowired SaleController sales;

    @Test
    void scopesPagesAndReceiptsToTheAuthenticatedSeller() {
        for (int i = 1; i <= 2; i++) {
            sql.update("""
                    insert into tuser(iduser,dni,firstname,surname,email,password,role)
                    values(?,?,'Prueba','Ventas',?,'unused','vendedor')
                    """, "scope-user-" + i, "9200000" + i, "scope" + i + "@example.invalid");
            sql.update("""
                    insert into tsale(idsale,salenumber,subtotal,igv,total,paymentmethod,iduser)
                    values(?,?,1.05,0.19,1.24,'Tarjeta',?)
                    """, "scope-sale-" + i, "scope-" + i, "scope-user-" + i);
        }
        var seller = auth("scope1@example.invalid", "VENDEDOR");
        var admin = auth("admin@example.invalid", "ADMINISTRADOR");
        var page = sales.page(seller, 0, 10, null, null, "Tarjeta", "", "").getBody();
        assertNotNull(page);
        assertEquals(1, page.totalElements());
        assertEquals("scope-sale-1", page.content().get(0).get("idSale"));
        assertEquals(200, sales.receipt("scope-sale-1", seller).getStatusCode().value());
        assertEquals(404, sales.receipt("scope-sale-2", seller).getStatusCode().value());
        assertEquals(404, sales.receipt("missing", seller).getStatusCode().value());
        assertEquals(200, sales.receipt("scope-sale-2", admin).getStatusCode().value());
        assertTrue(sales.page(admin, 0, 1, null, null, "Tarjeta", "", "").getBody().totalElements() >= 2);
    }

    private UsernamePasswordAuthenticationToken auth(String email, String role) {
        return UsernamePasswordAuthenticationToken.authenticated(email, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}
