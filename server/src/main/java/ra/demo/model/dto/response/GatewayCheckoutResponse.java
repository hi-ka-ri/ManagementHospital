package ra.demo.model.dto.response;

import lombok.*;
import ra.demo.model.enums.PaymentGateway;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GatewayCheckoutResponse {
    private String invoiceCode;
    private PaymentGateway gateway;
    private Double amount;
    private String paymentUrl;
    private String signature;
    private String txnRef;
    /** Signed parameters ready to verify via IPN/webhook in sandbox testing */
    private Map<String, String> sandboxIpnPayload;
}
