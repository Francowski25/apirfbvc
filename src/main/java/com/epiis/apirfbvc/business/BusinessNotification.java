package com.epiis.apirfbvc.business;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

@Service
public class BusinessNotification {

    public static final String TYPE_POR_VENCER = "POR_VENCER";
    public static final String TYPE_VENCIDO = "VENCIDO";
    public static final String TYPE_STOCK_MINIMO = "STOCK_MINIMO";

    public static final String SEVERITY_WARN = "warn";
    public static final String SEVERITY_DANGER = "danger";
    public static final String SEVERITY_INFO = "info";

    private static final int DEFAULT_EXPIRING_DAYS = 30;
    private static final int SUMMARY_LIMIT = 20;

    private final RepositoryNotification repositoryNotification;
    private final RepositoryLot repositoryLot;
    private final RepositoryProduct repositoryProduct;

    public BusinessNotification(
            RepositoryNotification repositoryNotification,
            RepositoryLot repositoryLot,
            RepositoryProduct repositoryProduct) {
        this.repositoryNotification = repositoryNotification;
        this.repositoryLot = repositoryLot;
        this.repositoryProduct = repositoryProduct;
    }

    @Transactional
    public ResponseNotificationSummary getLoginSummary() {
        ResponseNotificationSummary response = new ResponseNotificationSummary();

        LocalDate hoy = BusinessUtils.todayLima();
        LocalDate limite = hoy.plusDays(DEFAULT_EXPIRING_DAYS);

        List<EntityLot> allLots = repositoryLot.findAll();
        List<EntityProduct> allProducts = repositoryProduct.findAll();
        Map<String, Integer> stockByProduct = buildStockByProduct(allLots);

        syncNotifications(hoy, limite, allLots, allProducts, stockByProduct);

        long expiringCount = allLots.stream()
                .filter(l -> l.getExpirationDate() != null)
                .filter(l -> !l.getExpirationDate().isBefore(hoy) && !l.getExpirationDate().isAfter(limite))
                .count();

        long expiredCount = allLots.stream()
                .filter(l -> l.getExpirationDate() != null && l.getExpirationDate().isBefore(hoy))
                .count();

        long lowStockCount = allProducts.stream()
                .filter(this::isActiveProduct)
                .filter(p -> stockByProduct.getOrDefault(p.getIdProduct(), 0) <= p.getStockMinimum())
                .count();

        List<EntityNotification> ordered = repositoryNotification.findAllByOrderByCreatedAtDesc();
        long unreadCount = ordered.stream().filter(n -> !n.isRead()).count();

        List<Map<String, Object>> list = ordered.stream()
                .limit(SUMMARY_LIMIT)
                .map(this::toMap)
                .toList();

        Map<String, Object> resumen = new HashMap<>();
        resumen.put("evaluationDate", hoy.toString());
        resumen.put("expiringCount", expiringCount);
        resumen.put("expiredCount", expiredCount);
        resumen.put("lowStockCount", lowStockCount);
        resumen.put("unreadCount", unreadCount);

        response.setResumen(resumen);
        response.setListNotifications(list);
        response.success();
        return response;
    }

