package ra.demo.model.entity;

import jakarta.persistence.*;
import lombok.*;
import ra.demo.model.enums.InvoiceStatus;
import ra.demo.model.enums.InvoiceType;
import ra.demo.model.enums.PaymentGateway;
import ra.demo.model.enums.PaymentMethod;

import java.time.LocalDateTime;

@Entity
@Table(name = "invoices", uniqueConstraints = {
        @UniqueConstraint(name = "uk_invoices_appointment_type", columnNames = {"appointment_id", "invoice_type"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Invoice {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_code", nullable = false, unique = true, length = 40)
    private String invoiceCode;

    @ManyToOne(optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    private Appointment appointment;

    @ManyToOne(optional = true)
    @JoinColumn(name = "medical_record_id")
    private MedicalRecord medicalRecord;

    @Enumerated(EnumType.STRING)
    @Column(name = "invoice_type", nullable = false)
    @Builder.Default
    private InvoiceType invoiceType = InvoiceType.CONSULTATION;

    @Column(name = "consultation_fee", nullable = false)
    @Builder.Default
    private Double consultationFee = 0.0;

    @Column(name = "medicine_fee", nullable = false)
    @Builder.Default
    private Double medicineFee = 0.0;

    @Column(nullable = false)
    private Double amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_gateway")
    private PaymentGateway paymentGateway;

    @Column(name = "gateway_txn_ref", length = 120)
    private String gatewayTxnRef;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceStatus status;

    @Column(name = "qr_payload", length = 1000)
    private String qrPayload;

    @Column(name = "transfer_content", length = 255)
    private String transferContent;

    @ManyToOne(optional = true)
    @JoinColumn(name = "confirmed_by")
    private User confirmedBy;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
