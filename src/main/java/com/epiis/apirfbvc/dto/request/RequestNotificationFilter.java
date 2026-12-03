package com.epiis.apirfbvc.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestNotificationFilter {
    private String type;
    private String severity;
    private Boolean isRead;
    private String dateFrom;
    private String dateTo;
    private String query;
}
