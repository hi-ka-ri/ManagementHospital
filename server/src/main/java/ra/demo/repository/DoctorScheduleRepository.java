package ra.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ra.demo.model.entity.DoctorSchedule;

import java.util.List;

public interface DoctorScheduleRepository extends JpaRepository<DoctorSchedule, Long> {
    List<DoctorSchedule> findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(Long doctorId);

    List<DoctorSchedule> findByDoctorIdAndDayOfWeekAndActiveTrueOrderByStartTimeAsc(Long doctorId, int dayOfWeek);

    boolean existsByDoctorId(Long doctorId);

    void deleteByDoctorId(Long doctorId);
}
