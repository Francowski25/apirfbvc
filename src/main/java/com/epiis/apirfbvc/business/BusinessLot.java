package com.epiis.apirfbvc.business;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

@Service
public class BusinessLot {

    private static final int DEFAULT_EXPIRING_DAYS = 30;
    private static final String FILTER_ALL = "ALL";
    private static final String FILTER_EXPIRING = "EXPIRING";
    private static final String FILTER_EXPIRED = "EXPIRED";
    private static final String FILTER_LOW_STOCK = "LOW_STOCK";
    private static final String FILTER_OUT_OF_STOCK = "OUT_OF_STOCK";
    private static final String FILTER_VALID = "VALID";
    private static final Set<String> VALID_FILTERS = Set.of(
            FILTER_ALL, FILTER_EXPIRING, FILTER_EXPIRED, FILTER_LOW_STOCK, FILTER_OUT_OF_STOCK, FILTER_VALID);

    private static final String DEFAULT_VALUE = "—";
    private static final String KEY_ID_LOT = "idLot";
    private static final String KEY_CODE = "code";
    private static final String KEY_EXPIRATION_DATE = "expirationDate";
    private static final String KEY_PURCHASE_PRICE = "purchasePrice";
    private static final String KEY_CURRENT_STOCK = "currentStock";

    private final RepositoryLot repositoryLot;
    private final RepositorySupplier repositorySupplier;

    public BusinessLot(RepositoryLot repositoryLot, RepositorySupplier repositorySupplier) {
        this.repositoryLot = repositoryLot;
        this.repositorySupplier = repositorySupplier;
    }

    public ResponseLotGetAll getAll() {
        ResponseLotGetAll response = new ResponseLotGetAll();

        List<EntityLot> list = repositoryLot.findAll();

        if (list.isEmpty()) {
            response.warning();
            response.listMessage.add("No se encontraron lotes registrados en el sistema.");
            return response;
        }

        LocalDate hoy = BusinessUtils.todayLima();
        Map<String, Integer> stockByProduct = buildStockByProduct(list);

        List<Map<String, Object>> items = list.stream()
                .map(lot -> toMap(lot, stockByProduct, hoy, DEFAULT_EXPIRING_DAYS))
                .toList();

        response.setListLots(items);
        response.success();
        return response;
    }

    @Transactional
    public ResponseLotUpdate update(RequestLotUpdate request) {
        ResponseLotUpdate response = new ResponseLotUpdate();

        if (request == null || BusinessUtils.isBlank(request.getIdLot())) {
            response.error();
            response.listMessage.add("El idLot es obligatorio.");
            return response;
        }

        Optional<EntityLot> optLot = repositoryLot.lockById(request.getIdLot().trim());
        if (optLot.isEmpty()) {
            response.error();
            response.listMessage.add("No se encontró el lote con el ID proporcionado.");
            return response;
        }

        EntityLot lot = optLot.get();
        String cleanCode = request.getCode() != null ? request.getCode().trim() : "";

        if (BusinessUtils.isBlank(cleanCode)) {
            response.error();
            response.listMessage.add("El código del lote es obligatorio.");
            return response;
        }

        if (cleanCode.length() > 30) {
            response.error();
            response.listMessage.add("El código del lote no debe superar los 30 caracteres.");
            return response;
        }

        if (repositoryLot.existsByCodeAndIdLotNot(cleanCode, lot.getIdLot())) {
            response.warning();
            response.listMessage.add("Ya existe otro lote registrado con el código '" + cleanCode + "'.");
            return response;
        }

        LocalDate parsedExpiration;
        try {
            parsedExpiration = BusinessUtils.parseStrictLocalDate(request.getExpirationDate());
        } catch (DateTimeParseException | IllegalArgumentException e) {
            response.error();
            response.listMessage.add("La fecha de vencimiento no es válida. Use el formato yyyy-MM-dd.");
            return response;
        }

        if (request.getPurchasePrice() == null || request.getPurchasePrice().compareTo(BigDecimal.ZERO) < 0) {
            response.error();
            response.listMessage.add("El precio de compra debe ser mayor o igual a cero.");
            return response;
        }

        EntitySupplier supplier = null;
        if (BusinessUtils.isNotBlank(request.getIdSupplier())) {
            Optional<EntitySupplier> optSupplier = repositorySupplier.findById(request.getIdSupplier().trim());
            if (optSupplier.isEmpty()) {
                response.error();
                response.listMessage.add("El proveedor seleccionado no existe.");
                return response;
            }
            supplier = optSupplier.get();
        }

        // currentStock NO se modifica aqui: todo cambio de stock pasa por BusinessMovement.
        lot.setCode(cleanCode);
        lot.setExpirationDate(parsedExpiration);
        lot.setPurchasePrice(request.getPurchasePrice());
        lot.setSupplier(supplier);
        lot.setUpdatedAt(new java.sql.Date(new Date().getTime()));

        EntityLot saved = repositoryLot.save(lot);

        LocalDate hoy = BusinessUtils.todayLima();
        Map<String, Integer> stockByProduct = buildStockByProductForLot(saved);
        response.setLot(toMap(saved, stockByProduct, hoy, DEFAULT_EXPIRING_DAYS));
        response.success();

        if (parsedExpiration.isBefore(hoy)) {
            response.listMessage.add("Lote actualizado correctamente. Atención: la fecha de vencimiento registrada se encuentra vencida.");
        } else {
            response.listMessage.add("Lote actualizado correctamente.");
        }

        return response;
    }

