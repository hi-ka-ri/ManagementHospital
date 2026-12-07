package ra.demo.model.dto.response;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorDetailResponse {
    private Long id;
    private String username;
    private String fullName;
    private String email;
    private String phone;
    private boolean active;

    // Review stats
    private Double averageRating;
    private long totalReviews;

    // Recent reviews
    private List<ReviewResponse> recentReviews;
}
