package com.epiis.apirfbvc.business;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.epiis.apirfbvc.dto.request.RequestNotificationFilter;
import com.epiis.apirfbvc.dto.request.RequestNotificationMarkRead;
import com.epiis.apirfbvc.dto.response.ResponseNotificationAction;
import com.epiis.apirfbvc.dto.response.ResponseNotificationGetAll;
import com.epiis.apirfbvc.dto.response.ResponseNotificationSummary;
import com.epiis.apirfbvc.entity.EntityLot;
import com.epiis.apirfbvc.entity.EntityNotification;
import com.epiis.apirfbvc.entity.EntityProduct;
import com.epiis.apirfbvc.repository.RepositoryLot;
import com.epiis.apirfbvc.repository.RepositoryNotification;
import com.epiis.apirfbvc.repository.RepositoryProduct;

@ExtendWith(MockitoExtension.class)
class BusinessNotificationTest {

    @Mock
    RepositoryNotification repositoryNotification;

    @Mock
    RepositoryLot repositoryLot;

    @Mock
    RepositoryProduct repositoryProduct;

    @InjectMocks
    BusinessNotification businessNotification;

    private EntityProduct product(String id, String name, int stockMin) {
        EntityProduct p = new EntityProduct();
        p.setIdProduct(id);
        p.setName(name);
        p.setStockMinimum(stockMin);
        p.setStatus("activo");
        return p;
    }

    private EntityLot lot(String id, String code, LocalDate exp, int stock, EntityProduct p) {
        EntityLot l = new EntityLot();
        l.setIdLot(id);
        l.setCode(code);
        l.setExpirationDate(exp);
        l.setCurrentStock(stock);
        l.setProduct(p);
        return l;
    }

    @Test
    @DisplayName("PN-01: loginSummary sincroniza de forma idempotente vencidos, por vencer y stock mínimo exacto")
    void loginSummarySincronizaIdempotente() {
        LocalDate hoy = BusinessUtils.todayLima();
        EntityProduct p1 = product("p1", "Paracetamol", 10);
        EntityLot lSoon = lot("l1", "LOT-SOON", hoy.plusDays(10), 4, p1);
        EntityLot lExp = lot("l2", "LOT-EXP", hoy.minusDays(2), 6, p1);

        when(repositoryLot.findAll()).thenReturn(List.of(lSoon, lExp));
        when(repositoryProduct.findAll()).thenReturn(List.of(p1));
        when(repositoryNotification.existsByTypeAndLot_IdLotAndReferenceDate(
                BusinessNotification.TYPE_POR_VENCER, "l1", hoy)).thenReturn(false);
        when(repositoryNotification.existsByTypeAndLot_IdLotAndReferenceDate(
                BusinessNotification.TYPE_VENCIDO, "l2", hoy)).thenReturn(true);
        when(repositoryNotification.existsByTypeAndProduct_IdProductAndReferenceDate(
                BusinessNotification.TYPE_STOCK_MINIMO, "p1", hoy)).thenReturn(false);
        when(repositoryNotification.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());

        ResponseNotificationSummary res = businessNotification.getLoginSummary();

        assertEquals("success", res.getType());
        assertEquals(1L, res.getResumen().get("expiringCount"));
        assertEquals(1L, res.getResumen().get("expiredCount"));
        assertEquals(1L, res.getResumen().get("lowStockCount"));
        // l1 (POR_VENCER) + p1 (STOCK_MINIMO exacto 4+6=10 <= 10), mientras l2 ya existía
        verify(repositoryNotification, times(2)).save(any(EntityNotification.class));
    }

    @Test
    @DisplayName("PN-02: getAll valida fechas inválidas o invertidas")
    void getAllValidaFechas() {
        RequestNotificationFilter invalidFormat = new RequestNotificationFilter();
        invalidFormat.setDateFrom("2026-02-30");
        ResponseNotificationGetAll res1 = businessNotification.getAll(invalidFormat);
        assertEquals("error", res1.getType());

        RequestNotificationFilter inverted = new RequestNotificationFilter();
        inverted.setDateFrom("2026-12-10");
        inverted.setDateTo("2026-12-01");
        ResponseNotificationGetAll res2 = businessNotification.getAll(inverted);
        assertEquals("error", res2.getType());
    }

    @Test
    @DisplayName("PN-03: getAll filtra por tipo, estado leído y texto")
    void getAllFiltraCorrectamente() {
        LocalDate hoy = BusinessUtils.todayLima();
        EntityNotification n1 = new EntityNotification();
        n1.setIdNotification("n1");
        n1.setType(BusinessNotification.TYPE_POR_VENCER);
        n1.setSeverity(BusinessNotification.SEVERITY_WARN);
        n1.setTitle("Lote próximo a vencer");
        n1.setMessage("LOT-01 vence pronto");
        n1.setRead(false);
        n1.setReferenceDate(hoy);
        n1.setCreatedAt(new Date());

        EntityNotification n2 = new EntityNotification();
        n2.setIdNotification("n2");
        n2.setType(BusinessNotification.TYPE_VENCIDO);
        n2.setSeverity(BusinessNotification.SEVERITY_DANGER);
        n2.setTitle("Lote vencido");
        n2.setMessage("LOT-02 expiró");
        n2.setRead(true);
        n2.setReferenceDate(hoy);
        n2.setCreatedAt(new Date());

        when(repositoryLot.findAll()).thenReturn(List.of());
        when(repositoryProduct.findAll()).thenReturn(List.of());
        when(repositoryNotification.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(n1, n2));

        RequestNotificationFilter filter = new RequestNotificationFilter();
        filter.setType("POR_VENCER");
        filter.setIsRead(false);
        filter.setQuery("lot-01");

        ResponseNotificationGetAll res = businessNotification.getAll(filter);

        assertEquals("success", res.getType());
        assertEquals(1, res.getListNotifications().size());
        assertEquals("n1", res.getListNotifications().get(0).get("idNotification"));
    }

    @Test
    @DisplayName("PN-04: markRead marca una notificación o todas como leídas")
    void markReadFunciona() {
        EntityNotification n1 = new EntityNotification();
        n1.setIdNotification("n1");
        n1.setRead(false);

        when(repositoryNotification.findById("n1")).thenReturn(Optional.of(n1));

        RequestNotificationMarkRead reqOne = new RequestNotificationMarkRead();
        reqOne.setIdNotification("n1");
        reqOne.setMarkAll(false);
        ResponseNotificationAction resOne = businessNotification.markRead(reqOne);

        assertEquals("success", resOne.getType());
        assertTrue(n1.isRead());
        verify(repositoryNotification).save(n1);

        EntityNotification n2 = new EntityNotification();
        n2.setIdNotification("n2");
        n2.setRead(false);
        when(repositoryNotification.findByIsReadFalse()).thenReturn(List.of(n2));

        RequestNotificationMarkRead reqAll = new RequestNotificationMarkRead();
        reqAll.setMarkAll(true);
        ResponseNotificationAction resAll = businessNotification.markRead(reqAll);

        assertEquals("success", resAll.getType());
        assertTrue(n2.isRead());
        verify(repositoryNotification).saveAll(List.of(n2));
    }
}
