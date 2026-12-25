package ra.demo.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import ra.demo.model.entity.*;
import ra.demo.model.enums.AppointmentStatus;
import ra.demo.model.enums.BatchStatus;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Configuration
@Profile("dev")
@RequiredArgsConstructor
@Slf4j
public class DataInitializer {

    private final PasswordEncoder encoder;

    @Bean
    CommandLineRunner init(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepo,
            AppointmentRepository appointmentRepo,
            MedicalRecordRepository medicalRecordRepo,
            ReviewRepository reviewRepo,
            MedicineRepository medicineRepo,
            SpecialtyRepository specialtyRepo,
            DoctorProfileRepository doctorProfileRepo,
            PatientProfileRepository patientProfileRepo,
            DoctorScheduleRepository doctorScheduleRepo,
            SupplierRepository supplierRepo,
            MedicineBatchRepository medicineBatchRepo,
            MedicationReminderRepository medicationReminderRepo
    ) {
        return args -> {
            // Hibernate ddl-auto=update does not expand existing MySQL ENUM columns or relax NOT NULL;
            // upgrade legacy dev schema columns idempotently before seeding.
            upgradeLegacyDevColumns(jdbcTemplate);

            // Seed specialties, receptionist & doctor/patient profiles idempotently so existing dev DBs upgrade cleanly
            if (specialtyRepo.count() == 0) {
                log.info("[DEV] Seeding clinic specialties...");
                seedSpecialties(specialtyRepo);
            }

            if (userRepo.count() > 0) {
                ensureReceptionistAndProfiles(userRepo, specialtyRepo, doctorProfileRepo, patientProfileRepo);
                ensureSchedulesAndInventorySeed(userRepo, medicineRepo, doctorScheduleRepo, supplierRepo, medicineBatchRepo);
                ensureChronicReminderSeed(userRepo, medicationReminderRepo);
                log.info("[DEV] Database already initialized, ensured clinic specialties, schedules, FEFO batches & reminders.");
                return;
            }
            log.info("[DEV] Database is empty, seeding demo data...");

            // ===== ADMIN =====
            User admin1 = userRepo.save(
                    User.builder()
                            .username("admin")
                            .email("admin@hospital.com")
                            .fullName("Quản trị viên hệ thống")
                            .phone("0901234567")
                            .password(encoder.encode("123456"))
                            .role(RoleName.ADMIN)
                            .active(true)
                            .build()
            );

            User admin2 = userRepo.save(
                    User.builder()
                            .username("admin2")
                            .email("admin2@hospital.com")
                            .fullName("Quản trị viên phụ")
                            .phone("0912345678")
                            .password(encoder.encode("123456"))
                            .role(RoleName.ADMIN)
                            .active(true)
                            .build()
            );

            User admin3 = userRepo.save(
                    User.builder()
                            .username("admin3")
                            .email("admin3@hospital.com")
                            .fullName("Quản trị viên dự phòng")
                            .phone("0923456789")
                            .password(encoder.encode("123456"))
                            .role(RoleName.ADMIN)
                            .active(true)
                            .build()
            );

            // ===== DOCTOR =====
            User doctor1 = userRepo.save(
                    User.builder()
                            .username("doctor1")
                            .email("doctor1@hospital.com")
                            .fullName("BS Nguyễn Văn An")
                            .phone("0934567890")
                            .password(encoder.encode("123456"))
                            .role(RoleName.DOCTOR)
                            .active(true)
                            .build()
            );

            User doctor2 = userRepo.save(
                    User.builder()
                            .username("doctor2")
                            .email("doctor2@hospital.com")
                            .fullName("BS Trần Minh Đức")
                            .phone("0945678901")
                            .password(encoder.encode("123456"))
                            .role(RoleName.DOCTOR)
                            .active(true)
                            .build()
            );

            User doctor3 = userRepo.save(
                    User.builder()
                            .username("doctor3")
                            .email("doctor3@hospital.com")
                            .fullName("BS Lê Thu Hà")
                            .phone("0956789012")
                            .password(encoder.encode("123456"))
                            .role(RoleName.DOCTOR)
                            .active(true)
                            .build()
            );

            // ===== PATIENT =====
            User patient1 = userRepo.save(
                    User.builder()
                            .username("patient1")
                            .email("patient1@gmail.com")
                            .fullName("Nguyễn Văn A")
                            .phone("0967890123")
                            .password(encoder.encode("123456"))
                            .role(RoleName.PATIENT)
                            .active(true)
                            .build()
            );

            User patient2 = userRepo.save(
                    User.builder()
                            .username("patient2")
                            .email("patient2@gmail.com")
                            .fullName("Trần Thị B")
                            .phone("0978901234")
                            .password(encoder.encode("123456"))
                            .role(RoleName.PATIENT)
                            .active(true)
                            .build()
            );

            User patient3 = userRepo.save(
                    User.builder()
                            .username("patient3")
                            .email("patient3@gmail.com")
                            .fullName("Lê Văn C")
                            .phone("0989012345")
                            .password(encoder.encode("123456"))
                            .role(RoleName.PATIENT)
                            .active(true)
                            .build()
            );

            User patient4 = userRepo.save(
                    User.builder()
                            .username("patient4")
                            .email("patient4@gmail.com")
                            .fullName("Phạm Minh Hoàng")
                            .phone("0987654321")
                            .password(encoder.encode("123456"))
                            .role(RoleName.PATIENT)
                            .active(true)
                            .build()
            );

            User patient5 = userRepo.save(
                    User.builder()
                            .username("patient5")
                            .email("patient5@gmail.com")
                            .fullName("Hoàng Thị Mai")
                            .phone("0911223344")
                            .password(encoder.encode("123456"))
                            .role(RoleName.PATIENT)
                            .active(true)
                            .build()
            );

            // ===== MEDICINES =====
            Medicine medKlacid = medicineRepo.save(Medicine.builder().name("Klacid 500mg").unit("Viên").quantity(500).price(15000).build());
            Medicine medPanadol = medicineRepo.save(Medicine.builder().name("Panadol 500mg").unit("Viên").quantity(1000).price(2000).build());
            Medicine medAcemuc = medicineRepo.save(Medicine.builder().name("Acemuc 200mg").unit("Gói").quantity(300).price(5000).build());
            Medicine medNexium = medicineRepo.save(Medicine.builder().name("Nexium 40mg").unit("Viên").quantity(200).price(22000).build());
            Medicine medGaviscon = medicineRepo.save(Medicine.builder().name("Gaviscon dung dịch").unit("Gói").quantity(400).price(12000).build());
            Medicine medMotilium = medicineRepo.save(Medicine.builder().name("Motilium M 10mg").unit("Viên").quantity(600).price(3500).build());
            Medicine medTelfast = medicineRepo.save(Medicine.builder().name("Telfast 180mg").unit("Viên").quantity(400).price(9000).build());
            Medicine medFucicort = medicineRepo.save(Medicine.builder().name("Fucicort kem 15g").unit("Tuýp").quantity(50).price(75000).build());
            Medicine medCetaphil = medicineRepo.save(Medicine.builder().name("Cetaphil Gentle Skin Cleanser").unit("Chai").quantity(100).price(110000).build());
            Medicine medTobrex = medicineRepo.save(Medicine.builder().name("Tobrex 0.3% nhỏ mắt").unit("Lọ").quantity(120).price(45000).build());
            Medicine medHylene = medicineRepo.save(Medicine.builder().name("Hylene nhỏ mắt dưỡng ẩm").unit("Lọ").quantity(150).price(60000).build());
            Medicine medVitAD = medicineRepo.save(Medicine.builder().name("Vitamin A-D").unit("Viên").quantity(800).price(1000).build());
            Medicine medAugmentin = medicineRepo.save(Medicine.builder().name("Augmentin 1g").unit("Viên").quantity(400).price(18000).build());
            Medicine medXymelin = medicineRepo.save(Medicine.builder().name("Xịt mũi Xymelin").unit("Lọ").quantity(80).price(35000).build());
            Medicine medAlphaChoay = medicineRepo.save(Medicine.builder().name("Alpha Choay").unit("Viên").quantity(1000).price(2500).build());

            // ===== APPOINTMENTS (COMPLETED, APPROVED, PENDING) =====
            Appointment ap1 = appointmentRepo.save(
                    Appointment.builder()
                            .patient(patient1)
                            .doctor(doctor1)
                            .appointmentTime(LocalDateTime.now().minusDays(7))
                            .symptomDescription("Ho kéo dài và sốt nhẹ vào buổi chiều")
                            .status(AppointmentStatus.COMPLETED)
                            .build()
            );

            Appointment ap2 = appointmentRepo.save(
                    Appointment.builder()
                            .patient(patient2)
                            .doctor(doctor2)
                            .appointmentTime(LocalDateTime.now().minusDays(5))
                            .symptomDescription("Đau dạ dày cấp tính kèm buồn nôn")
                            .status(AppointmentStatus.COMPLETED)
                            .build()
            );

            Appointment ap3 = appointmentRepo.save(
                    Appointment.builder()
                            .patient(patient3)
                            .doctor(doctor3)
                            .appointmentTime(LocalDateTime.now().minusDays(3))
                            .symptomDescription("Mẩn đỏ ngứa vùng cánh tay và lưng")
                            .status(AppointmentStatus.COMPLETED)
                            .build()
            );

            Appointment ap4 = appointmentRepo.save(
                    Appointment.builder()
                            .patient(patient4)
                            .doctor(doctor1)
                            .appointmentTime(LocalDateTime.now().plusDays(2))
                            .symptomDescription("Kiểm tra huyết áp định kỳ")
                            .status(AppointmentStatus.APPROVED)
                            .build()
            );

            Appointment ap5 = appointmentRepo.save(
                    Appointment.builder()
                            .patient(patient5)
                            .doctor(doctor2)
                            .appointmentTime(LocalDateTime.now().plusDays(3))
                            .symptomDescription("Đau mỏi cột sống thắt lưng và vai gáy")
                            .status(AppointmentStatus.PENDING)
                            .build()
            );

            Appointment ap6 = appointmentRepo.save(
                    Appointment.builder()
                            .patient(patient1)
                            .doctor(doctor3)
                            .appointmentTime(LocalDateTime.now().minusDays(2))
                            .symptomDescription("Đau nhức mắt phải và chảy nước mắt")
                            .status(AppointmentStatus.COMPLETED)
                            .build()
            );

            Appointment ap7 = appointmentRepo.save(
                    Appointment.builder()
                            .patient(patient2)
                            .doctor(doctor1)
                            .appointmentTime(LocalDateTime.now().minusDays(1))
                            .symptomDescription("Viêm xoang mũi đau nhức trán")
                            .status(AppointmentStatus.COMPLETED)
                            .build()
            );

            // ===== MEDICAL RECORDS (WITH PRESCRIBED MEDICINES) =====
            MedicalRecord mr1 = medicalRecordRepo.save(
                    MedicalRecord.builder()
                            .appointment(ap1)
                            .doctor(doctor1)
                            .patient(patient1)
                            .diagnosis("Viêm phế quản cấp")
                            .fileUrl("https://res.cloudinary.com/dytn1lbpl/image/upload/v1721183200/records/record1.pdf")
                            .createdAt(LocalDateTime.now().minusDays(7))
                            .build()
            );
            mr1.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr1).medicine(medKlacid).quantity(14).instruction("Uống 2 lần/ngày, mỗi lần 1 viên sau ăn sáng/tối.").build());
            mr1.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr1).medicine(medPanadol).quantity(10).instruction("Uống 1 viên khi sốt trên 38.5 độ, cách tối thiểu 4-6 tiếng.").build());
            mr1.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr1).medicine(medAcemuc).quantity(15).instruction("Uống 3 lần/ngày, mỗi lần 1 gói hòa tan trong nước ấm.").build());
            medicalRecordRepo.save(mr1);

            MedicalRecord mr2 = medicalRecordRepo.save(
                    MedicalRecord.builder()
                            .appointment(ap2)
                            .doctor(doctor2)
                            .patient(patient2)
                            .diagnosis("Trào ngược dạ dày thực quản (GERD)")
                            .fileUrl("https://res.cloudinary.com/dytn1lbpl/image/upload/v1721183201/records/record2.pdf")
                            .createdAt(LocalDateTime.now().minusDays(5))
                            .build()
            );
            mr2.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr2).medicine(medNexium).quantity(7).instruction("Uống 1 viên trước ăn sáng 30 phút.").build());
            mr2.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr2).medicine(medGaviscon).quantity(20).instruction("Uống 1 gói sau các bữa ăn chính và trước khi đi ngủ.").build());
            mr2.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr2).medicine(medMotilium).quantity(21).instruction("Uống 3 lần/ngày, mỗi lần 1 viên trước ăn 15 phút.").build());
            medicalRecordRepo.save(mr2);

            MedicalRecord mr3 = medicalRecordRepo.save(
                    MedicalRecord.builder()
                            .appointment(ap3)
                            .doctor(doctor3)
                            .patient(patient3)
                            .diagnosis("Viêm da cơ địa dị ứng do thời tiết")
                            .fileUrl("https://res.cloudinary.com/dytn1lbpl/image/upload/v1721183202/records/record3.pdf")
                            .createdAt(LocalDateTime.now().minusDays(3))
                            .build()
            );
            mr3.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr3).medicine(medTelfast).quantity(10).instruction("Uống 1 viên vào buổi tối sau ăn.").build());
            mr3.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr3).medicine(medFucicort).quantity(1).instruction("Bôi một lớp mỏng lên vùng da tổn thương 2 lần/ngày.").build());
            mr3.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr3).medicine(medCetaphil).quantity(1).instruction("Dùng tắm và rửa mặt hàng ngày thay xà phòng thường.").build());
            medicalRecordRepo.save(mr3);

            MedicalRecord mr4 = medicalRecordRepo.save(
                    MedicalRecord.builder()
                            .appointment(ap6)
                            .doctor(doctor3)
                            .patient(patient1)
                            .diagnosis("Viêm kết mạc cấp tính mắt phải")
                            .fileUrl("https://res.cloudinary.com/dytn1lbpl/image/upload/v1721183203/records/record4.pdf")
                            .createdAt(LocalDateTime.now().minusDays(2))
                            .build()
            );
            mr4.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr4).medicine(medTobrex).quantity(1).instruction("Nhỏ 1-2 giọt vào mắt phải, mỗi 4 giờ một lần.").build());
            mr4.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr4).medicine(medHylene).quantity(2).instruction("Nhỏ 1 giọt mỗi mắt, 3-4 lần/ngày.").build());
            mr4.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr4).medicine(medVitAD).quantity(30).instruction("Uống 1 viên mỗi ngày sau ăn sáng.").build());
            medicalRecordRepo.save(mr4);

            MedicalRecord mr5 = medicalRecordRepo.save(
                    MedicalRecord.builder()
                            .appointment(ap7)
                            .doctor(doctor1)
                            .patient(patient2)
                            .diagnosis("Viêm xoang trán cấp tính")
                            .fileUrl("https://res.cloudinary.com/dytn1lbpl/image/upload/v1721183204/records/record5.pdf")
                            .createdAt(LocalDateTime.now().minusDays(1))
                            .build()
            );
            mr5.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr5).medicine(medAugmentin).quantity(14).instruction("Uống 2 lần/ngày, mỗi lần 1 viên sau bữa ăn sáng/tối.").build());
            mr5.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr5).medicine(medXymelin).quantity(1).instruction("Xịt mỗi bên mũi 1 lần, 2 lần/ngày (sáng/tối), không dùng quá 5 ngày liên tục.").build());
            mr5.getPrescribedMedicines().add(PrescribedMedicine.builder().medicalRecord(mr5).medicine(medAlphaChoay).quantity(30).instruction("Ngậm dưới lưỡi 2 viên, 3 lần/ngày.").build());
            medicalRecordRepo.save(mr5);

            // ===== REVIEWS =====
            reviewRepo.save(
                    Review.builder()
                            .patient(patient1)
                            .doctor(doctor1)
                            .appointment(ap1)
                            .rating(5)
                            .comment("Bác sĩ An tư vấn rất nhiệt tình, chu đáo và dặn dò rất kỹ lưỡng về chế độ ăn uống!")
                            .createdAt(LocalDateTime.now().minusDays(7))
                            .build()
            );

            reviewRepo.save(
                    Review.builder()
                            .patient(patient2)
                            .doctor(doctor2)
                            .appointment(ap2)
                            .rating(4)
                            .comment("Bác sĩ Đức khám bệnh kỹ, kê đơn thuốc uống 3 ngày đã thấy các triệu chứng trào ngược dạ dày giảm hẳn.")
                            .createdAt(LocalDateTime.now().minusDays(5))
                            .build()
            );

            reviewRepo.save(
                    Review.builder()
                            .patient(patient3)
                            .doctor(doctor3)
                            .appointment(ap3)
                            .rating(5)
                            .comment("Bác sĩ Hà rất tâm lý, bôi thuốc bôi da 2 hôm là hết ngứa đỏ vùng cánh tay. Rất hài lòng.")
                            .createdAt(LocalDateTime.now().minusDays(3))
                            .build()
            );

            reviewRepo.save(
                    Review.builder()
                            .patient(patient1)
                            .doctor(doctor3)
                            .appointment(ap6)
                            .rating(5)
                            .comment("Phòng khám sạch sẽ, bác sĩ Hà khám kết mạc cẩn thận và hướng dẫn nhỏ mắt đúng cách.")
                            .createdAt(LocalDateTime.now().minusDays(2))
                            .build()
            );

            reviewRepo.save(
                    Review.builder()
                            .patient(patient2)
                            .doctor(doctor1)
                            .appointment(ap7)
                            .rating(4)
                            .comment("Kê đơn kháng sinh nhạy, bớt đau xoang trán sau 1 ngày sử dụng.")
                            .createdAt(LocalDateTime.now().minusDays(1))
                            .build()
            );

            // Enrich seeded medical records with clinical vitals, doctor review, lab results & prescription codes
            mr1.setBloodPressure("120/80 mmHg");
            mr1.setHeartRate(82);
            mr1.setTemperature(37.6);
            mr1.setSpo2(98);
            mr1.setWeightKg(65.0);
            mr1.setDoctorReview("Nghe phổi có ít ran ngáy rải rác 2 bên, không khó thở. Đáp ứng tốt với kháng sinh đường uống.");
            mr1.setDoctorAdvice("Uống nhiều nước ấm, tránh đồ lạnh và khói bụi. Tái khám ngay nếu sốt cao > 39°C hoặc khó thở.");
            mr1.setFollowUpDate(LocalDate.now().plusDays(5));
            mr1.setPrescriptionCode("RX-20261224-DEMO1");
            mr1.getLabResults().add(LabResult.builder()
                    .medicalRecord(mr1)
                    .testName("Tổng phân tích tế bào máu — Bạch cầu (WBC)")
                    .resultValue("11.8")
                    .unit("G/L")
                    .referenceRange("4.0 - 10.0")
                    .abnormal(true)
                    .note("Bạch cầu tăng nhẹ phù hợp viêm đường hô hấp cấp")
                    .createdAt(LocalDateTime.now().minusDays(2))
                    .build());
            medicalRecordRepo.save(mr1);

            mr2.setBloodPressure("115/75 mmHg");
            mr2.setHeartRate(76);
            mr2.setTemperature(36.7);
            mr2.setSpo2(99);
            mr2.setWeightKg(54.0);
            mr2.setDoctorReview("Ấn đau nhẹ vùng thượng vị, không có dấu hiệu xuất huyết tiêu hóa. Triệu chứng điển hình trào ngược dạ dày thực quản.");
            mr2.setDoctorAdvice("Chia nhỏ bữa ăn, không nằm ngay sau ăn 2 giờ, hạn chế cà phê và đồ chua cay.");
            mr2.setFollowUpDate(LocalDate.now().plusDays(14));
            mr2.setPrescriptionCode("RX-20261224-DEMO2");
            mr2.getLabResults().add(LabResult.builder()
                    .medicalRecord(mr2)
                    .testName("Test nhanh HP hơi thở (Urea Breath Test)")
                    .resultValue("Âm tính")
                    .unit("")
                    .referenceRange("Âm tính")
                    .abnormal(false)
                    .note("Không phát hiện nhiễm vi khuẩn H. pylori")
                    .createdAt(LocalDateTime.now().minusDays(1))
                    .build());
            medicalRecordRepo.save(mr2);

            ensureReceptionistAndProfiles(userRepo, specialtyRepo, doctorProfileRepo, patientProfileRepo);
            ensureSchedulesAndInventorySeed(userRepo, medicineRepo, doctorScheduleRepo, supplierRepo, medicineBatchRepo);
            ensureChronicReminderSeed(userRepo, medicationReminderRepo);
        };
    }

    private void upgradeLegacyDevColumns(JdbcTemplate jdbcTemplate) {
        List<String> alterStatements = List.of(
                "ALTER TABLE users MODIFY COLUMN role ENUM('ADMIN', 'DOCTOR', 'PATIENT', 'RECEPTIONIST', 'PHARMACIST') NOT NULL",
                "ALTER TABLE appointment MODIFY COLUMN patient_id BIGINT NULL",
                "ALTER TABLE appointment MODIFY COLUMN status ENUM('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED', 'COMPLETED', 'PENDING_PAYMENT', 'PENDING_COUNTER', 'CONFIRMED', 'IN_EXAMINATION', 'EXPIRED_CANCELLED') NULL",
                "CREATE INDEX idx_invoices_appointment ON invoices (appointment_id)",
                "ALTER TABLE invoices DROP INDEX uk_invoices_appointment"
        );
        for (String sql : alterStatements) {
            try {
                jdbcTemplate.execute(sql);
            } catch (Exception ex) {
                log.debug("[DEV] Skipped legacy schema alter ({}): {}", sql, ex.getMessage());
            }
        }
    }

    private void seedSpecialties(SpecialtyRepository specialtyRepo) {
        specialtyRepo.saveAll(List.of(
                Specialty.builder()
                        .code("NOI_TONG_QUAT")
                        .name("Nội Tổng Quát")
                        .roomNumber("Phòng 101 - Tầng 1")
                        .description("Khám tổng quát, tầm soát bệnh lý nội khoa, huyết áp, tiểu đường, hô hấp và tư vấn sức khỏe định kỳ.")
                        .commonSymptoms("sốt, mệt mỏi, đau đầu, cảm cúm, ho, khó ngủ, khám tổng quát, tiểu đường")
                        .triageGuidance("Phù hợp cho các triệu chứng toàn thân, sốt, mệt mỏi kéo dài, kiểm tra sức khỏe định kỳ hoặc chưa rõ nguyên nhân cơ quan.")
                        .consultationFee(200000.0)
                        .active(true)
                        .build(),
                Specialty.builder()
                        .code("TIEU_HOA")
                        .name("Nội Tiêu Hóa – Gan Mật")
                        .roomNumber("Phòng 102 - Tầng 1")
                        .description("Thăm khám và điều trị các bệnh lý dạ dày, trào ngược thực quản, đại tràng, gan mật.")
                        .commonSymptoms("đau thượng vị, ợ chua, ợ nóng, đau bụng, buồn nôn, đầy hơi, khó tiêu, tiêu chảy, táo bón")
                        .triageGuidance("Phù hợp khi có đau vùng thượng vị, ợ chua, trào ngược, rối loạn tiêu hóa hoặc đau bụng kéo dài.")
                        .consultationFee(220000.0)
                        .active(true)
                        .build(),
                Specialty.builder()
                        .code("TAI_MUI_HONG")
                        .name("Tai – Mũi – Họng")
                        .roomNumber("Phòng 201 - Tầng 2")
                        .description("Khám nội soi tai mũi họng, điều trị viêm xoang, viêm mũi dị ứng, viêm họng, viêm amidan, ù tai.")
                        .commonSymptoms("đau họng, nghẹt mũi, chảy mũi, viêm xoang, ù tai, đau tai, khàn tiếng, ho kéo dài")
                        .triageGuidance("Phù hợp cho triệu chứng vùng tai, mũi, xoang, họng, khàn tiếng hoặc ho kéo dài.")
                        .consultationFee(220000.0)
                        .active(true)
                        .build(),
                Specialty.builder()
                        .code("DA_LIEU")
                        .name("Da Liễu")
                        .roomNumber("Phòng 202 - Tầng 2")
                        .description("Khám và điều trị viêm da cơ địa, dị ứng, mề đay, mụn trứng cá, nấm da và các bệnh lý tóc móng.")
                        .commonSymptoms("ngứa, mẩn đỏ, nổi mề đay, dị ứng da, mụn, viêm da, nấm da, phát ban, rụng tóc")
                        .triageGuidance("Phù hợp cho các tổn thương ngoài da, nổi mẩn ngứa, phát ban, viêm da cơ địa.")
                        .consultationFee(200000.0)
                        .active(true)
                        .build(),
                Specialty.builder()
                        .code("TIM_MACH")
                        .name("Tim Mạch")
                        .roomNumber("Phòng 203 - Tầng 2")
                        .description("Theo dõi tăng huyết áp, rối loạn nhịp tim, mỡ máu và tầm soát yếu tố nguy cơ tim mạch.")
                        .commonSymptoms("tăng huyết áp, hồi hộp, tim đập nhanh, đánh trống ngực, chóng mặt, mỡ máu")
                        .triageGuidance("Phù hợp cho theo dõi huyết áp, hồi hộp đánh trống ngực. Nếu đau thắt ngực dữ dội hoặc khó thở nặng, cần đi cấp cứu 115 ngay.")
                        .consultationFee(250000.0)
                        .active(true)
                        .build(),
                Specialty.builder()
                        .code("NHI_KHOA")
                        .name("Nhi Khoa")
                        .roomNumber("Phòng 105 - Tầng 1")
                        .description("Chăm sóc sức khỏe trẻ em, khám bệnh lý hô hấp, tiêu hóa nhi và tư vấn dinh dưỡng.")
                        .commonSymptoms("trẻ sốt, bé ho, trẻ biếng ăn, tiêu chảy ở trẻ, phát ban trẻ em")
                        .triageGuidance("Phù hợp cho bệnh nhi dưới 16 tuổi gặp vấn đề hô hấp, tiêu hóa, sốt hoặc dinh dưỡng.")
                        .consultationFee(220000.0)
                        .active(true)
                        .build()
        ));
    }

    private void ensureReceptionistAndProfiles(
            UserRepository userRepo,
            SpecialtyRepository specialtyRepo,
            DoctorProfileRepository doctorProfileRepo,
            PatientProfileRepository patientProfileRepo
    ) {
        if (!userRepo.existsByUsername("receptionist1")) {
            userRepo.save(User.builder()
                    .username("receptionist1")
                    .email("receptionist1@hospital.com")
                    .fullName("Lê Thị Quỳnh (Lễ tân)")
                    .phone("0909888777")
                    .password(encoder.encode("123456"))
                    .role(RoleName.RECEPTIONIST)
                    .active(true)
                    .mustChangePassword(false)
                    .build());
        }

        if (!userRepo.existsByUsername("pharmacist1")) {
            userRepo.save(User.builder()
                    .username("pharmacist1")
                    .email("pharmacist1@hospital.com")
                    .fullName("DS Phạm Minh Khôi (Dược sĩ)")
                    .phone("0909777666")
                    .password(encoder.encode("123456"))
                    .role(RoleName.PHARMACIST)
                    .active(true)
                    .mustChangePassword(false)
                    .build());
        }

        List<Specialty> specialties = specialtyRepo.findByActiveTrueOrderByNameAsc();
        if (!specialties.isEmpty()) {
            Specialty tmh = specialtyRepo.findByCodeIgnoreCase("TAI_MUI_HONG").orElse(specialties.get(0));
            Specialty tieuHoa = specialtyRepo.findByCodeIgnoreCase("TIEU_HOA").orElse(specialties.get(0));
            Specialty daLieu = specialtyRepo.findByCodeIgnoreCase("DA_LIEU").orElse(specialties.get(0));
            Specialty noiTq = specialtyRepo.findByCodeIgnoreCase("NOI_TONG_QUAT").orElse(specialties.get(0));

            userRepo.findByUsername("doctor1").ifPresent(d -> {
                if (doctorProfileRepo.findByUserId(d.getId()).isEmpty()) {
                    doctorProfileRepo.save(DoctorProfile.builder()
                            .user(d).specialty(tmh).degree("BS.CKII").experienceYears(14)
                            .bio("Chuyên sâu nội soi Tai Mũi Họng và điều trị viêm xoang, hô hấp trên.")
                            .roomNumber(tmh.getRoomNumber()).consultationFee(tmh.getConsultationFee()).build());
                }
            });
            userRepo.findByUsername("doctor2").ifPresent(d -> {
                if (doctorProfileRepo.findByUserId(d.getId()).isEmpty()) {
                    doctorProfileRepo.save(DoctorProfile.builder()
                            .user(d).specialty(tieuHoa).degree("ThS.BS").experienceYears(11)
                            .bio("Chuyên khoa Nội Tiêu Hóa – Gan Mật, giàu kinh nghiệm điều trị trào ngược dạ dày và viêm đại tràng.")
                            .roomNumber(tieuHoa.getRoomNumber()).consultationFee(tieuHoa.getConsultationFee()).build());
                }
            });
            userRepo.findByUsername("doctor3").ifPresent(d -> {
                if (doctorProfileRepo.findByUserId(d.getId()).isEmpty()) {
                    doctorProfileRepo.save(DoctorProfile.builder()
                            .user(d).specialty(daLieu).degree("BS.CKI").experienceYears(9)
                            .bio("Chuyên điều trị viêm da cơ địa, dị ứng và chăm sóc da liễu thẩm mỹ y khoa.")
                            .roomNumber(daLieu.getRoomNumber()).consultationFee(daLieu.getConsultationFee()).build());
                }
            });

            // Also ensure any additional active doctors have a profile
            for (User doc : userRepo.findByRoleAndActiveTrueOrderByFullNameAsc(RoleName.DOCTOR)) {
                if (doctorProfileRepo.findByUserId(doc.getId()).isEmpty()) {
                    doctorProfileRepo.save(DoctorProfile.builder()
                            .user(doc).specialty(noiTq).degree("Bác sĩ Đa khoa").experienceYears(6)
                            .bio("Bác sĩ phụ trách khám tổng quát và theo dõi sức khỏe định kỳ.")
                            .roomNumber(noiTq.getRoomNumber()).consultationFee(noiTq.getConsultationFee()).build());
                }
            }
        }

        // Ensure seeded patients have PatientProfile entries
        List<User> patients = userRepo.findByRoleAndActiveTrueOrderByFullNameAsc(RoleName.PATIENT);
        int idx = 1;
        for (User p : patients) {
            if (patientProfileRepo.findByUserId(p.getId()).isEmpty()) {
                String code = String.format("BN-2026-%05d", idx++);
                while (patientProfileRepo.existsByPatientCode(code)) {
                    code = String.format("BN-2026-%05d", idx++);
                }
                patientProfileRepo.save(PatientProfile.builder()
                        .user(p)
                        .patientCode(code)
                        .fullName(p.getFullName())
                        .phone(p.getPhone() != null ? p.getPhone() : p.getUsername())
                        .email(p.getEmail())
                        .gender("Khác")
                        .allergies(idx == 2 ? "Dị ứng Penicillin (nổi mẩn ngứa)" : null)
                        .chronicConditions(idx == 2 ? "Viêm mũi dị ứng mạn tính" : null)
                        .createdAt(LocalDateTime.now())
                        .build());
            }
        }
    }

    private void ensureSchedulesAndInventorySeed(
            UserRepository userRepo,
            MedicineRepository medicineRepo,
            DoctorScheduleRepository scheduleRepo,
            SupplierRepository supplierRepo,
            MedicineBatchRepository batchRepo
    ) {
        // Seed default weekly shifts (Mon-Sat morning & afternoon) for doctors without schedule rows
        for (User doc : userRepo.findByRoleAndActiveTrueOrderByFullNameAsc(RoleName.DOCTOR)) {
            if (!scheduleRepo.existsByDoctorId(doc.getId())) {
                for (int day = 1; day <= 6; day++) {
                    scheduleRepo.save(DoctorSchedule.builder()
                            .doctor(doc)
                            .dayOfWeek(day)
                            .startTime(LocalTime.of(8, 0))
                            .endTime(LocalTime.of(11, 30))
                            .active(true)
                            .build());
                    scheduleRepo.save(DoctorSchedule.builder()
                            .doctor(doc)
                            .dayOfWeek(day)
                            .startTime(LocalTime.of(13, 30))
                            .endTime(LocalTime.of(17, 0))
                            .active(true)
                            .build());
                }
            }
        }

        // Seed sample suppliers and FEFO batches if empty
        if (supplierRepo.count() == 0) {
            Supplier dhg = supplierRepo.save(Supplier.builder()
                    .name("Công ty CP Dược Hậu Giang (DHG Pharma)")
                    .phone("0292 3891 433")
                    .email("cskh@dhgpharma.com.vn")
                    .address("288 Bis Nguyễn Văn Cừ, Ninh Kiều, Cần Thơ")
                    .active(true)
                    .createdAt(LocalDateTime.now())
                    .build());
            Supplier traphaco = supplierRepo.save(Supplier.builder()
                    .name("Công ty CP Traphaco")
                    .phone("1800 6612")
                    .email("info@traphaco.com.vn")
                    .address("75 Yên Ninh, Ba Đình, Hà Nội")
                    .active(true)
                    .createdAt(LocalDateTime.now())
                    .build());

            List<Medicine> meds = medicineRepo.findAll();
            LocalDate today = LocalDate.now();
            int idx = 1;
            for (Medicine med : meds) {
                if (!batchRepo.existsByMedicineId(med.getId())) {
                    int total = Math.max(med.getQuantity(), 60);
                    int nearQty = Math.max(10, total / 4);
                    int farQty = total - nearQty;
                    Supplier sup = (idx % 2 == 0) ? traphaco : dhg;

                    // Near-expiry batch (25 days) -> demonstrates 30-day alert & FEFO priority
                    batchRepo.save(MedicineBatch.builder()
                            .medicine(med)
                            .supplier(sup)
                            .batchNumber(String.format("LOT-%02dA", idx))
                            .manufactureDate(today.minusMonths(11))
                            .expiryDate(today.plusDays(25))
                            .quantityInitial(nearQty)
                            .quantityRemaining(nearQty)
                            .unitCost(Math.round(med.getPrice() * 0.65))
                            .status(BatchStatus.ACTIVE)
                            .createdAt(LocalDateTime.now())
                            .build());

                    // Long-expiry batch (180 days)
                    batchRepo.save(MedicineBatch.builder()
                            .medicine(med)
                            .supplier(sup)
                            .batchNumber(String.format("LOT-%02dB", idx))
                            .manufactureDate(today.minusMonths(2))
                            .expiryDate(today.plusDays(180))
                            .quantityInitial(farQty)
                            .quantityRemaining(farQty)
                            .unitCost(Math.round(med.getPrice() * 0.65))
                            .status(BatchStatus.ACTIVE)
                            .createdAt(LocalDateTime.now())
                            .build());

                    med.setQuantity(nearQty + farQty);
                    if (med.getMinStock() <= 0) {
                        med.setMinStock(20);
                    }
                    medicineRepo.save(med);
                    idx++;
                }
            }
        }
    }

    private void ensureChronicReminderSeed(
            UserRepository userRepo,
            MedicationReminderRepository reminderRepo
    ) {
        if (reminderRepo.count() > 0) return;
        userRepo.findByUsername("patient1").ifPresent(p1 -> {
            reminderRepo.save(MedicationReminder.builder()
                    .patient(p1)
                    .medicineName("Loratadine 10mg (Duy trì viêm mũi dị ứng)")
                    .dosageInstruction("Uống 1 viên buổi sáng sau ăn — duy trì đều hàng ngày theo chỉ định bác sĩ")
                    .reminderTimes("07:30,19:30")
                    .chronic(true)
                    .startDate(LocalDate.now())
                    .endDate(null)
                    .active(true)
                    .createdBy("doctor1")
                    .createdAt(LocalDateTime.now())
                    .build());
        });
    }
}