    @Transactional
    public ResponseNotificationGetAll getAll(RequestNotificationFilter request) {
        ResponseNotificationGetAll response = new ResponseNotificationGetAll();
        RequestNotificationFilter safeRequest = request != null ? request : new RequestNotificationFilter();

        LocalDate dateFrom = null;
        LocalDate dateTo = null;

        try {
            if (BusinessUtils.isNotBlank(safeRequest.getDateFrom())) {
                dateFrom = BusinessUtils.parseStrictLocalDate(safeRequest.getDateFrom());
            }
            if (BusinessUtils.isNotBlank(safeRequest.getDateTo())) {
                dateTo = BusinessUtils.parseStrictLocalDate(safeRequest.getDateTo());
            }
        } catch (DateTimeParseException | IllegalArgumentException e) {
            response.error();
            response.listMessage.add("El rango de fechas no es válido. Use el formato yyyy-MM-dd.");
            return response;
        }

        if (dateFrom != null && dateTo != null && dateFrom.isAfter(dateTo)) {
            response.error();
            response.listMessage.add("La fecha 'Desde' no puede ser mayor que la fecha 'Hasta'.");
            return response;
        }

        LocalDate hoy = BusinessUtils.todayLima();
        LocalDate limite = hoy.plusDays(DEFAULT_EXPIRING_DAYS);

        List<EntityLot> allLots = repositoryLot.findAll();
        List<EntityProduct> allProducts = repositoryProduct.findAll();
        Map<String, Integer> stockByProduct = buildStockByProduct(allLots);
        syncNotifications(hoy, limite, allLots, allProducts, stockByProduct);

        String typeFilter = safeTrim(safeRequest.getType()).toUpperCase(Locale.ROOT);
        String severityFilter = safeTrim(safeRequest.getSeverity()).toLowerCase(Locale.ROOT);
        String queryFilter = safeTrim(safeRequest.getQuery()).toLowerCase(Locale.ROOT);
        Boolean isReadFilter = safeRequest.getIsRead();
        LocalDate finalDateFrom = dateFrom;
        LocalDate finalDateTo = dateTo;

        List<EntityNotification> allNotifications = repositoryNotification.findAllByOrderByCreatedAtDesc();

        List<EntityNotification> filtered = allNotifications.stream()
                .filter(n -> typeFilter.isEmpty() || typeFilter.equalsIgnoreCase(n.getType()))
                .filter(n -> severityFilter.isEmpty() || severityFilter.equalsIgnoreCase(n.getSeverity()))
                .filter(n -> isReadFilter == null || n.isRead() == isReadFilter)
                .filter(n -> matchesDateRange(n, finalDateFrom, finalDateTo))
                .filter(n -> queryFilter.isEmpty() || matchesQuery(n, queryFilter))
                .toList();

        long unreadCount = allNotifications.stream().filter(n -> !n.isRead()).count();
        long porVencerCount = allNotifications.stream().filter(n -> TYPE_POR_VENCER.equals(n.getType())).count();
        long vencidosCount = allNotifications.stream().filter(n -> TYPE_VENCIDO.equals(n.getType())).count();
        long stockMinimoCount = allNotifications.stream().filter(n -> TYPE_STOCK_MINIMO.equals(n.getType())).count();

        Map<String, Object> resumen = new HashMap<>();
        resumen.put("evaluationDate", hoy.toString());
        resumen.put("total", allNotifications.size());
        resumen.put("filteredTotal", filtered.size());
        resumen.put("unread", unreadCount);
        resumen.put("porVencer", porVencerCount);
        resumen.put("vencidos", vencidosCount);
        resumen.put("stockMinimo", stockMinimoCount);

        response.setResumen(resumen);
        response.setListNotifications(filtered.stream().map(this::toMap).toList());
        response.success();
        return response;
    }

    @Transactional
    public ResponseNotificationAction markRead(RequestNotificationMarkRead request) {
        ResponseNotificationAction response = new ResponseNotificationAction();

        if (request == null) {
            response.error();
            response.listMessage.add("La solicitud es obligatoria.");
            return response;
        }

        Date now = new Date();

        if (request.isMarkAll()) {
            List<EntityNotification> unread = repositoryNotification.findByIsReadFalse();
            for (EntityNotification n : unread) {
                n.setRead(true);
                n.setReadAt(now);
            }
            if (!unread.isEmpty()) {
                repositoryNotification.saveAll(unread);
            }
            response.success();
            response.listMessage.add("Todas las notificaciones fueron marcadas como leídas.");
            return response;
        }

        if (BusinessUtils.isBlank(request.getIdNotification())) {
            response.error();
            response.listMessage.add("El idNotification es obligatorio.");
            return response;
        }

        Optional<EntityNotification> opt = repositoryNotification.findById(request.getIdNotification().trim());
        if (opt.isEmpty()) {
            response.error();
            response.listMessage.add("No se encontró la notificación solicitada.");
            return response;
        }

        EntityNotification notification = opt.get();
        notification.setRead(true);
        notification.setReadAt(now);
        repositoryNotification.save(notification);

        response.success();
        response.listMessage.add("Notificación marcada como leída.");
        return response;
    }

    private void syncNotifications(
            LocalDate hoy,
            LocalDate limite,
            List<EntityLot> allLots,
            List<EntityProduct> allProducts,
            Map<String, Integer> stockByProduct) {
        Date now = new Date();

        for (EntityLot lot : allLots) {
            LocalDate exp = lot.getExpirationDate();
            if (exp == null) {
                continue;
            }

            String productName = lot.getProduct() != null ? lot.getProduct().getName() : BusinessUtils.SIN_PRODUCTO;

            if (exp.isBefore(hoy)) {
                saveLotNotificationIfAbsent(
                        TYPE_VENCIDO,
                        SEVERITY_DANGER,
                        "Lote vencido",
                        "El lote " + lot.getCode() + " (" + productName + ") venció el " + exp + ".",
                        lot,
                        hoy,
                        now);
            } else if (!exp.isAfter(limite)) {
                saveLotNotificationIfAbsent(
                        TYPE_POR_VENCER,
                        SEVERITY_WARN,
                        "Lote próximo a vencer",
                        "El lote " + lot.getCode() + " (" + productName + ") vence el " + exp + ".",
                        lot,
                        hoy,
                        now);
            }
        }

        for (EntityProduct product : allProducts) {
            if (!isActiveProduct(product)) {
                continue;
            }

            int totalStock = stockByProduct.getOrDefault(product.getIdProduct(), 0);
            if (totalStock <= product.getStockMinimum()) {
                boolean exists = repositoryNotification.existsByTypeAndProduct_IdProductAndReferenceDate(
                        TYPE_STOCK_MINIMO,
                        product.getIdProduct(),
                        hoy);
                if (!exists) {
                    EntityNotification notification = new EntityNotification();
                    notification.setIdNotification(UUID.randomUUID().toString());
                    notification.setType(TYPE_STOCK_MINIMO);
                    notification.setSeverity(totalStock == 0 ? SEVERITY_DANGER : SEVERITY_WARN);
                    notification.setTitle(totalStock == 0 ? "Stock agotado" : "Stock mínimo alcanzado");
                    notification.setMessage("El producto " + product.getName() + " tiene " + totalStock
                            + " u. (mínimo: " + product.getStockMinimum() + ").");
                    notification.setRead(false);
                    notification.setProduct(product);
                    notification.setReferenceDate(hoy);
                    notification.setCreatedAt(now);
                    repositoryNotification.save(notification);
                }
            }
        }
    }

