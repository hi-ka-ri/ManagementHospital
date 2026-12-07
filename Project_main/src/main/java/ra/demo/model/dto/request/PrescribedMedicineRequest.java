package ra.demo.model.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PrescribedMedicineRequest {
    @NotNull(message = "Mã thuốc là bắt buộc")
    private Long medicineId;

    @NotNull(message = "Số lượng thuốc là bắt buộc")
    @Min(value = 1, message = "Số lượng thuốc phải lớn hơn hoặc bằng 1")
    private Integer quantity;

    private String instruction;
}
