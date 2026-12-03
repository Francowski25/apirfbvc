package com.epiis.apirfbvc.dto.response;

import java.util.Map;

import com.epiis.apirfbvc.generic.ResponseGeneric;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResponseLotUpdate extends ResponseGeneric {
    private Map<String, Object> lot;
}
