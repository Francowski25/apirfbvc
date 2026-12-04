package com.epiis.apirfbvc.dto.request;

import java.util.List;
import java.math.BigDecimal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestSaleSave {

    private String idCustomer;
    private String idUser;
    @NotBlank
    private String paymentMethod;
    @PositiveOrZero @Digits(integer = 10, fraction = 2)
    private BigDecimal discount;

    @NotEmpty
    private List<@NotNull @Valid SaleItem> items;

    @Getter
    @Setter
    public static class SaleItem {
        @NotBlank
        private String idProduct;
        @NotBlank
        private String idLot;
        @Positive
        private int quantity;
        @NotNull @Positive @Digits(integer = 10, fraction = 2)
        private BigDecimal unitPrice;
    }
}