package com.epiis.apirfbvc.dto.request;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestMovementCreate {
	@NotBlank(message = "El type es obligatorio.")
	private String type;

	@Size(max = 255)
	private String observation;

	private String idUser;

	@NotEmpty(message = "Debe incluir al menos un producto en el movimiento.")
	private List<@NotNull @Valid RequestMovementDetailItem> details;
}