    public ResponseLotGetAll quickSearch(RequestLotQuickFilter request) {
        ResponseLotGetAll response = new ResponseLotGetAll();
        RequestLotQuickFilter safeRequest = request != null ? request : new RequestLotQuickFilter();

        String filterType = BusinessUtils.isBlank(safeRequest.getFilterType())
                ? FILTER_ALL
                : safeRequest.getFilterType().trim().toUpperCase(Locale.ROOT);

        if (!VALID_FILTERS.contains(filterType)) {
            response.error();
            response.listMessage.add("Tipo de consulta rápida no válido.");
            return response;
        }

        int daysWindow = safeRequest.getDaysWindow() != null
                ? safeRequest.getDaysWindow()
                : DEFAULT_EXPIRING_DAYS;

        if (daysWindow <= 0) {
            response.error();
            response.listMessage.add("La ventana de días debe ser mayor a cero.");
            return response;
        }

        LocalDate hoy = BusinessUtils.todayLima();
        LocalDate limite = hoy.plusDays(daysWindow);

        List<EntityLot> allLots = repositoryLot.findAll();
        Map<String, Integer> stockByProduct = buildStockByProduct(allLots);

        String idProduct = safeTrim(safeRequest.getIdProduct());
        String idSupplier = safeTrim(safeRequest.getIdSupplier());
        String query = safeTrim(safeRequest.getQuery()).toLowerCase(Locale.ROOT);

        List<Map<String, Object>> items = allLots.stream()
                .filter(lot -> matchesQuickFilter(lot, filterType, hoy, limite, stockByProduct))
                .filter(lot -> idProduct.isEmpty()
                        || (lot.getProduct() != null && idProduct.equals(lot.getProduct().getIdProduct())))
                .filter(lot -> idSupplier.isEmpty()
                        || (lot.getSupplier() != null && idSupplier.equals(lot.getSupplier().getIdSupplier())))
                .filter(lot -> query.isEmpty() || matchesQuery(lot, query))
                .sorted(Comparator
                        .comparing(EntityLot::getExpirationDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(EntityLot::getCode, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(lot -> toMap(lot, stockByProduct, hoy, daysWindow))
                .toList();

        response.setListLots(items);
        response.success();
        return response;
    }

    public ResponseLotAlertSummary getAlertsSummary() {
        ResponseLotAlertSummary response = new ResponseLotAlertSummary();

        LocalDate hoy = BusinessUtils.todayLima();
        LocalDate limite = hoy.plusDays(DEFAULT_EXPIRING_DAYS);

        List<EntityLot> allLots = repositoryLot.findAll();
        Map<String, Integer> stockByProduct = buildStockByProduct(allLots);

        long porVencer = 0;
        long vencidos = 0;
        long agotados = 0;
        long lotesStockMinimo = 0;
        Set<String> productosStockMinimo = new HashSet<>();

        for (EntityLot lot : allLots) {
            LocalDate exp = lot.getExpirationDate();
            if (exp != null) {
                if (exp.isBefore(hoy)) {
                    vencidos++;
                } else if (!exp.isAfter(limite)) {
                    porVencer++;
                }
            }
            if (safeStock(lot) == 0) {
                agotados++;
            }
            if (isProductLowStock(lot, stockByProduct)) {
                lotesStockMinimo++;
                productosStockMinimo.add(lot.getProduct().getIdProduct());
            }
        }

        Map<String, Object> resumen = new HashMap<>();
        resumen.put("evaluationDate", hoy.toString());
        resumen.put("porVencer", porVencer);
        resumen.put("vencidos", vencidos);
        resumen.put("agotados", agotados);
        resumen.put("lotesStockMinimo", lotesStockMinimo);
        resumen.put("productosStockMinimo", productosStockMinimo.size());

        List<Map<String, Object>> alerts = allLots.stream()
                .filter(lot -> {
                    LocalDate exp = lot.getExpirationDate();
                    boolean expAlert = exp != null && !exp.isAfter(limite);
                    return expAlert || safeStock(lot) == 0 || isProductLowStock(lot, stockByProduct);
                })
                .sorted(Comparator
                        .comparing(EntityLot::getExpirationDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(EntityLot::getCode, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(lot -> toMap(lot, stockByProduct, hoy, DEFAULT_EXPIRING_DAYS))
                .toList();

        response.setResumen(resumen);
        response.setListAlerts(alerts);
        response.success();
        return response;
    }

    private Map<String, Object> toMap(
            EntityLot lot,
            Map<String, Integer> stockByProduct,
            LocalDate hoy,
            int daysWindow) {
        Map<String, Object> data = new HashMap<>();

        EntityProduct product = lot.getProduct();
        EntitySupplier supplier = lot.getSupplier();
        String idProduct = product != null ? product.getIdProduct() : "";
        int productTotalStock = !idProduct.isEmpty() ? stockByProduct.getOrDefault(idProduct, 0) : safeStock(lot);
        int stockMinimum = product != null ? product.getStockMinimum() : 0;
        boolean isLowStock = product != null && productTotalStock <= stockMinimum;
        Long daysToExpire = lot.getExpirationDate() != null
                ? ChronoUnit.DAYS.between(hoy, lot.getExpirationDate())
                : null;

        data.put(KEY_ID_LOT, lot.getIdLot());
        data.put(KEY_CODE, lot.getCode());
        data.put(KEY_EXPIRATION_DATE, lot.getExpirationDate() != null
                ? lot.getExpirationDate().toString()
                : "");
        data.put(KEY_PURCHASE_PRICE, lot.getPurchasePrice() != null
                ? lot.getPurchasePrice().toString()
                : "0");
        data.put(KEY_CURRENT_STOCK, safeStock(lot));
        data.put("createdAt", lot.getCreatedAt() != null
                ? lot.getCreatedAt().toString()
                : "");
        data.put("updatedAt", lot.getUpdatedAt() != null
                ? lot.getUpdatedAt().toString()
                : "");

        data.put("idProduct", idProduct);
        data.put("productName", product != null ? product.getName() : DEFAULT_VALUE);
        data.put("stockMinimum", stockMinimum);
        data.put("productTotalStock", productTotalStock);
        data.put("isLowStock", isLowStock);

        data.put("idSupplier", supplier != null ? supplier.getIdSupplier() : "");
        data.put("supplierName", supplier != null ? supplier.getName() : DEFAULT_VALUE);

        data.put("daysToExpire", daysToExpire);
        data.put("expirationStatus", calcularEstadoVencimiento(lot.getExpirationDate(), hoy, daysWindow));

        return data;
    }

    private String calcularEstadoVencimiento(LocalDate expirationDate, LocalDate hoy, int daysWindow) {
        if (expirationDate == null) {
            return "Sin fecha";
        }

        LocalDate limite = hoy.plusDays(daysWindow);

        if (expirationDate.isBefore(hoy)) {
            return "Vencido";
        } else if (!expirationDate.isAfter(limite)) {
            return "Por vencer";
        } else {
            return "Vigente";
        }
    }

    private Map<String, Integer> buildStockByProduct(List<EntityLot> lots) {
        Map<String, Integer> stockMap = new HashMap<>();
        for (EntityLot lot : lots) {
            if (lot.getProduct() != null && lot.getProduct().getIdProduct() != null) {
                stockMap.merge(lot.getProduct().getIdProduct(), safeStock(lot), Integer::sum);
            }
        }
        return stockMap;
    }

    private Map<String, Integer> buildStockByProductForLot(EntityLot lot) {
        if (lot.getProduct() == null || lot.getProduct().getIdProduct() == null) {
            return Map.of();
        }
        String idProduct = lot.getProduct().getIdProduct();
        List<EntityLot> productLots = repositoryLot.findByProduct_IdProduct(idProduct);
        if (productLots.isEmpty()) {
            return Map.of(idProduct, safeStock(lot));
        }
        return buildStockByProduct(productLots);
    }

    private boolean matchesQuickFilter(
            EntityLot lot,
            String filterType,
            LocalDate hoy,
            LocalDate limite,
            Map<String, Integer> stockByProduct) {
        LocalDate exp = lot.getExpirationDate();
        return switch (filterType) {
            case FILTER_EXPIRING -> exp != null && !exp.isBefore(hoy) && !exp.isAfter(limite);
            case FILTER_EXPIRED -> exp != null && exp.isBefore(hoy);
            case FILTER_LOW_STOCK -> isProductLowStock(lot, stockByProduct);
            case FILTER_OUT_OF_STOCK -> safeStock(lot) == 0;
            case FILTER_VALID -> exp != null && exp.isAfter(limite);
            default -> true;
        };
    }

    private boolean isProductLowStock(EntityLot lot, Map<String, Integer> stockByProduct) {
        if (lot.getProduct() == null || lot.getProduct().getIdProduct() == null) {
            return false;
        }
        int totalStock = stockByProduct.getOrDefault(lot.getProduct().getIdProduct(), 0);
        return totalStock <= lot.getProduct().getStockMinimum();
    }

    private boolean matchesQuery(EntityLot lot, String query) {
        String code = lot.getCode() != null ? lot.getCode().toLowerCase(Locale.ROOT) : "";
        String productName = lot.getProduct() != null && lot.getProduct().getName() != null
                ? lot.getProduct().getName().toLowerCase(Locale.ROOT)
                : "";
        String supplierName = lot.getSupplier() != null && lot.getSupplier().getName() != null
                ? lot.getSupplier().getName().toLowerCase(Locale.ROOT)
                : "";
        return code.contains(query) || productName.contains(query) || supplierName.contains(query);
    }

    private int safeStock(EntityLot lot) {
        return lot.getCurrentStock() != null ? lot.getCurrentStock() : 0;
    }

    private String safeTrim(String value) {
        return value != null ? value.trim() : "";
    }

    public ResponseLotGetAll getByProduct(String idProduct) {
        ResponseLotGetAll response = new ResponseLotGetAll();

        List<EntityLot> lots = repositoryLot.findByProduct_IdProduct(idProduct);

        if (lots.isEmpty()) {
            response.warning();
            response.listMessage.add("El producto no tiene ningún lote registrado.");
            return response;
        }

        List<Map<String, Object>> items = lots.stream()
                .filter(l -> safeStock(l) > 0)
                .map(l -> {
                    Map<String, Object> data = new HashMap<>();
                    data.put(KEY_ID_LOT, l.getIdLot());
                    data.put(KEY_CODE, l.getCode());
                    data.put(KEY_CURRENT_STOCK, safeStock(l));
                    data.put(KEY_EXPIRATION_DATE, l.getExpirationDate() != null
                            ? l.getExpirationDate().toString()
                            : "");
                    data.put(KEY_PURCHASE_PRICE, l.getPurchasePrice() != null
                            ? l.getPurchasePrice().toString()
                            : "0");
                    return data;
                })
                .toList();

        if (items.isEmpty()) {
            response.warning();
            response.listMessage.add("El producto tiene lotes registrados, pero todos están agotados (stock 0).");
            return response;
        }

        response.setListLots(items);
        response.success();
        return response;
    }
}
