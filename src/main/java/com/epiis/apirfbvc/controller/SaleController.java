package com.epiis.apirfbvc.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.epiis.apirfbvc.repository.RepositoryUser;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.epiis.apirfbvc.business.BusinessSale;
import com.epiis.apirfbvc.dto.request.RequestSaleSave;
import com.epiis.apirfbvc.dto.response.ResponseSaleGetAll;
import com.epiis.apirfbvc.dto.response.ResponseSaleKpi;
import com.epiis.apirfbvc.dto.response.ResponseSaleRecent;
import com.epiis.apirfbvc.dto.response.ResponseSaleReport;
import com.epiis.apirfbvc.dto.response.ResponseSaleSave;
import com.epiis.apirfbvc.dto.response.ResponseSaleTopProducts;
import com.epiis.apirfbvc.dto.response.ResponseSaleWeek;

@RestController
@RequestMapping(path = "sale")
public class SaleController {

    private static final Logger LOGGER = LoggerFactory.getLogger(SaleController.class);
    private final BusinessSale businessSale;
    private final RepositoryUser repositoryUser;

    public SaleController(BusinessSale businessSale, RepositoryUser repositoryUser) {
        this.businessSale = businessSale;
        this.repositoryUser = repositoryUser;
    }

    private static boolean isAdministrator(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
    }

    @GetMapping("page")
    public ResponseEntity<BusinessSale.SalePage> page(Authentication auth,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size,
            @RequestParam(required = false) java.time.LocalDate from, @RequestParam(required = false) java.time.LocalDate to,
            @RequestParam(defaultValue = "") String paymentMethod, @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String status) {
        if (q.length() > 120 || page < 0 || size < 1 || size > 100 || (from != null && to != null && from.isAfter(to))) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(businessSale.page(isAdministrator(auth) ? null : auth.getName(),
                page, size, from, to, paymentMethod, q, status));
    }

    @GetMapping("{id}/receipt")
    public ResponseEntity<java.util.Map<String, Object>> receipt(@PathVariable String id, Authentication auth) {
        return ResponseEntity.of(businessSale.receipt(id, isAdministrator(auth) ? null : auth.getName()));
    }

    @GetMapping(path = "getall")
    public ResponseEntity<ResponseSaleGetAll> getAll(Authentication authentication) {
        try {
            if (isAdministrator(authentication)) {
                return ResponseEntity.ok(businessSale.getAll(null));
            }
            return repositoryUser.findByEmail(authentication.getName())
                    .map(user -> ResponseEntity.ok(businessSale.getAll(user.getIdUser())))
                    .orElseGet(() -> ResponseEntity.status(HttpStatus.FORBIDDEN).build());
        } catch (Exception e) {
            ResponseSaleGetAll response = new ResponseSaleGetAll();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PostMapping(path = "save")
    public ResponseEntity<ResponseSaleSave> save(@jakarta.validation.Valid @RequestBody RequestSaleSave request, Principal principal) {
        try {
            var actor = repositoryUser.findByEmail(principal.getName())
                    .filter(user -> "activo".equalsIgnoreCase(user.getStatus()));
            if (actor.isEmpty()) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            request.setIdUser(actor.get().getIdUser());
            ResponseSaleSave response = businessSale.save(request);
            return ResponseEntity.status(response.httpStatus(HttpStatus.CREATED)).body(response);
        } catch (Exception e) {
            LOGGER.error("Fallo al registrar una venta ({})", e.getClass().getSimpleName());
            ResponseSaleSave response = new ResponseSaleSave();
            response.exception();
            response.listMessage.add("No se pudo registrar la venta.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @GetMapping(path = "kpi")
    public ResponseEntity<ResponseSaleKpi> getKpi() {
        try {
            return ResponseEntity.ok(businessSale.getKpi());
        } catch (Exception e) {
            ResponseSaleKpi response = new ResponseSaleKpi();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @GetMapping(path = "week")
    public ResponseEntity<ResponseSaleWeek> getSalesWeek() {
        try {
            return ResponseEntity.ok(businessSale.getSalesWeek());
        } catch (Exception e) {
            ResponseSaleWeek response = new ResponseSaleWeek();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @GetMapping(path = "top-products")
    public ResponseEntity<ResponseSaleTopProducts> getTopProducts(@RequestParam(defaultValue = "5") int limit) {
        try {
            return ResponseEntity.ok(businessSale.getTopProducts(limit));
        } catch (Exception e) {
            ResponseSaleTopProducts response = new ResponseSaleTopProducts();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @GetMapping(path = "recent")
    public ResponseEntity<ResponseSaleRecent> getRecent(@RequestParam(defaultValue = "4") int limit) {
        try {
            return ResponseEntity.ok(businessSale.getRecent(limit));
        } catch (Exception e) {
            ResponseSaleRecent response = new ResponseSaleRecent();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @GetMapping(path = "report/{from}/{to}")
    public ResponseEntity<ResponseSaleReport> getReport(
            @PathVariable String from,
            @PathVariable String to) {
        try {
            return ResponseEntity.ok(businessSale.getReport(from, to));
        } catch (Exception e) {
            ResponseSaleReport response = new ResponseSaleReport();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @GetMapping(path = "report/by-user/{from}/{to}")
    public ResponseEntity<ResponseSaleReport> getReportByUser(
            @PathVariable String from,
            @PathVariable String to) {
        try {
            return ResponseEntity.ok(businessSale.getReportByUser(from, to));
        } catch (Exception e) {
            ResponseSaleReport response = new ResponseSaleReport();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @GetMapping(path = "report/by-product/{from}/{to}")
    public ResponseEntity<ResponseSaleReport> getReportByProduct(
            @PathVariable String from,
            @PathVariable String to) {
        try {
            return ResponseEntity.ok(businessSale.getReportByProduct(from, to));
        } catch (Exception e) {
            ResponseSaleReport response = new ResponseSaleReport();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }
}