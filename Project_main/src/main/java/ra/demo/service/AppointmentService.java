package ra.demo.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import ra.demo.model.dto.request.AppointmentRequest;
import ra.demo.model.dto.request.AppointmentStatusRequest;
import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.enums.AppointmentStatus;

import java.time.LocalDateTime;

public interface AppointmentService {
    AppointmentResponse create(AppointmentRequest request, String username);

    Page<AppointmentResponse> patientHistory(String username, Pageable pageable);

    Page<AppointmentResponse> doctorAppointments(String username, Pageable pageable);

    AppointmentResponse updateStatus(Long id, AppointmentStatusRequest request);

    AppointmentResponse updateStatusByDoctor(Long id, AppointmentStatusRequest request, String doctorUsername);

    AppointmentResponse cancelByPatient(Long id, String patientUsername);

    Page<AppointmentResponse> findAll(Pageable pageable);

    // ===== ADMIN - Mới =====
    Page<AppointmentResponse> findToday(Pageable pageable);

    Page<AppointmentResponse> filterAppointments(AppointmentStatus status, Long doctorId, Long patientId,
                                                  LocalDateTime from, LocalDateTime to, Pageable pageable);

    void deleteAppointment(Long id);

    // ===== DOCTOR - Mới =====
    Page<AppointmentResponse> doctorAppointmentsToday(String username, Pageable pageable);

    Page<AppointmentResponse> doctorFilterAppointments(String username, AppointmentStatus status,
                                                        LocalDateTime from, LocalDateTime to, Pageable pageable);

    AppointmentResponse findById(Long id);

    // ===== PATIENT - Mới =====
    AppointmentResponse findByIdForPatient(Long id, String username);

    Page<AppointmentResponse> patientUpcomingAppointments(String username, Pageable pageable);

    // ===== DOCTOR DASHBOARD =====
    ra.demo.model.dto.response.DoctorDashboardResponse getDoctorDashboard(String username);

    // ===== DOCTOR PATIENTS =====
    java.util.List<ra.demo.model.dto.response.UserResponse> getMyPatients(String doctorUsername);
}
