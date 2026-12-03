package com.epiis.apirfbvc.business;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.epiis.apirfbvc.dto.request.RequestLotQuickFilter;
import com.epiis.apirfbvc.dto.request.RequestLotUpdate;
import com.epiis.apirfbvc.dto.response.ResponseLotAlertSummary;
import com.epiis.apirfbvc.dto.response.ResponseLotGetAll;
import com.epiis.apirfbvc.dto.response.ResponseLotUpdate;
import com.epiis.apirfbvc.entity.EntityLot;
import com.epiis.apirfbvc.entity.EntityProduct;
import com.epiis.apirfbvc.entity.EntitySupplier;
import com.epiis.apirfbvc.repository.RepositoryLot;
import com.epiis.apirfbvc.repository.RepositorySupplier;

@ExtendWith(MockitoExtension.class)
class BusinessLotTest {

    @Mock
    RepositoryLot repositoryLot;

    @Mock
    RepositorySupplier repositorySupplier;

    @InjectMocks
    BusinessLot businessLot;

    private EntityProduct product(String id, String name, int stockMinimum) {
        EntityProduct p = new EntityProduct();
        p.setIdProduct(id);
        p.setName(name);
        p.setStockMinimum(stockMinimum);
        return p;
    }

    private EntitySupplier supplier(String id, String name) {
        EntitySupplier s = new EntitySupplier();
        s.setIdSupplier(id);
        s.setName(name);
        return s;
    }

    private EntityLot lot(String id, String code, LocalDate exp, int stock, EntityProduct p, EntitySupplier s) {
        EntityLot l = new EntityLot();
        l.setIdLot(id);
        l.setCode(code);
        l.setExpirationDate(exp);
        l.setCurrentStock(stock);
        l.setPurchasePrice(new BigDecimal("10.50"));
        l.setProduct(p);
        l.setSupplier(s);
        return l;
    }

    @Test
    @DisplayName("PL-01: evalúa stock mínimo por suma total de lotes del producto (incluyendo stock exacto)")
    void evaluaStockMinimoPorProductoTotal() {
        LocalDate hoy = BusinessUtils.todayLima();
        EntityProduct p1 = product("p1", "Paracetamol", 10);
        EntityLot l1 = lot("l1", "LOT-001", hoy.plusDays(40), 4, p1, null);
        EntityLot l2 = lot("l2", "LOT-002", hoy.plusDays(5), 6, p1, null);

        when(repositoryLot.findAll()).thenReturn(List.of(l1, l2));

        ResponseLotGetAll res = businessLot.getAll();

        assertEquals("success", res.getType());
        assertEquals(2, res.getListLots().size());
        Map<String, Object> first = res.getListLots().get(0);
        assertEquals(10, first.get("productTotalStock"));
        assertEquals(10, first.get("stockMinimum"));
        assertEquals(true, first.get("isLowStock"));
    }

