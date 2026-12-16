package com.erp.account.modules.einvoice.enums;

public enum IrpAuthorizationStatus {
    NOT_STARTED,
    OTP_SENT,
    OTP_VERIFIED,
    CREDENTIALS_SET,
    AUTHORIZED,
    EXPIRED,
    REVOKED,
    FAILED
}
