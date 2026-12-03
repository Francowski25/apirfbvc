package com.epiis.apirfbvc.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestLotQuickFilter {
    private String filterType;
    private Integer daysWindow;
    private String idProduct;
    private String idSupplier;
    private String query;
}
