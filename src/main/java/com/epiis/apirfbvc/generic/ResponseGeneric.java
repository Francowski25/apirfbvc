package com.epiis.apirfbvc.generic;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;

public abstract class ResponseGeneric {
	private String type;
	public final List<String> listMessage;
	
	protected ResponseGeneric() {
		this.type = "error";
		this.listMessage = new ArrayList<>();
	}
	
	public String getType() {
		return this.type;
	}
	
	public HttpStatus httpStatus(HttpStatus successStatus) {
		return switch (type) {
			case "success" -> successStatus;
			case "warning", "conflict" -> HttpStatus.CONFLICT;
			case "exception" -> HttpStatus.INTERNAL_SERVER_ERROR;
			default -> HttpStatus.BAD_REQUEST;
		};
	}

	public void success() {
		this.type = "success";
	}
	
	public void warning() {
		this.type = "warning";
	}
	
	public void error() {
		this.type = "error";
	}
	
	public void conflict(String message) {
		this.type = "conflict";
		this.listMessage.add(message);
	}

	public void exception() {
		this.type = "exception";
	}
}