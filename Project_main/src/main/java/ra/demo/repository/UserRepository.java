package ra.demo.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ra.demo.model.entity.User;
import ra.demo.model.enums.RoleName;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    Page<User> findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(String fullName, String email,
                                                                             Pageable pageable);

    Page<User> findByRoleAndActiveTrue(RoleName role, Pageable pageable);

    List<User> findByRoleAndActiveTrueOrderByFullNameAsc(RoleName role);

    // Lọc theo role (bất kể active/inactive)
    Page<User> findByRole(RoleName role, Pageable pageable);

    // Danh sách user bị khóa
    Page<User> findByActiveFalse(Pageable pageable);

    // Đếm theo role
    long countByRole(RoleName role);

    // Đếm user đang active
    long countByActiveTrue();

    /** Tìm kiếm bác sĩ đang active theo tên (không phân biệt hoa thường) */
    Page<User> findByRoleAndFullNameContainingIgnoreCaseAndActiveTrue(
            RoleName role, String fullName, Pageable pageable);
}

