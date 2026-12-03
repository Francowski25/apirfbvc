package com.epiis.apirfbvc.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestLotUpdate {

    @NotBlank(message = "El idLot es obligatorio.")
    private String idLot;

    @NotBlank(message = "El código del lote es obligatorio.")
    @Size(max = 30, message = "El código del lote no debe superar los 30 caracteres.")
    private String code;

    @NotBlank(message = "La fecha de vencimiento es obligatoria.")
    private String expirationDate;

    @NotNull(message = "El precio de compra es obligatorio.")
    @DecimalMin(value = "0.00", message = "El precio de compra no puede ser negativo.")
    private BigDecimal purchasePrice;

    private String idSupplier;
}
