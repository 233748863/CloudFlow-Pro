package com.cloudflow.common.esign;

import com.cloudflow.common.pdf.HtmlToPdfSupport;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * PDF 坐标电子签章与防篡改哈希存证引擎。
 */
public class PdfCoordinateEsignEngine {

    public static final String PROVIDER_NATIVE = "CLOUDFLOW_NATIVE_ESIGN";
    private static final String META_TX_ID = "CloudFlow-Esign-TxId";
    private static final String META_SIGNER = "CloudFlow-Esign-Signer";
    private static final String META_ROLE = "CloudFlow-Esign-Role";
    private static final String META_TIME = "CloudFlow-Esign-Time";
    private static final String META_OTP = "CloudFlow-Esign-OtpVerified";
    private static final String META_IP = "CloudFlow-Esign-Ip";
    private static final DateTimeFormatter ISO_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    public byte[] renderHtmlToBasePdf(String html) {
        try {
            return HtmlToPdfSupport.render(html, null);
        } catch (IOException ex) {
            throw new IllegalStateException("合同HTML渲染PDF失败: " + ex.getMessage(), ex);
        }
    }

    public EsignDocumentResult stampAndHash(byte[] sourcePdf, EsignStampRequest request) {
        if (sourcePdf == null || sourcePdf.length < 5) {
            throw new IllegalArgumentException("待签署PDF文件为空或无效");
        }
        if (request == null || request.getSignerName() == null || request.getSignerName().isBlank()) {
            throw new IllegalArgumentException("签署人姓名不能为空");
        }

        LocalDateTime signedAt = LocalDateTime.now().withNano(0);
        String txId = (request.getTransactionId() != null && !request.getTransactionId().isBlank())
                ? request.getTransactionId().trim()
                : "ESIGN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();

        try (PDDocument document = PDDocument.load(sourcePdf);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            int totalPages = document.getNumberOfPages();
            if (totalPages <= 0) {
                throw new IllegalArgumentException("PDF文件不包含有效页面");
            }
            int targetPageIdx = request.getPage() <= 0
                    ? totalPages - 1
                    : Math.min(Math.max(request.getPage(), 1), totalPages) - 1;
            PDPage page = document.getPage(targetPageIdx);
            PDRectangle mediaBox = page.getMediaBox();

            float boxWidth = 200f;
            float boxHeight = 68f;
            float x = clampCoord(request.getCoordX(), 24f, Math.max(24f, mediaBox.getWidth() - boxWidth - 24f));
            float y = clampCoord(request.getCoordY(), 24f, Math.max(24f, mediaBox.getHeight() - boxHeight - 24f));

            try (PDPageContentStream cs = new PDPageContentStream(
                    document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                // 红色电子印章外框与内框
                cs.setStrokingColor(new Color(185, 28, 28));
                cs.setLineWidth(1.6f);
                cs.addRect(x, y, boxWidth, boxHeight);
                cs.stroke();

                cs.setLineWidth(0.6f);
                cs.addRect(x + 3f, y + 3f, boxWidth - 6f, boxHeight - 6f);
                cs.stroke();

                // 左侧红色印章圆形徽标
                float cx = x + 28f;
                float cy = y + boxHeight / 2f;
                drawCircle(cs, cx, cy, 18f);
                drawCircle(cs, cx, cy, 15f);

                cs.setNonStrokingColor(new Color(185, 28, 28));
                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_BOLD, 7f);
                cs.newLineAtOffset(cx - 11f, cy + 2f);
                cs.showText("SEAL");
                cs.endText();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_BOLD, 6f);
                cs.newLineAtOffset(cx - 11f, cy - 6f);
                cs.showText("OK");
                cs.endText();

                // 右侧电子签章元数据（纯ASCII确保标准PDF Type1字体100%兼容不乱码）
                String header = toAsciiSafe(request.getSealLabel(), "CLOUDFLOW E-SIGN SEAL");
                String role = toAsciiSafe(request.getSignerRole(), "SIGNER");
                String docNo = toAsciiSafe(request.getDocumentNo(), "-");

                cs.setNonStrokingColor(new Color(153, 27, 27));
                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA_BOLD, 8f);
                cs.newLineAtOffset(x + 54f, y + 52f);
                cs.showText(truncate(header, 24));
                cs.endText();

                cs.setNonStrokingColor(new Color(31, 41, 55));
                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA, 6.8f);
                cs.newLineAtOffset(x + 54f, y + 40f);
                cs.showText("TX: " + truncate(txId, 24));
                cs.endText();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA, 6.8f);
                cs.newLineAtOffset(x + 54f, y + 30f);
                cs.showText("ROLE: " + truncate(role, 12) + " | OTP: " + (request.isOtpVerified() ? "VERIFIED" : "N/A"));
                cs.endText();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA, 6.8f);
                cs.newLineAtOffset(x + 54f, y + 20f);
                cs.showText("TIME: " + signedAt.format(ISO_FMT));
                cs.endText();

                cs.beginText();
                cs.setFont(PDType1Font.HELVETICA, 6.2f);
                cs.newLineAtOffset(x + 54f, y + 10f);
                cs.showText("DOC: " + truncate(docNo, 22));
                cs.endText();
            }

            PDDocumentInformation info = document.getDocumentInformation();
            info.setCustomMetadataValue(META_TX_ID, txId);
            info.setCustomMetadataValue(META_SIGNER, request.getSignerName().trim());
            info.setCustomMetadataValue(META_ROLE, request.getSignerRole() == null ? "SIGNER" : request.getSignerRole());
            info.setCustomMetadataValue(META_TIME, signedAt.format(ISO_FMT));
            info.setCustomMetadataValue(META_OTP, String.valueOf(request.isOtpVerified()));
            if (request.getSignIp() != null && !request.getSignIp().isBlank()) {
                info.setCustomMetadataValue(META_IP, request.getSignIp().trim());
            }
            document.setDocumentInformation(info);
            document.save(out);

            byte[] stampedBytes = out.toByteArray();
            String sha256 = computeSha256(stampedBytes);

            EsignDocumentResult result = new EsignDocumentResult();
            result.setProvider(PROVIDER_NATIVE);
            result.setTransactionId(txId);
            result.setSignedPdfBytes(stampedBytes);
            result.setDocumentSha256(sha256);
            result.setStampedPage(targetPageIdx + 1);
            result.setCoordX(x);
            result.setCoordY(y);
            result.setSignerName(request.getSignerName().trim());
            result.setOtpVerified(request.isOtpVerified());
            result.setSignedAt(signedAt);
            return result;
        } catch (IOException ex) {
            throw new IllegalStateException("PDF电子签章处理失败: " + ex.getMessage(), ex);
        }
    }

    public EsignVerificationResult verifyIntegrity(byte[] signedPdfBytes, String expectedSha256) {
        EsignVerificationResult res = new EsignVerificationResult();
        res.setExpectedHash(expectedSha256);
        if (signedPdfBytes == null || signedPdfBytes.length < 5) {
            res.setValid(false);
            res.setMessage("签署文件为空或损坏");
            return res;
        }
        String actualHash = computeSha256(signedPdfBytes);
        res.setActualHash(actualHash);

        try (PDDocument document = PDDocument.load(signedPdfBytes)) {
            PDDocumentInformation info = document.getDocumentInformation();
            res.setTransactionId(info.getCustomMetadataValue(META_TX_ID));
            res.setSignerName(info.getCustomMetadataValue(META_SIGNER));
            res.setSignedAt(info.getCustomMetadataValue(META_TIME));
            res.setOtpVerified(info.getCustomMetadataValue(META_OTP));
        } catch (IOException ex) {
            res.setValid(false);
            res.setMessage("PDF结构解析失败，文件可能已被篡改: " + ex.getMessage());
            return res;
        }

        boolean hashMatches = expectedSha256 != null
                && !expectedSha256.isBlank()
                && expectedSha256.trim().equalsIgnoreCase(actualHash);
        boolean hasTx = res.getTransactionId() != null && !res.getTransactionId().isBlank();
        res.setValid(hashMatches && hasTx);
        if (res.isValid()) {
            res.setMessage("电子签文档哈希核验一致，防篡改校验通过");
        } else if (!hashMatches) {
            res.setMessage("文档SHA-256哈希不匹配，文件签署后可能发生篡改");
        } else {
            res.setMessage("文档缺少电子签存证流水号元数据");
        }
        return res;
    }

    public static String computeSha256(byte[] content) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(content == null ? new byte[0] : content);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256算法不可用", ex);
        }
    }

    private static void drawCircle(PDPageContentStream cs, float cx, float cy, float r) throws IOException {
        float k = 0.552284749831f * r;
        cs.moveTo(cx + r, cy);
        cs.curveTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r);
        cs.curveTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy);
        cs.curveTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r);
        cs.curveTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy);
        cs.closePath();
        cs.stroke();
    }

    private static float clampCoord(float value, float min, float max) {
        if (Float.isNaN(value) || value < min) {
            return min;
        }
        return Math.min(value, max);
    }

    private static String toAsciiSafe(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String ascii = value.replaceAll("[^\\x20-\\x7E]", "").trim();
        return ascii.isEmpty() ? fallback : ascii;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
