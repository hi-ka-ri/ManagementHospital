package ra.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ra.demo.model.entity.DoctorLeave;

import java.time.LocalDate;
import java.util.List;

public interface DoctorLeaveRepository extends JpaRepository<DoctorLeave, Long> {
    List<DoctorLeave> findByDoctorIdAndLeaveDateOrderByStartTimeAsc(Long doctorId, LocalDate leaveDate);

    List<DoctorLeave> findByDoctorIdAndLeaveDateGreaterThanEqualOrderByLeaveDateAscStartTimeAsc(Long doctorId, LocalDate fromDate);

    List<DoctorLeave> findByDoctorIdOrderByLeaveDateDescStartTimeAsc(Long doctorId);
}
