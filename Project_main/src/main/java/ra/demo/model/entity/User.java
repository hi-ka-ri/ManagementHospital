package ra.demo.model.entity;

import jakarta.persistence.*;
import lombok.*;
import ra.demo.model.enums.RoleName;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String username;
    @Column(nullable = false, unique = true)
    private String email;
    @Column(nullable = false)
    private String password;
    @Column(nullable = false)
    private String fullName;
    @Column
    private String phone;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RoleName role;
    @Column(nullable = false)
    private boolean active;

    @Builder.Default
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = false;
}
