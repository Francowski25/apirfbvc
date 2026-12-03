package com.epiis.apirfbvc.dto.response;

import com.epiis.apirfbvc.generic.ResponseGeneric;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseSaleSave extends ResponseGeneric {
    private String idSale;
    private String saleNumber;
}