package ra.demo.aspect;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import ra.demo.model.dto.response.AppointmentResponse;
import ra.demo.model.dto.response.MedicalRecordResponse;
import ra.demo.model.dto.response.UserResponse;
import ra.demo.model.entity.Medicine;
import ra.demo.repository.UserRepository;
import ra.demo.service.AuditLogService;

@Aspect
@Component
@Slf4j
@RequiredArgsConstructor
public class LoggingAspect {

    private final AuditLogService auditLogService;
    private final UserRepository userRepo;

    private String getCurrentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            return auth.getName();
        }
        return "anonymous";
    }

    @Around("execution(* ra.demo.service..*(..))")
    public Object logExecutionTime(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.currentTimeMillis();
        try {
            Object result = pjp.proceed();
            long duration = System.currentTimeMillis() - start;
            log.info("[AOP][TIME] {} executed in {} ms", pjp.getSignature().toShortString(), duration);
            return result;
        } catch (Throwable ex) {
            long duration = System.currentTimeMillis() - start;
            log.error("[AOP][TIME][FAILED] {} failed after {} ms", pjp.getSignature().toShortString(), duration);
            throw ex;
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.AuthServiceImpl.login(..))", returning = "result")
    public void logLoginSuccess(JoinPoint jp, Object result) {
        log.info("[AOP][SUCCESS] Login completed");
        if (jp.getArgs().length > 0 && jp.getArgs()[0] instanceof ra.demo.model.dto.request.LoginRequest) {
            ra.demo.model.dto.request.LoginRequest req = (ra.demo.model.dto.request.LoginRequest) jp.getArgs()[0];
            String username = req.getUsername();
            userRepo.findByUsername(username).ifPresent(user -> {
                auditLogService.log("LOGIN", username, "User", user.getId(), "Đăng nhập hệ thống thành công.");
            });
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.AuthServiceImpl.logout(..))")
    public void logLogoutSuccess(JoinPoint jp) {
        log.info("[AOP][SUCCESS] Logout completed");
        String username = getCurrentUsername();
        if (!"anonymous".equals(username)) {
            userRepo.findByUsername(username).ifPresent(user -> {
                auditLogService.log("LOGOUT", username, "User", user.getId(), "Đăng xuất khỏi hệ thống.");
            });
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.AuthServiceImpl.registerPatient(..))", returning = "result")
    public void logRegisterSuccess(JoinPoint jp, Object result) {
        log.info("[AOP][SUCCESS] Patient registration completed");
        if (jp.getArgs().length > 0 && jp.getArgs()[0] instanceof ra.demo.model.dto.request.RegisterRequest) {
            ra.demo.model.dto.request.RegisterRequest req = (ra.demo.model.dto.request.RegisterRequest) jp.getArgs()[0];
            String username = req.getUsername();
            userRepo.findByUsername(username).ifPresent(user -> {
                auditLogService.log("REGISTER", username, "User", user.getId(), "Đăng ký tài khoản bệnh nhân thành công.");
            });
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.AppointmentServiceImpl.create(..))", returning = "result")
    public void logAppointmentCreated(JoinPoint jp, Object result) {
        log.info("[AOP][SUCCESS] Appointment created -> {}", result);
        if (result instanceof AppointmentResponse) {
            AppointmentResponse res = (AppointmentResponse) result;
            auditLogService.log("CREATE_APPOINTMENT", getCurrentUsername(), "Appointment", res.getId(), "Đặt lịch khám bệnh mới.");
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.AppointmentServiceImpl.updateStatus*(..))", returning = "result")
    public void logAppointmentStatusUpdated(JoinPoint jp, Object result) {
        log.info("[AOP][SUCCESS] Appointment status updated -> {}", result);
        if (result instanceof AppointmentResponse) {
            AppointmentResponse res = (AppointmentResponse) result;
            auditLogService.log("UPDATE_APPOINTMENT_STATUS", getCurrentUsername(), "Appointment", res.getId(), "Cập nhật trạng thái lịch hẹn thành: " + res.getStatus());
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.MedicalRecordServiceImpl.upload(..))", returning = "result")
    public void logMedicalRecordUploaded(JoinPoint jp, Object result) {
        log.info("[AOP][SUCCESS] Medical record uploaded -> {}", result);
        if (result instanceof MedicalRecordResponse) {
            MedicalRecordResponse res = (MedicalRecordResponse) result;
            auditLogService.log("CREATE_MEDICAL_RECORD", getCurrentUsername(), "MedicalRecord", res.getId(), "Tạo hồ sơ bệnh án mới cho bệnh nhân, chẩn đoán: " + res.getDiagnosis());
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.UserServiceImpl.create(..))", returning = "result")
    public void logUserCreated(JoinPoint jp, Object result) {
        log.info("[AOP][SUCCESS] User created -> {}", result);
        if (result instanceof UserResponse) {
            UserResponse res = (UserResponse) result;
            auditLogService.log("CREATE_USER", getCurrentUsername(), "User", res.getId(), "Tạo tài khoản người dùng mới: " + res.getUsername());
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.UserServiceImpl.deactivate(..))")
    public void logUserDeactivated(JoinPoint jp) {
        log.info("[AOP][SUCCESS] User deactivated id={}", jp.getArgs().length > 0 ? jp.getArgs()[0] : "unknown");
        if (jp.getArgs().length > 0 && jp.getArgs()[0] instanceof Long) {
            Long id = (Long) jp.getArgs()[0];
            auditLogService.log("DEACTIVATE_USER", getCurrentUsername(), "User", id, "Vô hiệu hóa tài khoản người dùng.");
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.UserServiceImpl.activate(..))")
    public void logUserActivated(JoinPoint jp) {
        log.info("[AOP][SUCCESS] User activated id={}", jp.getArgs().length > 0 ? jp.getArgs()[0] : "unknown");
        if (jp.getArgs().length > 0 && jp.getArgs()[0] instanceof Long) {
            Long id = (Long) jp.getArgs()[0];
            auditLogService.log("ACTIVATE_USER", getCurrentUsername(), "User", id, "Kích hoạt lại tài khoản người dùng.");
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.UserServiceImpl.resetPasswordByAdmin(..))")
    public void logUserResetPassword(JoinPoint jp) {
        log.info("[AOP][SUCCESS] User reset password id={}", jp.getArgs().length > 0 ? jp.getArgs()[0] : "unknown");
        if (jp.getArgs().length > 0 && jp.getArgs()[0] instanceof Long) {
            Long id = (Long) jp.getArgs()[0];
            auditLogService.log("RESET_PASSWORD", getCurrentUsername(), "User", id, "Admin đặt lại mật khẩu tạm thời cho người dùng (bắt buộc đổi khi đăng nhập).");
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.MedicineServiceImpl.create(..))", returning = "result")
    public void logMedicineCreated(JoinPoint jp, Object result) {
        log.info("[AOP][SUCCESS] Medicine created -> {}", result);
        if (result instanceof Medicine) {
            Medicine res = (Medicine) result;
            auditLogService.log("CREATE_MEDICINE", getCurrentUsername(), "Medicine", res.getId(), "Thêm mới thuốc vào kho: " + res.getName() + ", số lượng: " + res.getQuantity() + " " + res.getUnit());
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.MedicineServiceImpl.update(..))", returning = "result")
    public void logMedicineUpdated(JoinPoint jp, Object result) {
        log.info("[AOP][SUCCESS] Medicine updated -> {}", result);
        if (result instanceof Medicine) {
            Medicine res = (Medicine) result;
            auditLogService.log("UPDATE_MEDICINE", getCurrentUsername(), "Medicine", res.getId(), "Cập nhật thông tin thuốc: " + res.getName() + ", số lượng mới: " + res.getQuantity() + " " + res.getUnit());
        }
    }

    @AfterReturning(pointcut = "execution(* ra.demo.service.impl.MedicineServiceImpl.delete(..))")
    public void logMedicineDeleted(JoinPoint jp) {
        log.info("[AOP][SUCCESS] Medicine deleted id={}", jp.getArgs().length > 0 ? jp.getArgs()[0] : "unknown");
        if (jp.getArgs().length > 0 && jp.getArgs()[0] instanceof Long) {
            Long id = (Long) jp.getArgs()[0];
            auditLogService.log("DELETE_MEDICINE", getCurrentUsername(), "Medicine", id, "Xóa thuốc khỏi kho hệ thống.");
        }
    }

    @AfterThrowing(pointcut = "execution(* ra.demo.service..*(..))", throwing = "ex")
    public void logError(JoinPoint jp, Throwable ex) {
        log.error("[AOP][ERROR] Exception at {}: {}", jp.getSignature().toShortString(), ex.getMessage());
    }
}
