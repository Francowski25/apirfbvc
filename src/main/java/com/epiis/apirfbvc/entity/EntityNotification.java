package com.epiis.apirfbvc.entity;

import java.time.LocalDate;
import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tnotification")
@Getter
@Setter
public class EntityNotification {

    @Id
    @Column(name = "idNotification")
    private String idNotification;

    @Column(name = "type")
    private String type;

    @Column(name = "severity")
    private String severity;

    @Column(name = "title")
    private String title;

    @Column(name = "message")
    private String message;

    @Column(name = "isRead")
    private boolean isRead;

    @Column(name = "referenceDate")
    private LocalDate referenceDate;

    @Column(name = "createdAt")
    private Date createdAt;

    @Column(name = "readAt")
    private Date readAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "idLot")
    private EntityLot lot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "idProduct")
    private EntityProduct product;
}
