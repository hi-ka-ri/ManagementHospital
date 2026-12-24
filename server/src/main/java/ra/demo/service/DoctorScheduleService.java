package ra.demo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ra.demo.exception.ApiException;
import ra.demo.exception.ForbiddenException;
import ra.demo.exception.ResourceNotFoundException;
import ra.demo.model.dto.request.DoctorLeaveRequest;
import ra.demo.model.dto.request.DoctorScheduleRequest;
import ra.demo.model.dto.response.DoctorLeaveResponse;
import ra.demo.model.dto.response.DoctorScheduleResponse;
import ra.demo.model.entity.DoctorLeave;
import ra.demo.model.entity.DoctorSchedule;
import ra.demo.model.entity.User;
import ra.demo.model.enums.RoleName;
import ra.demo.repository.DoctorLeaveRepository;
import ra.demo.repository.DoctorScheduleRepository;
import ra.demo.repository.UserRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DoctorScheduleService {

    public static final List<LocalTime> DEFAULT_CLINIC_30M_SLOTS = List.of(
            LocalTime.of(8, 0), LocalTime.of(8, 30),
            LocalTime.of(9, 0), LocalTime.of(9, 30),
            LocalTime.of(10, 0), LocalTime.of(10, 30),
            LocalTime.of(11, 0),
            LocalTime.of(13, 30), LocalTime.of(14, 0),
            LocalTime.of(14, 30), LocalTime.of(15, 0),
            LocalTime.of(15, 30), LocalTime.of(16, 0),
            LocalTime.of(16, 30)
    );

    private static final Map<Integer, String> DAY_LABELS = Map.of(
            1, "Thứ 2",
            2, "Thứ 3",
            3, "Thứ 4",
            4, "Thứ 5",
            5, "Thứ 6",
            6, "Thứ 7",
            7, "Chủ nhật"
    );

    private final DoctorScheduleRepository scheduleRepository;
    private final DoctorLeaveRepository leaveRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> getSchedulesByDoctorId(Long doctorId) {
        User doctor = requireDoctor(doctorId);
        return scheduleRepository.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctor.getId()).stream()
                .map(this::toScheduleResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> getSchedulesByDoctorUsername(String username) {
        User doctor = requireDoctorByUsername(username);
        return getSchedulesByDoctorId(doctor.getId());
    }

    @Transactional
    public List<DoctorScheduleResponse> replaceSchedules(Long doctorId, List<DoctorScheduleRequest> requests, String actorUsername) {
        User doctor = requireDoctor(doctorId);
        List<DoctorScheduleRequest> safeList = requests == null ? List.of() : requests;

        // Validate each shift and ensure no overlaps per dayOfWeek
        Map<Integer, List<DoctorScheduleRequest>> byDay = new HashMap<>();
        for (DoctorScheduleRequest req : safeList) {
            validateShift(req);
            byDay.computeIfAbsent(req.getDayOfWeek(), k -> new ArrayList<>()).add(req);
        }
        for (Map.Entry<Integer, List<DoctorScheduleRequest>> entry : byDay.entrySet()) {
            List<DoctorScheduleRequest> dayShifts = entry.getValue();
            dayShifts.sort(Comparator.comparing(DoctorScheduleRequest::getStartTime));
            for (int i = 1; i < dayShifts.size(); i++) {
                DoctorScheduleRequest prev = dayShifts.get(i - 1);
                DoctorScheduleRequest curr = dayShifts.get(i);
                if (curr.getStartTime().isBefore(prev.getEndTime())) {
                    throw new ApiException("Ca làm việc bị trùng thời gian trong " + DAY_LABELS.getOrDefault(entry.getKey(), "ngày " + entry.getKey()));
                }
            }
        }

        scheduleRepository.deleteByDoctorId(doctor.getId());
        scheduleRepository.flush();

        List<DoctorSchedule> saved = new ArrayList<>();
        for (DoctorScheduleRequest req : safeList) {
            saved.add(scheduleRepository.save(DoctorSchedule.builder()
                    .doctor(doctor)
                    .dayOfWeek(req.getDayOfWeek())
                    .startTime(req.getStartTime().withSecond(0).withNano(0))
                    .endTime(req.getEndTime().withSecond(0).withNano(0))
                    .active(req.isActive())
                    .build()));
        }

        auditLogService.log(
                "UPDATE_DOCTOR_SCHEDULE",
                actorUsername,
                "DoctorSchedule",
                doctor.getId(),
                "Cập nhật " + saved.size() + " ca làm việc cho bác sĩ " + doctor.getFullName()
        );

        saved.sort(Comparator.comparingInt(DoctorSchedule::getDayOfWeek).thenComparing(DoctorSchedule::getStartTime));
        return saved.stream().map(this::toScheduleResponse).collect(Collectors.toList());
    }

    @Transactional
    public List<DoctorScheduleResponse> replaceSchedulesForDoctorUsername(String doctorUsername, List<DoctorScheduleRequest> requests) {
        User doctor = requireDoctorByUsername(doctorUsername);
        return replaceSchedules(doctor.getId(), requests, doctorUsername);
    }

    @Transactional(readOnly = true)
    public List<DoctorLeaveResponse> getLeavesByDoctorId(Long doctorId) {
        User doctor = requireDoctor(doctorId);
        return leaveRepository.findByDoctorIdOrderByLeaveDateDescStartTimeAsc(doctor.getId()).stream()
                .map(this::toLeaveResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DoctorLeaveResponse> getLeavesByDoctorUsername(String username) {
        User doctor = requireDoctorByUsername(username);
        return getLeavesByDoctorId(doctor.getId());
    }

    @Transactional
    public DoctorLeaveResponse addLeave(Long doctorId, DoctorLeaveRequest req, String actorUsername) {
        User doctor = requireDoctor(doctorId);
        if (req.getLeaveDate() == null) {
            throw new ApiException("Vui lòng chọn ngày nghỉ");
        }
        if (req.getLeaveDate().isBefore(LocalDate.now())) {
            throw new ApiException("Không thể đăng ký ngày nghỉ trong quá khứ");
        }
        LocalTime start = req.getStartTime() != null ? req.getStartTime().withSecond(0).withNano(0) : null;
        LocalTime end = req.getEndTime() != null ? req.getEndTime().withSecond(0).withNano(0) : null;
        if ((start == null) != (end == null)) {
            throw new ApiException("Nếu nghỉ theo khung giờ, vui lòng nhập đủ cả giờ bắt đầu và giờ kết thúc (hoặc để trống cả hai để nghỉ cả ngày)");
        }
        if (start != null && !end.isAfter(start)) {
            throw new ApiException("Giờ kết thúc nghỉ phải lớn hơn giờ bắt đầu");
        }

        DoctorLeave saved = leaveRepository.save(DoctorLeave.builder()
                .doctor(doctor)
                .leaveDate(req.getLeaveDate())
                .startTime(start)
                .endTime(end)
                .reason(req.getReason() != null && !req.getReason().isBlank() ? req.getReason().trim() : null)
                .createdAt(LocalDateTime.now())
                .build());

        auditLogService.log(
                "ADD_DOCTOR_LEAVE",
                actorUsername,
                "DoctorLeave",
                saved.getId(),
                "Thêm ngày nghỉ " + req.getLeaveDate() + " cho bác sĩ " + doctor.getFullName()
        );
        return toLeaveResponse(saved);
    }

    @Transactional
    public DoctorLeaveResponse addLeaveForDoctorUsername(String doctorUsername, DoctorLeaveRequest req) {
        User doctor = requireDoctorByUsername(doctorUsername);
        return addLeave(doctor.getId(), req, doctorUsername);
    }

    @Transactional
    public void deleteLeave(Long leaveId, Long expectedDoctorId, String actorUsername) {
        DoctorLeave leave = leaveRepository.findById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch nghỉ"));
        if (expectedDoctorId != null && !leave.getDoctor().getId().equals(expectedDoctorId)) {
            throw new ForbiddenException("Bạn chỉ có thể xóa ngày nghỉ của chính mình");
        }
        leaveRepository.delete(leave);
        auditLogService.log(
                "DELETE_DOCTOR_LEAVE",
                actorUsername,
                "DoctorLeave",
                leaveId,
                "Xóa lịch nghỉ ngày " + leave.getLeaveDate() + " của bác sĩ " + leave.getDoctor().getFullName()
        );
    }

    @Transactional
    public void deleteLeaveForDoctorUsername(Long leaveId, String doctorUsername) {
        User doctor = requireDoctorByUsername(doctorUsername);
        deleteLeave(leaveId, doctor.getId(), doctorUsername);
    }

    /**
     * Generates all 30-minute candidate slots for a doctor on a given date,
     * applying configured weekly shifts (or clinic default if doctor has no custom schedule rows yet)
     * and removing slots covered by doctor_leaves on that date.
     */
    @Transactional(readOnly = true)
    public List<LocalTime> generateShiftSlotsForDate(Long doctorId, LocalDate date) {
        List<LocalTime> shiftSlots;
        if (scheduleRepository.existsByDoctorId(doctorId)) {
            int isoDay = date.getDayOfWeek().getValue();
            List<DoctorSchedule> activeShifts = scheduleRepository
                    .findByDoctorIdAndDayOfWeekAndActiveTrueOrderByStartTimeAsc(doctorId, isoDay);
            if (activeShifts.isEmpty()) {
                return List.of();
            }
            Set<LocalTime> slotSet = new TreeSet<>();
            for (DoctorSchedule shift : activeShifts) {
                LocalTime cursor = shift.getStartTime().withSecond(0).withNano(0);
                LocalTime end = shift.getEndTime().withSecond(0).withNano(0);
                while (!cursor.plusMinutes(30).isAfter(end)) {
                    slotSet.add(cursor);
                    cursor = cursor.plusMinutes(30);
                }
            }
            shiftSlots = new ArrayList<>(slotSet);
        } else {
            shiftSlots = new ArrayList<>(DEFAULT_CLINIC_30M_SLOTS);
        }

        List<DoctorLeave> leaves = leaveRepository.findByDoctorIdAndLeaveDateOrderByStartTimeAsc(doctorId, date);
        if (leaves.isEmpty()) {
            return shiftSlots;
        }

        return shiftSlots.stream()
                .filter(slot -> leaves.stream().noneMatch(l -> l.coversSlot(slot)))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public boolean isSlotAllowedByDoctorSchedule(Long doctorId, LocalDateTime dateTime) {
        if (doctorId == null || dateTime == null) {
            return false;
        }
        LocalTime normalized = dateTime.toLocalTime().withSecond(0).withNano(0);
        return generateShiftSlotsForDate(doctorId, dateTime.toLocalDate()).contains(normalized);
    }

    private void validateShift(DoctorScheduleRequest req) {
        if (req.getDayOfWeek() == null || req.getDayOfWeek() < 1 || req.getDayOfWeek() > 7) {
            throw new ApiException("Thứ trong tuần không hợp lệ (1 = Thứ 2 .. 7 = Chủ nhật)");
        }
        if (req.getStartTime() == null || req.getEndTime() == null) {
            throw new ApiException("Giờ bắt đầu và kết thúc ca là bắt buộc");
        }
        LocalTime start = req.getStartTime().withSecond(0).withNano(0);
        LocalTime end = req.getEndTime().withSecond(0).withNano(0);
        if (start.getMinute() % 30 != 0 || end.getMinute() % 30 != 0) {
            throw new ApiException("Giờ bắt đầu và kết thúc ca phải là bội số của 30 phút (ví dụ: 08:00, 08:30, 11:30)");
        }
        if (!end.isAfter(start) || start.plusMinutes(30).isAfter(end)) {
            throw new ApiException("Mỗi ca làm việc phải kéo dài ít nhất 30 phút");
        }
    }

    private User requireDoctor(Long doctorId) {
        User doctor = userRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bác sĩ"));
        if (doctor.getRole() != RoleName.DOCTOR) {
            throw new ApiException("Người dùng này không phải là bác sĩ");
        }
        return doctor;
    }

    private User requireDoctorByUsername(String username) {
        User doctor = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản bác sĩ"));
        if (doctor.getRole() != RoleName.DOCTOR) {
            throw new ForbiddenException("Tài khoản không có quyền bác sĩ");
        }
        return doctor;
    }

    private DoctorScheduleResponse toScheduleResponse(DoctorSchedule s) {
        return DoctorScheduleResponse.builder()
                .id(s.getId())
                .doctorId(s.getDoctor().getId())
                .doctorName(s.getDoctor().getFullName())
                .dayOfWeek(s.getDayOfWeek())
                .dayLabel(DAY_LABELS.getOrDefault(s.getDayOfWeek(), "Thứ " + (s.getDayOfWeek() + 1)))
                .startTime(s.getStartTime())
                .endTime(s.getEndTime())
                .active(s.isActive())
                .build();
    }

    private DoctorLeaveResponse toLeaveResponse(DoctorLeave l) {
        return DoctorLeaveResponse.builder()
                .id(l.getId())
                .doctorId(l.getDoctor().getId())
                .doctorName(l.getDoctor().getFullName())
                .leaveDate(l.getLeaveDate())
                .startTime(l.getStartTime())
                .endTime(l.getEndTime())
                .fullDay(l.getStartTime() == null || l.getEndTime() == null)
                .reason(l.getReason())
                .createdAt(l.getCreatedAt())
                .build();
    }
}
