package ra.demo.service.impl;

import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ra.demo.exception.ApiException;
import ra.demo.exception.ConflictException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.mapper.ResponseMapper;
import ra.demo.model.dto.request.MedicalRecordRequest;
import ra.demo.model.dto.request.MedicalRecordUpdateRequest;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.model.entity.Appointment;
import ra.demo.model.entity.MedicalRecord;
import ra.demo.model.entity.User;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.entity.Medicine;
import ra.demo.model.entity.PrescribedMedicine;
import ra.demo.repository.AppointmentRepository;
import ra.demo.repository.MedicalRecordRepository;
import ra.demo.repository.UserRepository;
import ra.demo.repository.MedicineRepository;
import ra.demo.service.CloudStorageService;
import ra.demo.service.InventoryService;
import ra.demo.service.MedicalRecordService;
import ra.demo.service.PaymentService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MedicalRecordServiceImpl implements MedicalRecordService {
    private final MedicalRecordRepository repo;
    private final AppointmentRepository appointmentRepo;
    private final UserRepository userRepo;
    private final CloudStorageService cloudStorageService;
    private final MedicineRepository medicineRepo;
    private final InventoryService inventoryService;
    private final PaymentService paymentService;

    @Transactional
    public MedicalRecordResponse upload(MedicalRecordRequest r, MultipartFile file, String doctorUsername) {
        validateFile(file);

        Appointment a = appointmentRepo.findById(r.getAppointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch khám"));

        User doctor = userRepo.findByUsername(doctorUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        if (!a.getDoctor().getId().equals(doctor.getId())) {
            throw new ForbiddenException("Bác sĩ chỉ được tải hồ sơ cho lịch khám của chính mình");
        }

        if (a.getStatus() != AppointmentStatus.COMPLETED && a.getStatus() != AppointmentStatus.APPROVED) {
            throw new ApiException("Lịch khám phải được duyệt hoặc hoàn thành trước khi tải hồ sơ bệnh án");
        }

        if (a.getPatient() == null) {
            throw new ApiException("Lịch khám chưa được thanh toán nên bệnh nhân chưa có tài khoản hồ sơ");
        }

        if (repo.existsByAppointment(a)) {
            throw new ConflictException("Hồ sơ bệnh án đã tồn tại cho lịch khám này");
        }

        String fileUrl = cloudStorageService.uploadMedicalRecord(file);

        // Build MedicalRecord entity
        MedicalRecord record = MedicalRecord.builder()
                .appointment(a)
                .doctor(doctor)
                .patient(a.getPatient())
                .diagnosis(r.getDiagnosis())
                .fileUrl(fileUrl)
                .createdAt(LocalDateTime.now())
                .build();

        // Process medicines (FEFO deduction when InventoryService is wired)
        if (r.getMedicines() != null && !r.getMedicines().isEmpty()) {
            for (var medReq : r.getMedicines()) {
                Medicine medicine = medicineRepo.findById(medReq.getMedicineId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thuốc với ID: " + medReq.getMedicineId()));
                if (inventoryService != null) {
                    inventoryService.deductStockFefo(medicine, medReq.getQuantity(), "APPOINTMENT", a.getId(), doctorUsername);
                } else {
                    if (medicine.getQuantity() < medReq.getQuantity()) {
                        throw new ApiException("Số lượng thuốc '" + medicine.getName() + "' trong kho không đủ (Còn lại: " + medicine.getQuantity() + " " + medicine.getUnit() + ")");
                    }
                    medicine.setQuantity(medicine.getQuantity() - medReq.getQuantity());
                    medicineRepo.save(medicine);
                }

                // Add relation item
                PrescribedMedicine pm = PrescribedMedicine.builder()
                        .medicalRecord(record)
                        .medicine(medicine)
                        .quantity(medReq.getQuantity())
                        .instruction(medReq.getInstruction())
                        .build();
                record.getPrescribedMedicines().add(pm);
            }
            if (record.getPrescriptionCode() == null || record.getPrescriptionCode().isBlank()) {
                record.setPrescriptionCode("RX-" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))
                        + "-" + String.format("%05d", Math.abs(java.util.UUID.randomUUID().getMostSignificantBits()) % 100000));
            }
        }

        MedicalRecord saved = repo.save(record);
        if (paymentService != null && saved.getPrescribedMedicines() != null && !saved.getPrescribedMedicines().isEmpty()) {
            paymentService.createOrUpdateMedicineInvoice(saved);
        }
        return ResponseMapper.toRecord(saved);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException("File là bắt buộc");
        }

        if (file.getSize() > 10 * 1024 * 1024) {
            throw new ApiException("File vượt quá giới hạn 10MB");
        }

        String ct = Optional.ofNullable(file.getContentType())
                .orElse("")
                .toLowerCase();

        if (!(ct.contains("pdf") || ct.contains("image") || ct.contains("octet-stream"))) {
            throw new ApiException("Chỉ cho phép tải lên hồ sơ bệnh án dạng ảnh hoặc PDF");
        }
    }

    public Page<MedicalRecordResponse> patientRecords(String username, Pageable pageable) {
        User patient = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        return repo.findByPatient(patient, pageable)
                .map(ResponseMapper::toRecord);
    }

    public Page<MedicalRecordResponse> doctorRecords(String username, Pageable pageable) {
        User doctor = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        return repo.findByDoctor(doctor, pageable)
                .map(ResponseMapper::toRecord);
    }

    public Page<MedicalRecordResponse> findAll(Pageable pageable) {
        return repo.findAll(pageable)
                .map(ResponseMapper::toRecord);
    }

    public MedicalRecordResponse findById(Long id) {
        return repo.findById(id)
                .map(ResponseMapper::toRecord)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bệnh án"));
    }

    // ===== ADMIN - Mới =====

    public Page<MedicalRecordResponse> findByPatientId(Long patientId, Pageable pageable) {
        User patient = userRepo.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));
        return repo.findByPatient(patient, pageable)
                .map(ResponseMapper::toRecord);
    }

    public Page<MedicalRecordResponse> findByDoctorId(Long doctorId, Pageable pageable) {
        User doctor = userRepo.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));
        return repo.findByDoctor(doctor, pageable)
                .map(ResponseMapper::toRecord);
    }

    @Transactional
    public void deleteRecord(Long id) {
        MedicalRecord r = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bệnh án"));
        repo.delete(r);
    }

    // ===== DOCTOR - Mới =====

    @Transactional
    public MedicalRecordResponse updateRecord(Long id, MedicalRecordUpdateRequest request, String doctorUsername) {
        User doctor = userRepo.findByUsername(doctorUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        MedicalRecord r = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bệnh án"));

        if (!r.getDoctor().getId().equals(doctor.getId())) {
            throw new ForbiddenException("Bác sĩ chỉ được sửa bệnh án của chính mình");
        }

        // Restore old medicine quantities
        if (r.getPrescribedMedicines() != null) {
            for (PrescribedMedicine pm : r.getPrescribedMedicines()) {
                Medicine medicine = pm.getMedicine();
                medicine.setQuantity(medicine.getQuantity() + pm.getQuantity());
                medicineRepo.save(medicine);
            }
            r.getPrescribedMedicines().clear();
        }

        // Apply new diagnosis
        r.setDiagnosis(request.getDiagnosis());

        // Process new medicines
        if (request.getMedicines() != null && !request.getMedicines().isEmpty()) {
            for (var medReq : request.getMedicines()) {
                Medicine medicine = medicineRepo.findById(medReq.getMedicineId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thuốc với ID: " + medReq.getMedicineId()));
                if (medicine.getQuantity() < medReq.getQuantity()) {
                    throw new ApiException("Số lượng thuốc '" + medicine.getName() + "' trong kho không đủ (Còn lại: " + medicine.getQuantity() + " " + medicine.getUnit() + ")");
                }
                // Deduct stock
                medicine.setQuantity(medicine.getQuantity() - medReq.getQuantity());
                medicineRepo.save(medicine);

                // Add relation item
                PrescribedMedicine pm = PrescribedMedicine.builder()
                        .medicalRecord(r)
                        .medicine(medicine)
                        .quantity(medReq.getQuantity())
                        .instruction(medReq.getInstruction())
                        .build();
                r.getPrescribedMedicines().add(pm);
            }
        }

        return ResponseMapper.toRecord(repo.save(r));
    }

    public List<MedicalRecordResponse> findByPatientForDoctor(Long patientId, String doctorUsername) {
        User doctor = userRepo.findByUsername(doctorUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));

        if (patientId == null) {
            throw new ApiException("patientId là bắt buộc");
        }

        User patient = userRepo.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        return repo.findByPatient(patient, Pageable.unpaged())
                .stream()
                .filter(rec -> rec.getDoctor().getId().equals(doctor.getId()))
                .map(ResponseMapper::toRecord)
                .collect(Collectors.toList());
    }

    // ===== PATIENT - Mới =====

    public MedicalRecordResponse findByIdForPatient(Long id, String username) {
        User patient = userRepo.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bệnh nhân"));

        MedicalRecord r = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ bệnh án"));

        if (!r.getPatient().getId().equals(patient.getId())) {
            throw new ForbiddenException("Bạn không có quyền xem hồ sơ bệnh án này");
        }

        return ResponseMapper.toRecord(r);
    }
}