package ra.demo.model.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicineBatchImportRequest {
    @NotNull(message = "Vui lòng chọn thuốc")
    private Long medicineId;

    private Long supplierId;

    @NotBlank(message = "Số lô thuốc là bắt buộc")
    @Size(max = 100, message = "Số lô tối đa 100 ký tự")
    private String batchNumber;

    @NotNull(message = "Ngày sản xuất là bắt buộc")
    private LocalDate manufactureDate;

    @NotNull(message = "Hạn sử dụng là bắt buộc")
    private LocalDate expiryDate;

    @NotNull(message = "Số lượng nhập là bắt buộc")
    @Min(value = 1, message = "Số lượng nhập phải lớn hơn 0")
    private Integer quantity;

    @NotNull(message = "Giá nhập đơn vị là bắt buộc")
    @Min(value = 0, message = "Giá nhập không được âm")
    private Double unitCost;

    @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
    private String note;
}