    private void saveLotNotificationIfAbsent(
            String type,
            String severity,
            String title,
            String message,
            EntityLot lot,
            LocalDate hoy,
            Date now) {
        boolean exists = repositoryNotification.existsByTypeAndLot_IdLotAndReferenceDate(
                type,
                lot.getIdLot(),
                hoy);
        if (exists) {
            return;
        }

        EntityNotification notification = new EntityNotification();
        notification.setIdNotification(UUID.randomUUID().toString());
        notification.setType(type);
        notification.setSeverity(severity);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRead(false);
        notification.setLot(lot);
        notification.setProduct(lot.getProduct());
        notification.setReferenceDate(hoy);
        notification.setCreatedAt(now);
        repositoryNotification.save(notification);
    }

    private Map<String, Object> toMap(EntityNotification n) {
        Map<String, Object> data = new HashMap<>();
        data.put("idNotification", n.getIdNotification());
        data.put("type", n.getType());
        data.put("severity", n.getSeverity());
        data.put("title", n.getTitle());
        data.put("message", n.getMessage());
        data.put("isRead", n.isRead());
        data.put("referenceDate", n.getReferenceDate() != null ? n.getReferenceDate().toString() : "");
        data.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : "");
        data.put("readAt", n.getReadAt() != null ? n.getReadAt().toString() : "");
        data.put("idLot", n.getLot() != null ? n.getLot().getIdLot() : "");
        data.put("lotCode", n.getLot() != null ? n.getLot().getCode() : BusinessUtils.DEFAULT_VALUE);
        data.put("expirationDate",
                n.getLot() != null && n.getLot().getExpirationDate() != null
                        ? n.getLot().getExpirationDate().toString()
                        : "");
        data.put("idProduct", n.getProduct() != null ? n.getProduct().getIdProduct() : "");
        data.put("productName", n.getProduct() != null ? n.getProduct().getName() : BusinessUtils.DEFAULT_VALUE);
        return data;
    }

    private Map<String, Integer> buildStockByProduct(List<EntityLot> lots) {
        Map<String, Integer> stockMap = new HashMap<>();
        for (EntityLot lot : lots) {
            if (lot.getProduct() != null && lot.getProduct().getIdProduct() != null) {
                int stock = lot.getCurrentStock() != null ? lot.getCurrentStock() : 0;
                stockMap.merge(lot.getProduct().getIdProduct(), stock, Integer::sum);
            }
        }
        return stockMap;
    }

    private boolean isActiveProduct(EntityProduct product) {
        return product != null && !"inactivo".equalsIgnoreCase(product.getStatus());
    }

    private boolean matchesDateRange(EntityNotification n, LocalDate dateFrom, LocalDate dateTo) {
        if (dateFrom == null && dateTo == null) {
            return true;
        }
        LocalDate target = n.getReferenceDate();
        if (target == null && n.getCreatedAt() != null) {
            target = BusinessUtils.toLimaLocalDate(n.getCreatedAt());
        }
        if (target == null) {
            return false;
        }
        if (dateFrom != null && target.isBefore(dateFrom)) {
            return false;
        }
        return dateTo == null || !target.isAfter(dateTo);
    }

    private boolean matchesQuery(EntityNotification n, String query) {
        String title = n.getTitle() != null ? n.getTitle().toLowerCase(Locale.ROOT) : "";
        String message = n.getMessage() != null ? n.getMessage().toLowerCase(Locale.ROOT) : "";
        String lotCode = n.getLot() != null && n.getLot().getCode() != null
                ? n.getLot().getCode().toLowerCase(Locale.ROOT)
                : "";
        String productName = n.getProduct() != null && n.getProduct().getName() != null
                ? n.getProduct().getName().toLowerCase(Locale.ROOT)
                : "";
        return title.contains(query) || message.contains(query) || lotCode.contains(query) || productName.contains(query);
    }

    private String safeTrim(String value) {
        return value != null ? value.trim() : "";
    }
}
