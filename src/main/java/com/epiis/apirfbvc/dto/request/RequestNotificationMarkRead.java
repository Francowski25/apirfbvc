package com.epiis.apirfbvc.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequestNotificationMarkRead {
    private String idNotification;
    private boolean markAll;
}
