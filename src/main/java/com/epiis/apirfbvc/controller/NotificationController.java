package com.epiis.apirfbvc.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.epiis.apirfbvc.business.BusinessNotification;
import com.epiis.apirfbvc.dto.request.RequestNotificationFilter;
import com.epiis.apirfbvc.dto.request.RequestNotificationMarkRead;
import com.epiis.apirfbvc.dto.response.ResponseNotificationAction;
import com.epiis.apirfbvc.dto.response.ResponseNotificationGetAll;
import com.epiis.apirfbvc.dto.response.ResponseNotificationSummary;

@RestController
@RequestMapping(path = "notification")
public class NotificationController {

    private final BusinessNotification businessNotification;

    public NotificationController(BusinessNotification businessNotification) {
        this.businessNotification = businessNotification;
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping(path = "login-summary")
    public ResponseEntity<ResponseNotificationSummary> getLoginSummary() {
        try {
            return ResponseEntity.ok(businessNotification.getLoginSummary());
        } catch (Exception e) {
            ResponseNotificationSummary response = new ResponseNotificationSummary();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping(path = "getall", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseNotificationGetAll> getAll(
            @RequestBody(required = false) RequestNotificationFilter request) {
        try {
            ResponseNotificationGetAll response = businessNotification.getAll(request);
            if ("error".equals(response.getType())) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
            }
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            ResponseNotificationGetAll response = new ResponseNotificationGetAll();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PutMapping(path = "mark-read", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ResponseNotificationAction> markRead(@RequestBody RequestNotificationMarkRead request) {
        try {
            ResponseNotificationAction response = businessNotification.markRead(request);
            if ("error".equals(response.getType())) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
            }
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            ResponseNotificationAction response = new ResponseNotificationAction();
            response.exception();
            response.listMessage.add("Ocurrió un error al procesar la solicitud.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }
}
