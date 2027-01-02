package com.cloudflow.common.esign;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 电子签盖章存证结果。
 */
@Data
public class EsignDocumentResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private String provider;
    private String transactionId;
    private byte[] signedPdfBytes;
    private String documentSha256;
    private int stampedPage;
    private float coordX;
    private float coordY;
    private String signerName;
    private boolean otpVerified;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime signedAt;
}
