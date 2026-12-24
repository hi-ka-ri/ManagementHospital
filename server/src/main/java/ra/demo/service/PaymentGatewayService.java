package ra.demo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.model.dto.response.GatewayCheckoutResponse;
import ra.demo.model.entity.Invoice;
import ra.demo.model.enums.PaymentGateway;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class PaymentGatewayService {

    private static final DateTimeFormatter VNPAY_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Value("${app.vnpay.tmn-code:MEDCARE_SANDBOX}")
    private String vnpayTmnCode = "MEDCARE_SANDBOX";

    @Value("${app.vnpay.hash-secret:medcare-vnpay-sandbox-secret-key}")
    private String vnpayHashSecret = "medcare-vnpay-sandbox-secret-key";

    @Value("${app.vnpay.pay-url:https://sandbox.vnpayment.vn/paymentv2/vpcpay.html}")
    private String vnpayPayUrl = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";

    @Value("${app.vnpay.return-url:http://localhost:5173/booking}")
    private String vnpayReturnUrl = "http://localhost:5173/booking";

    @Value("${app.momo.partner-code:MEDCARE_MOMO}")
    private String momoPartnerCode = "MEDCARE_MOMO";

    @Value("${app.momo.access-key:medcare-momo-access-key}")
    private String momoAccessKey = "medcare-momo-access-key";

    @Value("${app.momo.secret-key:medcare-momo-sandbox-secret-key}")
    private String momoSecretKey = "medcare-momo-sandbox-secret-key";

    @Value("${app.momo.pay-url:https://test-payment.momo.vn/v2/gateway/pay}")
    private String momoPayUrl = "https://test-payment.momo.vn/v2/gateway/pay";

    /**
     * Generates a VNPay Sandbox redirect URL signed with HMAC-SHA512
     * along with a matching signed IPN payload for sandbox end-to-end verification.
     */
    public GatewayCheckoutResponse buildVnPaySandboxCheckout(Invoice invoice, String clientIp) {
        long vnpAmount = Math.round(invoice.getAmount() * 100);
        String createDate = LocalDateTime.now().format(VNPAY_DATE_FMT);
        String txnRef = invoice.getInvoiceCode();
        String orderInfo = "Thanh toan hoa don MedCare " + invoice.getInvoiceCode();

        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", vnpayTmnCode);
        params.put("vnp_Amount", String.valueOf(vnpAmount));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", orderInfo);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", vnpayReturnUrl + "/" + invoice.getInvoiceCode());
        params.put("vnp_IpAddr", (clientIp == null || clientIp.isBlank()) ? "127.0.0.1" : clientIp);
        params.put("vnp_CreateDate", createDate);

        String hashData = buildCanonicalQuery(params);
        String secureHash = computeHmacHex("HmacSHA512", vnpayHashSecret, hashData);
        String paymentUrl = vnpayPayUrl + "?" + hashData + "&vnp_SecureHash=" + secureHash;

        // Build matching signed IPN callback params for sandbox verification
        Map<String, String> ipnParams = new TreeMap<>();
        ipnParams.put("vnp_TmnCode", vnpayTmnCode);
        ipnParams.put("vnp_Amount", String.valueOf(vnpAmount));
        ipnParams.put("vnp_BankCode", "NCB");
        ipnParams.put("vnp_OrderInfo", orderInfo);
        ipnParams.put("vnp_PayDate", createDate);
        ipnParams.put("vnp_ResponseCode", "00");
        ipnParams.put("vnp_TransactionNo", "VNP" + System.currentTimeMillis() % 100000000L);
        ipnParams.put("vnp_TransactionStatus", "00");
        ipnParams.put("vnp_TxnRef", txnRef);
        String ipnHash = computeHmacHex("HmacSHA512", vnpayHashSecret, buildCanonicalQuery(ipnParams));
        ipnParams.put("vnp_SecureHash", ipnHash);

        return GatewayCheckoutResponse.builder()
                .invoiceCode(invoice.getInvoiceCode())
                .gateway(PaymentGateway.VNPAY)
                .amount(invoice.getAmount())
                .paymentUrl(paymentUrl)
                .signature(secureHash)
                .txnRef(txnRef)
                .sandboxIpnPayload(ipnParams)
                .build();
    }

    /**
     * Verifies VNPay IPN HMAC-SHA512 signature in constant time and validates responseCode == "00".
     * Returns the verified vnp_TxnRef (invoiceCode).
     */
    public String verifyVnPayIpnAndExtractInvoiceCode(Map<String, String> rawParams) {
        if (rawParams == null || rawParams.isEmpty()) {
            throw new ApiException("Dữ liệu VNPay IPN trống");
        }
        String receivedHash = rawParams.get("vnp_SecureHash");
        if (receivedHash == null || receivedHash.isBlank()) {
            throw new ForbiddenException("Thiếu chữ ký HMAC VNPay (vnp_SecureHash)");
        }

        Map<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, String> e : rawParams.entrySet()) {
            String key = e.getKey();
            if ("vnp_SecureHash".equals(key) || "vnp_SecureHashType".equals(key)) {
                continue;
            }
            if (e.getValue() != null && !e.getValue().isBlank()) {
                sorted.put(key, e.getValue());
            }
        }

        String expectedHash = computeHmacHex("HmacSHA512", vnpayHashSecret, buildCanonicalQuery(sorted));
        if (!constantTimeEquals(expectedHash.toLowerCase(Locale.ROOT), receivedHash.trim().toLowerCase(Locale.ROOT))) {
            throw new ForbiddenException("Chữ ký HMAC-SHA512 VNPay không hợp lệ");
        }

        String responseCode = rawParams.get("vnp_ResponseCode");
        if (!"00".equals(responseCode)) {
            throw new ApiException("Giao dịch VNPay không thành công (mã phản hồi: " + responseCode + ")");
        }

        String txnRef = rawParams.get("vnp_TxnRef");
        if (txnRef == null || txnRef.isBlank()) {
            throw new ApiException("Thiếu mã hóa đơn (vnp_TxnRef) trong VNPay IPN");
        }
        return txnRef.trim();
    }

    /**
     * Generates a MoMo Sandbox checkout payload signed with HMAC-SHA256.
     */
    public GatewayCheckoutResponse buildMoMoSandboxCheckout(Invoice invoice) {
        long amount = Math.round(invoice.getAmount());
        String orderId = invoice.getInvoiceCode();
        String requestId = "REQ-" + orderId + "-" + (System.currentTimeMillis() % 10000);
        String orderInfo = "Thanh toan hoa don MedCare " + invoice.getInvoiceCode();
        String transId = String.valueOf(System.currentTimeMillis() % 1000000000L);

        String rawCheckout = "accessKey=" + momoAccessKey
                + "&amount=" + amount
                + "&orderId=" + orderId
                + "&orderInfo=" + orderInfo
                + "&partnerCode=" + momoPartnerCode
                + "&requestId=" + requestId;
        String checkoutSig = computeHmacHex("HmacSHA256", momoSecretKey, rawCheckout);
        String paymentUrl = momoPayUrl + "?partnerCode=" + urlEncode(momoPartnerCode)
                + "&orderId=" + urlEncode(orderId)
                + "&requestId=" + urlEncode(requestId)
                + "&amount=" + amount
                + "&signature=" + checkoutSig;

        // Matching signed MoMo IPN payload for sandbox verification
        String rawIpn = "accessKey=" + momoAccessKey
                + "&amount=" + amount
                + "&orderId=" + orderId
                + "&orderInfo=" + orderInfo
                + "&partnerCode=" + momoPartnerCode
                + "&requestId=" + requestId
                + "&resultCode=0"
                + "&transId=" + transId;
        String ipnSig = computeHmacHex("HmacSHA256", momoSecretKey, rawIpn);

        Map<String, String> ipnPayload = new LinkedHashMap<>();
        ipnPayload.put("partnerCode", momoPartnerCode);
        ipnPayload.put("orderId", orderId);
        ipnPayload.put("requestId", requestId);
        ipnPayload.put("amount", String.valueOf(amount));
        ipnPayload.put("orderInfo", orderInfo);
        ipnPayload.put("transId", transId);
        ipnPayload.put("resultCode", "0");
        ipnPayload.put("signature", ipnSig);

        return GatewayCheckoutResponse.builder()
                .invoiceCode(invoice.getInvoiceCode())
                .gateway(PaymentGateway.MOMO)
                .amount(invoice.getAmount())
                .paymentUrl(paymentUrl)
                .signature(checkoutSig)
                .txnRef(transId)
                .sandboxIpnPayload(ipnPayload)
                .build();
    }

    /**
     * Verifies MoMo IPN HMAC-SHA256 signature in constant time and validates resultCode == "0".
     */
    public String verifyMoMoIpnAndExtractInvoiceCode(Map<String, String> payload) {
        if (payload == null || payload.isEmpty()) {
            throw new ApiException("Dữ liệu MoMo IPN trống");
        }
        String receivedSig = payload.get("signature");
        if (receivedSig == null || receivedSig.isBlank()) {
            throw new ForbiddenException("Thiếu chữ ký HMAC MoMo (signature)");
        }

        String partnerCode = payload.getOrDefault("partnerCode", "");
        String orderId = payload.getOrDefault("orderId", "");
        String requestId = payload.getOrDefault("requestId", "");
        String amount = payload.getOrDefault("amount", "");
        String orderInfo = payload.getOrDefault("orderInfo", "");
        String transId = payload.getOrDefault("transId", "");
        String resultCode = payload.getOrDefault("resultCode", "");

        String rawIpn = "accessKey=" + momoAccessKey
                + "&amount=" + amount
                + "&orderId=" + orderId
                + "&orderInfo=" + orderInfo
                + "&partnerCode=" + partnerCode
                + "&requestId=" + requestId
                + "&resultCode=" + resultCode
                + "&transId=" + transId;

        String expectedSig = computeHmacHex("HmacSHA256", momoSecretKey, rawIpn);
        if (!constantTimeEquals(expectedSig.toLowerCase(Locale.ROOT), receivedSig.trim().toLowerCase(Locale.ROOT))) {
            throw new ForbiddenException("Chữ ký HMAC-SHA256 MoMo không hợp lệ");
        }

        if (!"0".equals(resultCode)) {
            throw new ApiException("Giao dịch MoMo không thành công (resultCode: " + resultCode + ")");
        }
        if (orderId.isBlank()) {
            throw new ApiException("Thiếu mã hóa đơn (orderId) trong MoMo IPN");
        }
        return orderId.trim();
    }

    public String computeHmacHex(String algorithm, String secret, String data) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            SecretKeySpec secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), algorithm);
            mac.init(secretKey);
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(raw.length * 2);
            for (byte b : raw) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể tạo chữ ký HMAC: " + e.getMessage(), e);
        }
    }

    private String buildCanonicalQuery(Map<String, String> sortedParams) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> entry : sortedParams.entrySet()) {
            if (!first) sb.append('&');
            first = false;
            sb.append(urlEncode(entry.getKey())).append('=').append(urlEncode(entry.getValue()));
        }
        return sb.toString();
    }

    private String urlEncode(String val) {
        return URLEncoder.encode(val, StandardCharsets.UTF_8);
    }

    private boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8)
        );
    }
}
