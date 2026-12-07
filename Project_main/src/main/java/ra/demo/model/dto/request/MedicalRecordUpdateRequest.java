package ra.demo.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class MedicalRecordUpdateRequest {

    @NotBlank(message = "Chẩn đoán không được để trống")
    @Size(max = 2000, message = "Chẩn đoán không được vượt quá 2000 ký tự")
    private String diagnosis;

    private List<PrescribedMedicineRequest> medicines = new ArrayList<>();
}
