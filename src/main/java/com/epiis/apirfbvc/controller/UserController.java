package com.epiis.apirfbvc.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.epiis.apirfbvc.business.BusinessUser;
import com.epiis.apirfbvc.dto.request.RequestUserInsert;
import com.epiis.apirfbvc.dto.request.RequestUserUpdatePassword;
import com.epiis.apirfbvc.dto.request.RequestUserUpdateProfile;
import com.epiis.apirfbvc.dto.response.ResponseUserDashboardKpi;
import com.epiis.apirfbvc.dto.response.ResponseUserGetAll;
import com.epiis.apirfbvc.dto.response.ResponseUserInsert;
import jakarta.validation.Valid;

@RestController
@RequestMapping(path = "users")
public class UserController {
	private final BusinessUser businessUser;

	public UserController(
			BusinessUser businessUser) {
		this.businessUser = businessUser;
	}

	@PostMapping(path = "insert", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ResponseUserInsert> actionInsert(@Valid @ModelAttribute RequestUserInsert request,
			BindingResult bindingResult) {
		try {
			ResponseUserInsert response;

			if (bindingResult.hasErrors()) {
				response = new ResponseUserInsert();

				bindingResult.getAllErrors()
						.forEach(error -> response.listMessage.add(error.getDefaultMessage()));

				return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
			}

			response = businessUser.insert(request);

			return ResponseEntity.status(HttpStatus.CREATED).body(response);
		} catch (Exception e) {
			ResponseUserInsert response = new ResponseUserInsert();
			response.exception();
			response.listMessage.add("Ocurrió un error al procesar la solicitud.");
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
		}
	}

	@GetMapping(path = "getall")
	public ResponseEntity<ResponseUserGetAll> listUsers() {
		return ResponseEntity.ok(businessUser.getAll());
	}

	@PutMapping(path = "status/{id}/{newStatus}")
	public ResponseEntity<ResponseUserInsert> updateStatus(@PathVariable String id, @PathVariable String newStatus) {
		try {
			return ResponseEntity.ok(businessUser.updateUserStatus(id, newStatus));
		} catch (Exception e) {
			ResponseUserInsert response = new ResponseUserInsert();
			response.exception();
			response.listMessage.add("Ocurrió un error al procesar la solicitud.");
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
		}
	}

	@GetMapping(path = "dashboard/kpi/{idUser}")
	public ResponseEntity<ResponseUserDashboardKpi> getDashboardKpi(
			@PathVariable String idUser, Principal principal) {
		if (!businessUser.isCurrentUser(principal.getName(), idUser)) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
		}

		return ResponseEntity.ok(
				businessUser.getDashboardKpi(idUser));
	}

	@PutMapping(path = "updateProfile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ResponseUserGetAll> actionUpdateProfile(
			@Valid @ModelAttribute RequestUserUpdateProfile request, BindingResult bindingResult, Principal principal) {
		try {
			ResponseUserGetAll response;

			if (bindingResult.hasErrors()) {
				response = new ResponseUserGetAll();
				bindingResult.getAllErrors()
						.forEach(error -> response.listMessage.add(error.getDefaultMessage()));
				return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
			}

			if (!businessUser.isCurrentUser(principal.getName(), request.getIdUser())) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
			}
			response = businessUser.updateProfile(request);
			return ResponseEntity.status(response.httpStatus(HttpStatus.OK)).body(response);
		} catch (Exception e) {
			ResponseUserGetAll response = new ResponseUserGetAll();
			response.exception();
			response.listMessage.add("Ocurrió un error al procesar la solicitud.");
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
		}
	}

	@PutMapping(path = "updatePassword", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ResponseUserGetAll> actionUpdatePassword(
			@Valid @ModelAttribute RequestUserUpdatePassword request, BindingResult bindingResult, Principal principal) {
		try {
			ResponseUserGetAll response;

			if (bindingResult.hasErrors()) {
				response = new ResponseUserGetAll();
				bindingResult.getAllErrors()
						.forEach(error -> response.listMessage.add(error.getDefaultMessage()));
				return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
			}

			if (!businessUser.isCurrentUser(principal.getName(), request.getIdUser())) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
			}
			response = businessUser.updatePassword(request);
			return ResponseEntity.status(response.httpStatus(HttpStatus.OK)).body(response);
		} catch (Exception e) {
			ResponseUserGetAll response = new ResponseUserGetAll();
			response.exception();
			response.listMessage.add("Ocurrió un error al procesar la solicitud.");
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
		}
	}
}