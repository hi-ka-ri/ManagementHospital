package ra.demo.model.dto.request;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import ra.demo.model.enums.BookingType;
import ra.demo.model.enums.PaymentMethod;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class PublicBookingRequest {
    @NotNull(message = "Vui lòng chọn chuyên khoa")
    private Long specialtyId;

    @NotNull(message = "Vui lòng chọn bác sĩ")
    private Long doctorId;

    @NotNull(message = "Vui lòng chọn khung giờ khám")
    private LocalDateTime appointmentTime;

    @NotNull(message = "Vui lòng chọn hình thức đặt lịch")
    private BookingType bookingType;

    @NotNull(message = "Vui lòng chọn phương thức thanh toán")
    private PaymentMethod paymentMethod;

    @NotBlank(message = "Vui lòng nhập họ tên bệnh nhân")
    @Size(max = 255)
    private String fullName;

    @NotBlank(message = "Vui lòng nhập số điện thoại")
    @Pattern(regexp = "^(0[35789])[0-9]{8}$", message = "Số điện thoại không hợp lệ (10 chữ số bắt đầu bằng 0)")
    private String phone;

    @NotBlank(message = "Vui lòng nhập số CCCD")
    @Pattern(regexp = "^[0-9]{9,12}$", message = "Số CCCD/CMND phải gồm 9 đến 12 chữ số")
    private String cccd;

    @NotNull(message = "Vui lòng nhập ngày sinh")
    private LocalDate dateOfBirth;

    @NotBlank(message = "Vui lòng chọn giới tính")
    private String gender;

    @Email(message = "Email không hợp lệ")
    private String email;

    @NotBlank(message = "Vui lòng mô tả triệu chứng hoặc lý do khám")
    @Size(max = 1000)
    private String symptoms;
}
