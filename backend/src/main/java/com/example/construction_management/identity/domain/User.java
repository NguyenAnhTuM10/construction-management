package com.example.construction_management.identity.domain;

import com.example.construction_management.entity.Employee;



import jakarta.persistence.*;
import lombok.*;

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

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, unique = true)
    private String email;

    @ManyToOne
    @JoinColumn(name = "role_id", foreignKey = @ForeignKey(name = "FK_user_role"))
    private Role role;

    @OneToOne(cascade = CascadeType.PERSIST)
    @JoinColumn(name = "employee_id", foreignKey = @ForeignKey(name = "FK_user_employee"))
    private Employee employee;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private RefreshToken refreshToken;

    @Column(name = "locked")
    private Boolean locked = false;

    /** Cột locked của bản cũ có thể là NULL, nghĩa là không khóa. */
    public boolean isLockedOut() {
        return Boolean.TRUE.equals(locked);
    }

    public boolean hasRole(String roleName) {
        return role != null && role.getName().equalsIgnoreCase(roleName);
    }
}
