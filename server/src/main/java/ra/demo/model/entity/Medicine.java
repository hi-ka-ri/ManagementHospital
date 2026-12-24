package ra.demo.model.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "medicines")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Medicine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 50)
    private String unit; // Ví dụ: Viên, Gói, Chai, Vỉ

    @Column(nullable = false)
    private int quantity; // Số lượng tồn kho

    @Column(nullable = false)
    private double price; // Đơn giá

    @Column(name = "min_stock", nullable = false)
    @Builder.Default
    private int minStock = 20; // Ngưỡng tồn kho tối thiểu cảnh báo
}
