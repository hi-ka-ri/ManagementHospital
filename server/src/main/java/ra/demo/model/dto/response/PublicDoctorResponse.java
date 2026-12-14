package ra.demo.model.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublicDoctorResponse {
    private Long id;
    private String fullName;
    private String degree;
    private int experienceYears;
    private String bio;
    private Long specialtyId;
    private String specialtyCode;
    private String specialtyName;
    private String roomNumber;
    private Double consultationFee;
    private Double averageRating;
    private long totalReviews;
}
