package ra.demo.model.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrescribedMedicineResponse {
    private Long id;
    private Long medicineId;
    private String medicineName;
    private String unit;
    private Integer quantity;
    private Double price;
    private String instruction;
}
