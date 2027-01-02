package com.cloudflow.common.esign;

import lombok.Data;

import java.io.Serializable;

/**
 * 电子签 PDF 坐标盖章请求参数。
 */
@Data
public class EsignStampRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private String documentTitle;
    private String documentNo;
    private String signerName;
    private String signerRole;
    private String sealLabel;
    /** 目标页码（1-indexed；<=0 表示最后一页） */
    private int page = 0;
    /** 签章左下角 X 坐标（PDF 点，默认 360） */
    private float coordX = 360f;
    /** 签章左下角 Y 坐标（PDF 点，默认 72） */
    private float coordY = 72f;
    private String signIp;
    private boolean otpVerified;
    private String transactionId;
}
