package ra.demo.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import ra.demo.model.dto.request.MedicalRecordRequest;
import ra.demo.model.dto.request.MedicalRecordUpdateRequest;
import ra.demo.model.dto.response.MedicalRecordResponse;

import java.util.List;

public interface MedicalRecordService {
    MedicalRecordResponse upload(MedicalRecordRequest request, MultipartFile file, String doctorUsername);

    Page<MedicalRecordResponse> patientRecords(String username, Pageable pageable);

    Page<MedicalRecordResponse> doctorRecords(String username, Pageable pageable);

    Page<MedicalRecordResponse> findAll(Pageable pageable);

    MedicalRecordResponse findById(Long id);

    // ===== ADMIN - Mới =====
    Page<MedicalRecordResponse> findByPatientId(Long patientId, Pageable pageable);

    /** Lọc bệnh án theo bác sĩ tạo */
    Page<MedicalRecordResponse> findByDoctorId(Long doctorId, Pageable pageable);

    void deleteRecord(Long id);

    // ===== DOCTOR - Mới =====
    MedicalRecordResponse updateRecord(Long id, MedicalRecordUpdateRequest request, String doctorUsername);

    List<MedicalRecordResponse> findByPatientForDoctor(Long patientId, String doctorUsername);

    // ===== PATIENT - Mới =====
    MedicalRecordResponse findByIdForPatient(Long id, String username);
}