    @Test
    @DisplayName("PL-02: actualiza code, expirationDate, purchasePrice e idSupplier sin alterar currentStock")
    void actualizaLoteSinAlterarStock() {
        LocalDate hoy = BusinessUtils.todayLima();
        EntityProduct p1 = product("p1", "Ibuprofeno", 5);
        EntitySupplier supOld = supplier("s1", "Proveedor 1");
        EntitySupplier supNew = supplier("s2", "Proveedor 2");
        EntityLot existing = lot("l1", "LOT-OLD", hoy.minusDays(5), 25, p1, supOld);

        when(repositoryLot.findById("l1")).thenReturn(Optional.of(existing));
        when(repositoryLot.existsByCodeAndIdLotNot("LOT-NEW", "l1")).thenReturn(false);
        when(repositorySupplier.findById("s2")).thenReturn(Optional.of(supNew));
        when(repositoryLot.save(any(EntityLot.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repositoryLot.findByProduct_IdProduct("p1")).thenReturn(List.of(existing));

        RequestLotUpdate req = new RequestLotUpdate();
        req.setIdLot("l1");
        req.setCode(" LOT-NEW ");
        req.setExpirationDate(hoy.plusDays(60).toString());
        req.setPurchasePrice(new BigDecimal("14.75"));
        req.setIdSupplier("s2");

        ResponseLotUpdate res = businessLot.update(req);

        ArgumentCaptor<EntityLot> captor = ArgumentCaptor.forClass(EntityLot.class);
        verify(repositoryLot).save(captor.capture());
        assertEquals("success", res.getType());
        assertEquals("LOT-NEW", captor.getValue().getCode());
        assertEquals(25, captor.getValue().getCurrentStock());
        assertEquals(supNew, captor.getValue().getSupplier());
        assertEquals(0, new BigDecimal("14.75").compareTo(captor.getValue().getPurchasePrice()));
    }

    @Test
    @DisplayName("PL-03: permite corregir un lote vencido advirtiendo si la fecha sigue vencida")
    void permiteCorregirLoteVencidoConAdvertencia() {
        LocalDate hoy = BusinessUtils.todayLima();
        EntityProduct p1 = product("p1", "Amoxicilina", 5);
        EntityLot existing = lot("l1", "LOT-EXP", hoy.minusDays(10), 3, p1, null);

        when(repositoryLot.findById("l1")).thenReturn(Optional.of(existing));
        when(repositoryLot.existsByCodeAndIdLotNot("LOT-EXP", "l1")).thenReturn(false);
        when(repositoryLot.save(any(EntityLot.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repositoryLot.findByProduct_IdProduct("p1")).thenReturn(List.of(existing));

        RequestLotUpdate req = new RequestLotUpdate();
        req.setIdLot("l1");
        req.setCode("LOT-EXP");
        req.setExpirationDate(hoy.minusDays(1).toString());
        req.setPurchasePrice(new BigDecimal("5.00"));

        ResponseLotUpdate res = businessLot.update(req);

        assertEquals("success", res.getType());
        assertTrue(res.listMessage.get(0).contains("se encuentra vencida"));
    }

    @Test
    @DisplayName("PL-04: rechaza fecha de calendario inválida (ej. 2026-02-30)")
    void rechazaFechaInvalida() {
        EntityLot existing = lot("l1", "LOT-1", BusinessUtils.todayLima().plusDays(10), 5, null, null);
        when(repositoryLot.findById("l1")).thenReturn(Optional.of(existing));
        when(repositoryLot.existsByCodeAndIdLotNot("LOT-1", "l1")).thenReturn(false);

        RequestLotUpdate req = new RequestLotUpdate();
        req.setIdLot("l1");
        req.setCode("LOT-1");
        req.setExpirationDate("2026-02-30");
        req.setPurchasePrice(new BigDecimal("5.00"));

        ResponseLotUpdate res = businessLot.update(req);

        assertEquals("error", res.getType());
        verify(repositoryLot, never()).save(any());
    }

    @Test
    @DisplayName("PL-05: consultas rápidas filtran correctamente por vencidos, por vencer y stock mínimo")
    void consultasRapidasFuncionan() {
        LocalDate hoy = BusinessUtils.todayLima();
        EntityProduct pLow = product("p1", "Producto Bajo", 10);
        EntityProduct pOk = product("p2", "Producto OK", 5);
        EntityLot lExp = lot("l1", "L-EXP", hoy.minusDays(2), 4, pLow, null);
        EntityLot lSoon = lot("l2", "L-SOON", hoy.plusDays(10), 6, pLow, null);
        EntityLot lValid = lot("l3", "L-OK", hoy.plusDays(90), 20, pOk, null);

        when(repositoryLot.findAll()).thenReturn(List.of(lExp, lSoon, lValid));

        RequestLotQuickFilter reqLow = new RequestLotQuickFilter();
        reqLow.setFilterType("LOW_STOCK");
        ResponseLotGetAll resLow = businessLot.quickSearch(reqLow);
        assertEquals("success", resLow.getType());
        assertEquals(2, resLow.getListLots().size());

        RequestLotQuickFilter reqExpiring = new RequestLotQuickFilter();
        reqExpiring.setFilterType("EXPIRING");
        ResponseLotGetAll resExpiring = businessLot.quickSearch(reqExpiring);
        assertEquals(1, resExpiring.getListLots().size());
        assertEquals("L-SOON", resExpiring.getListLots().get(0).get("code"));

        ResponseLotAlertSummary summary = businessLot.getAlertsSummary();
        assertEquals("success", summary.getType());
        assertEquals(1L, summary.getResumen().get("vencidos"));
        assertEquals(1L, summary.getResumen().get("porVencer"));
        assertEquals(1, summary.getResumen().get("productosStockMinimo"));
    }
}
