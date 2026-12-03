package com.epiis.apirfbvc.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.epiis.apirfbvc.business.BusinessLot;
import com.epiis.apirfbvc.dto.request.RequestLotQuickFilter;
import com.epiis.apirfbvc.dto.request.RequestLotUpdate;
import com.epiis.apirfbvc.dto.response.ResponseLotAlertSummary;
import com.epiis.apirfbvc.dto.response.ResponseLotGetAll;
import com.epiis.apirfbvc.dto.response.ResponseLotUpdate;

import jakarta.validation.Valid;

@RestController
@RequestMapping(path = "lot")
public class LotController {
    private final BusinessLot businessLot;

    public LotController(BusinessLot businessLot) {
        this.businessLot = businessLot;
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping(path = "getall")
    public ResponseEntity<ResponseLotGetAll> getAll() {
        try {
            return ResponseEntity.ok(businessLot.getAll());
        } catch (Exception e) {
            ResponseLotGetAll response = new ResponseLotGetAll();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @GetMapping(path = "byProduct/{idProduct}")
    public ResponseEntity<ResponseLotGetAll> getByProduct(@PathVariable String idProduct) {
        try {
            return ResponseEntity.ok(businessLot.getByProduct(idProduct));
        } catch (Exception e) {
            ResponseLotGetAll response = new ResponseLotGetAll();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PutMapping(path = "update", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseLotUpdate> update(
            @Valid @RequestBody RequestLotUpdate request,
            BindingResult bindingResult) {
        try {
            ResponseLotUpdate response;

            if (bindingResult.hasErrors()) {
                response = new ResponseLotUpdate();
                bindingResult.getAllErrors()
                        .forEach(error -> response.listMessage.add(error.getDefaultMessage()));
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
            }

            response = businessLot.update(request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            ResponseLotUpdate response = new ResponseLotUpdate();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping(path = "quick-search", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseLotGetAll> quickSearch(@RequestBody(required = false) RequestLotQuickFilter request) {
        try {
            ResponseLotGetAll response = businessLot.quickSearch(request);
            if ("error".equals(response.getType())) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
            }
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            ResponseLotGetAll response = new ResponseLotGetAll();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping(path = "alerts/summary")
    public ResponseEntity<ResponseLotAlertSummary> getAlertsSummary() {
        try {
            return ResponseEntity.ok(businessLot.getAlertsSummary());
        } catch (Exception e) {
            ResponseLotAlertSummary response = new ResponseLotAlertSummary();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }
}
