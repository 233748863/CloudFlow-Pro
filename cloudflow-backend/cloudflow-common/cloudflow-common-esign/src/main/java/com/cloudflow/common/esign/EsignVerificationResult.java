package com.cloudflow.common.esign;

import lombok.Data;

import java.io.Serializable;

/**
 * 电子签文档完整性验真结果。
 */
@Data
public class EsignVerificationResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean valid;
    private String expectedHash;
    private String actualHash;
    private String transactionId;
    private String signerName;
    private String signedAt;
    private String otpVerified;
    private String message;
}
